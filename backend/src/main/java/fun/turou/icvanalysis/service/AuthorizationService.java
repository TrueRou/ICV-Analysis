package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.Permission;
import fun.turou.icvanalysis.entity.Role;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.UserMapper;
import fun.turou.icvanalysis.payload.common.PermissionResponse;
import fun.turou.icvanalysis.payload.common.RoleResponse;
import fun.turou.icvanalysis.payload.common.UserAccessResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 权限授权服务
 * <p>负责角色/权限的查询、用户权限校验、角色分配等核心鉴权逻辑</p>
 */
@Service
@RequiredArgsConstructor
public class AuthorizationService {
    private final JdbcTemplate jdbcTemplate;
    private final UserMapper userMapper;

    /**
     * 获取用户的完整权限信息（角色列表 + 权限编码列表）
     */
    public UserAccessResponse getUserAccess(User user) {
        List<RoleResponse> roles = listUserRoles(user.getId());
        List<String> permissions = List.copyOf(getUserPermissionCodes(user.getId()));

        UserAccessResponse response = new UserAccessResponse();
        response.setUserId(user.getId());
        response.setUsername(user.getUsername());
        response.setRoles(roles);
        response.setPermissions(permissions);
        return response;
    }

    /**
     * 查询系统中所有角色
     */
    public List<RoleResponse> listRoles() {
        return jdbcTemplate.query(
                "select id, code, name, description from tbl_role order by id",
                (rs, rowNum) -> {
                    RoleResponse response = new RoleResponse();
                    response.setId(rs.getInt("id"));
                    response.setCode(rs.getString("code"));
                    response.setName(rs.getString("name"));
                    response.setDescription(rs.getString("description"));
                    return response;
                });
    }

    /**
     * 查询系统中所有权限
     */
    public List<PermissionResponse> listPermissions() {
        return jdbcTemplate.query(
                "select id, code, name, description from tbl_permission order by id",
                (rs, rowNum) -> {
                    PermissionResponse response = new PermissionResponse();
                    response.setId(rs.getInt("id"));
                    response.setCode(rs.getString("code"));
                    response.setName(rs.getString("name"));
                    response.setDescription(rs.getString("description"));
                    return response;
                });
    }

    /**
     * 查询指定用户拥有的角色列表
     */
    public List<RoleResponse> listUserRoles(Integer userId) {
        return jdbcTemplate.query(
                "select r.id, r.code, r.name, r.description from tbl_role r join tbl_user_role ur on ur.role_id = r.id where ur.user_id = ? order by r.id",
                (rs, rowNum) -> {
                    RoleResponse response = new RoleResponse();
                    response.setId(rs.getInt("id"));
                    response.setCode(rs.getString("code"));
                    response.setName(rs.getString("name"));
                    response.setDescription(rs.getString("description"));
                    return response;
                },
                userId);
    }

    /**
     * 获取用户拥有的所有权限编码（去重、有序）
     */
    public Set<String> getUserPermissionCodes(Integer userId) {
        List<String> permissionCodes = jdbcTemplate.queryForList(
                "select distinct p.code from tbl_permission p join tbl_role_permission rp on rp.permission_id = p.id join tbl_user_role ur on ur.role_id = rp.role_id where ur.user_id = ? order by p.code",
                String.class,
                userId);
        return new LinkedHashSet<>(permissionCodes);
    }

    /**
     * 校验用户是否拥有指定权限，不满足时抛出 FORBIDDEN 异常
     */
    public void requirePermission(Integer userId, String permissionCode) {
        if (!getUserPermissionCodes(userId).contains(permissionCode)) {
            throw ICVAnalysisException.FORBIDDEN.with("缺少权限: " + permissionCode);
        }
    }

    /**
     * 判断用户是否拥有指定权限
     */
    public boolean hasPermission(Integer userId, String permissionCode) {
        return getUserPermissionCodes(userId).contains(permissionCode);
    }

    /**
     * 为目标用户分配角色（全量替换）
     * <p>操作者需要 user:manage 权限</p>
     *
     * @param operatorUserId 操作者用户 ID
     * @param targetUserId   目标用户 ID
     * @param roleIds        要分配的角色 ID 列表
     */
    @Transactional
    public UserAccessResponse assignRoles(Integer operatorUserId, Integer targetUserId, List<Integer> roleIds) {
        requirePermission(operatorUserId, "user:manage");
        ensureUserExists(targetUserId);

        if (roleIds.isEmpty()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("至少需要分配一个角色");
        }

        Integer validRoleCount = jdbcTemplate.queryForObject(
                "select count(*) from tbl_role where id in (" + buildInClause(roleIds.size()) + ")",
                Integer.class,
                roleIds.toArray());
        if (validRoleCount == null || validRoleCount != roleIds.size()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("存在无效角色 ID");
        }

        jdbcTemplate.update("delete from tbl_user_role where user_id = ?", targetUserId);
        for (Integer roleId : roleIds) {
            jdbcTemplate.update("insert into tbl_user_role (user_id, role_id) values (?, ?)", targetUserId, roleId);
        }

        User targetUser = userMapper.selectOneById(targetUserId);
        return getUserAccess(targetUser);
    }

    /**
     * 为新注册用户分配默认的 student 角色
     */
    public void assignDefaultStudentRole(Integer userId) {
        ensureUserExists(userId);
        Integer roleId = jdbcTemplate.query(
                "select id from tbl_role where code = 'student' limit 1",
                rs -> rs.next() ? rs.getInt("id") : null);
        if (roleId == null) {
            return;
        }

        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from tbl_user_role where user_id = ? and role_id = ?",
                Integer.class,
                userId,
                roleId);
        if (count != null && count == 0) {
            jdbcTemplate.update("insert into tbl_user_role (user_id, role_id) values (?, ?)", userId, roleId);
        }
    }

    /**
     * 根据编码查找角色
     */
    public Role findRoleByCode(String code) {
        return jdbcTemplate.query(
                "select id, code, name, description from tbl_role where code = ? limit 1",
                rs -> rs.next() ? Role.create()
                        .setId(rs.getInt("id"))
                        .setCode(rs.getString("code"))
                        .setName(rs.getString("name"))
                        .setDescription(rs.getString("description")) : null,
                code);
    }

    /**
     * 根据编码查找权限
     */
    public Permission findPermissionByCode(String code) {
        return jdbcTemplate.query(
                "select id, code, name, description from tbl_permission where code = ? limit 1",
                rs -> rs.next() ? Permission.create()
                        .setId(rs.getInt("id"))
                        .setCode(rs.getString("code"))
                        .setName(rs.getString("name"))
                        .setDescription(rs.getString("description")) : null,
                code);
    }

    /** 校验用户是否存在，不存在则抛出 NOT_FOUND 异常 */
    private void ensureUserExists(Integer userId) {
        if (userMapper.selectOneById(userId) == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
    }

    /** 构建 SQL IN 子句的占位符（如 "?,?,?"） */
    private String buildInClause(int size) {
        return String.join(",", java.util.Collections.nCopies(size, "?"));
    }
}