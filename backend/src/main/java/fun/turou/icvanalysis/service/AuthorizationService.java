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

@Service
@RequiredArgsConstructor
public class AuthorizationService {
    private final JdbcTemplate jdbcTemplate;
    private final UserMapper userMapper;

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

    public Set<String> getUserPermissionCodes(Integer userId) {
        List<String> permissionCodes = jdbcTemplate.queryForList(
                "select distinct p.code from tbl_permission p join tbl_role_permission rp on rp.permission_id = p.id join tbl_user_role ur on ur.role_id = rp.role_id where ur.user_id = ? order by p.code",
                String.class,
                userId);
        return new LinkedHashSet<>(permissionCodes);
    }

    public void requirePermission(Integer userId, String permissionCode) {
        if (!getUserPermissionCodes(userId).contains(permissionCode)) {
            throw ICVAnalysisException.FORBIDDEN.with("缺少权限: " + permissionCode);
        }
    }

    public boolean hasPermission(Integer userId, String permissionCode) {
        return getUserPermissionCodes(userId).contains(permissionCode);
    }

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

    private void ensureUserExists(Integer userId) {
        if (userMapper.selectOneById(userId) == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
    }

    private String buildInClause(int size) {
        return String.join(",", java.util.Collections.nCopies(size, "?"));
    }
}