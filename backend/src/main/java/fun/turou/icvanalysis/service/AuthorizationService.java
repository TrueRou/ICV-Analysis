package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.Permission;
import fun.turou.icvanalysis.entity.Role;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.UserMapper;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.payload.common.PermissionResponse;
import fun.turou.icvanalysis.payload.common.RoleResponse;
import fun.turou.icvanalysis.payload.common.UserAccessResponse;
import fun.turou.icvanalysis.payload.common.UserResponse;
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
     * 分页查询用户列表
     */
    public PageResponse<UserResponse> pageUsers(Integer page, Integer size, String keyword) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int currentSize = size == null || size < 1 ? 20 : size;
        String searchKeyword = keyword == null ? null : keyword.trim();
        String likeKeyword = searchKeyword == null || searchKeyword.isEmpty() ? null : "%" + searchKeyword + "%";

        Long total = jdbcTemplate.queryForObject(
                "select count(*) from tbl_user where (? is null or cast(id as char) like ? or username like ? or email like ?)",
                Long.class,
                likeKeyword, likeKeyword, likeKeyword, likeKeyword);

        List<UserResponse> items = jdbcTemplate.query(
                "select id, username, email from tbl_user where (? is null or cast(id as char) like ? or username like ? or email like ?) order by id limit ? offset ?",
                (rs, rowNum) -> {
                    UserResponse response = new UserResponse();
                    response.setId(rs.getInt("id"));
                    response.setUsername(rs.getString("username"));
                    response.setEmail(rs.getString("email"));
                    return response;
                },
                likeKeyword, likeKeyword, likeKeyword, likeKeyword, currentSize, (currentPage - 1L) * currentSize);

        PageResponse<UserResponse> response = new PageResponse<>();
        response.setPage(currentPage);
        response.setSize(currentSize);
        response.setTotal(total == null ? 0L : total);
        response.setItems(items);
        return response;
    }

    /**
     * 分页查询角色列表
     */
    public PageResponse<RoleResponse> pageRoles(Integer page, Integer size, String keyword) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int currentSize = size == null || size < 1 ? 20 : size;
        String searchKeyword = keyword == null ? null : keyword.trim();
        String likeKeyword = searchKeyword == null || searchKeyword.isEmpty() ? null : "%" + searchKeyword + "%";

        Long total = jdbcTemplate.queryForObject(
                "select count(*) from tbl_role where (? is null or code like ? or name like ? or description like ?)",
                Long.class,
                likeKeyword, likeKeyword, likeKeyword, likeKeyword);

        List<RoleResponse> items = jdbcTemplate.query(
                "select id, code, name, description from tbl_role where (? is null or code like ? or name like ? or description like ?) order by id limit ? offset ?",
                (rs, rowNum) -> {
                    RoleResponse response = new RoleResponse();
                    response.setId(rs.getInt("id"));
                    response.setCode(rs.getString("code"));
                    response.setName(rs.getString("name"));
                    response.setDescription(rs.getString("description"));
                    return response;
                },
                likeKeyword, likeKeyword, likeKeyword, likeKeyword, currentSize, (currentPage - 1L) * currentSize);

        PageResponse<RoleResponse> response = new PageResponse<>();
        response.setPage(currentPage);
        response.setSize(currentSize);
        response.setTotal(total == null ? 0L : total);
        response.setItems(items);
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
     * 分页查询权限列表
     */
    public PageResponse<PermissionResponse> pagePermissions(Integer page, Integer size, String keyword) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int currentSize = size == null || size < 1 ? 20 : size;
        String searchKeyword = keyword == null ? null : keyword.trim();
        String likeKeyword = searchKeyword == null || searchKeyword.isEmpty() ? null : "%" + searchKeyword + "%";

        Long total = jdbcTemplate.queryForObject(
                "select count(*) from tbl_permission where (? is null or code like ? or name like ? or description like ?)",
                Long.class,
                likeKeyword, likeKeyword, likeKeyword, likeKeyword);

        List<PermissionResponse> items = jdbcTemplate.query(
                "select id, code, name, description from tbl_permission where (? is null or code like ? or name like ? or description like ?) order by id limit ? offset ?",
                (rs, rowNum) -> {
                    PermissionResponse response = new PermissionResponse();
                    response.setId(rs.getInt("id"));
                    response.setCode(rs.getString("code"));
                    response.setName(rs.getString("name"));
                    response.setDescription(rs.getString("description"));
                    return response;
                },
                likeKeyword, likeKeyword, likeKeyword, likeKeyword, currentSize, (currentPage - 1L) * currentSize);

        PageResponse<PermissionResponse> response = new PageResponse<>();
        response.setPage(currentPage);
        response.setSize(currentSize);
        response.setTotal(total == null ? 0L : total);
        response.setItems(items);
        return response;
    }

    /**
     * 查询指定角色详情
     */
    public RoleResponse getRoleDetail(Integer roleId) {
        RoleResponse response = jdbcTemplate.query(
                "select id, code, name, description from tbl_role where id = ? limit 1",
                rs -> rs.next() ? mapRole(rs.getInt("id"), rs.getString("code"), rs.getString("name"), rs.getString("description")) : null,
                roleId);
        if (response == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }
        return response;
    }

    /**
     * 查询指定权限详情
     */
    public PermissionResponse getPermissionDetail(Integer permissionId) {
        PermissionResponse response = jdbcTemplate.query(
                "select id, code, name, description from tbl_permission where id = ? limit 1",
                rs -> rs.next() ? mapPermission(rs.getInt("id"), rs.getString("code"), rs.getString("name"), rs.getString("description")) : null,
                permissionId);
        if (response == null) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }
        return response;
    }

    /**
     * 查询用户基本信息
     */
    public UserResponse getUserDetail(Integer userId) {
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        return response;
    }

    /**
     * 查询指定用户拥有的角色列表
     */
    public List<RoleResponse> listUserRoles(Integer userId) {
        return jdbcTemplate.query(
                "select r.id, r.code, r.name, r.description from tbl_role r join tbl_user_role ur on ur.role_id = r.id where ur.user_id = ? order by r.id",
                (rs, rowNum) -> mapRole(rs.getInt("id"), rs.getString("code"), rs.getString("name"), rs.getString("description")),
                userId);
    }

    /**
     * 查询指定角色拥有的权限列表
     */
    public List<PermissionResponse> listRolePermissions(Integer roleId) {
        return jdbcTemplate.query(
                "select p.id, p.code, p.name, p.description from tbl_permission p join tbl_role_permission rp on rp.permission_id = p.id where rp.role_id = ? order by p.id",
                (rs, rowNum) -> mapPermission(rs.getInt("id"), rs.getString("code"), rs.getString("name"), rs.getString("description")),
                roleId);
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
     * 新建角色
     */
    @Transactional
    public RoleResponse createRole(Integer operatorUserId, String code, String name, String description) {
        requirePermission(operatorUserId, "role:manage");
        ensureRoleCodeAvailable(code, null);
        jdbcTemplate.update(
                "insert into tbl_role (code, name, description) values (?, ?, ?)",
                code, name, description);
        return getRoleByCode(code);
    }

    /**
     * 编辑角色
     */
    @Transactional
    public RoleResponse updateRole(Integer operatorUserId, Integer roleId, String code, String name, String description) {
        requirePermission(operatorUserId, "role:manage");
        ensureRoleExists(roleId);
        ensureRoleCodeAvailable(code, roleId);
        jdbcTemplate.update(
                "update tbl_role set code = ?, name = ?, description = ? where id = ?",
                code, name, description, roleId);
        return getRoleDetail(roleId);
    }

    /**
     * 删除角色
     */
    @Transactional
    public void deleteRole(Integer operatorUserId, Integer roleId) {
        requirePermission(operatorUserId, "role:manage");
        ensureRoleExists(roleId);
        if (isProtectedRole(roleId)) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("系统保留角色不能删除");
        }
        jdbcTemplate.update("delete from tbl_role_permission where role_id = ?", roleId);
        jdbcTemplate.update("delete from tbl_user_role where role_id = ?", roleId);
        jdbcTemplate.update("delete from tbl_role where id = ?", roleId);
    }

    /**
     * 新建权限
     */
    @Transactional
    public PermissionResponse createPermission(Integer operatorUserId, String code, String name, String description) {
        requirePermission(operatorUserId, "role:manage");
        ensurePermissionCodeAvailable(code, null);
        jdbcTemplate.update(
                "insert into tbl_permission (code, name, description) values (?, ?, ?)",
                code, name, description);
        return getPermissionByCode(code);
    }

    /**
     * 编辑权限
     */
    @Transactional
    public PermissionResponse updatePermission(Integer operatorUserId, Integer permissionId, String code, String name, String description) {
        requirePermission(operatorUserId, "role:manage");
        ensurePermissionExists(permissionId);
        ensurePermissionCodeAvailable(code, permissionId);
        jdbcTemplate.update(
                "update tbl_permission set code = ?, name = ?, description = ? where id = ?",
                code, name, description, permissionId);
        return getPermissionDetail(permissionId);
    }

    /**
     * 删除权限
     */
    @Transactional
    public void deletePermission(Integer operatorUserId, Integer permissionId) {
        requirePermission(operatorUserId, "role:manage");
        ensurePermissionExists(permissionId);
        if (isProtectedPermission(permissionId)) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("系统保留权限不能删除");
        }
        jdbcTemplate.update("delete from tbl_role_permission where permission_id = ?", permissionId);
        jdbcTemplate.update("delete from tbl_permission where id = ?", permissionId);
    }

    /**
     * 为指定角色全量设置权限
     */
    @Transactional
    public List<PermissionResponse> replaceRolePermissions(Integer operatorUserId, Integer roleId, List<Integer> permissionIds) {
        requirePermission(operatorUserId, "role:manage");
        ensureRoleExists(roleId);
        ensurePermissionIdsValid(permissionIds);

        jdbcTemplate.update("delete from tbl_role_permission where role_id = ?", roleId);
        for (Integer permissionId : permissionIds) {
            jdbcTemplate.update("insert into tbl_role_permission (role_id, permission_id) values (?, ?)", roleId, permissionId);
        }
        return listRolePermissions(roleId);
    }

    /**
     * 为角色绑定单个权限
     */
    @Transactional
    public List<PermissionResponse> bindRolePermission(Integer operatorUserId, Integer roleId, Integer permissionId) {
        requirePermission(operatorUserId, "role:manage");
        ensureRoleExists(roleId);
        ensurePermissionExists(permissionId);
        jdbcTemplate.update(
                "insert ignore into tbl_role_permission (role_id, permission_id) values (?, ?)",
                roleId, permissionId);
        return listRolePermissions(roleId);
    }

    /**
     * 为角色解绑单个权限
     */
    @Transactional
    public List<PermissionResponse> unbindRolePermission(Integer operatorUserId, Integer roleId, Integer permissionId) {
        requirePermission(operatorUserId, "role:manage");
        ensureRoleExists(roleId);
        ensurePermissionExists(permissionId);
        jdbcTemplate.update(
                "delete from tbl_role_permission where role_id = ? and permission_id = ?",
                roleId, permissionId);
        return listRolePermissions(roleId);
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

        if (roleIds == null || roleIds.isEmpty()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("至少需要分配一个角色");
        }

        ensureRoleIdsValid(roleIds);

        jdbcTemplate.update("delete from tbl_user_role where user_id = ?", targetUserId);
        for (Integer roleId : roleIds) {
            jdbcTemplate.update("insert into tbl_user_role (user_id, role_id) values (?, ?)", targetUserId, roleId);
        }

        User targetUser = userMapper.selectOneById(targetUserId);
        return getUserAccess(targetUser);
    }

    /**
     * 查询指定用户的完整权限信息
     */
    public UserAccessResponse getUserAccessByUserId(Integer userId) {
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
        return getUserAccess(user);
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

    private RoleResponse getRoleByCode(String code) {
        Role role = findRoleByCode(code);
        if (role == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }
        return mapRole(role.getId(), role.getCode(), role.getName(), role.getDescription());
    }

    private PermissionResponse getPermissionByCode(String code) {
        Permission permission = findPermissionByCode(code);
        if (permission == null) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }
        return mapPermission(permission.getId(), permission.getCode(), permission.getName(), permission.getDescription());
    }

    private RoleResponse mapRole(Integer id, String code, String name, String description) {
        RoleResponse response = new RoleResponse();
        response.setId(id);
        response.setCode(code);
        response.setName(name);
        response.setDescription(description);
        return response;
    }

    private PermissionResponse mapPermission(Integer id, String code, String name, String description) {
        PermissionResponse response = new PermissionResponse();
        response.setId(id);
        response.setCode(code);
        response.setName(name);
        response.setDescription(description);
        return response;
    }

    private void ensureUserExists(Integer userId) {
        if (userMapper.selectOneById(userId) == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
    }

    private void ensureRoleExists(Integer roleId) {
        if (jdbcTemplate.queryForObject("select count(*) from tbl_role where id = ?", Integer.class, roleId) == 0) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }
    }

    private void ensurePermissionExists(Integer permissionId) {
        if (jdbcTemplate.queryForObject("select count(*) from tbl_permission where id = ?", Integer.class, permissionId) == 0) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }
    }

    private void ensureRoleCodeAvailable(String code, Integer currentRoleId) {
        Integer exists = jdbcTemplate.queryForObject(
                "select count(*) from tbl_role where code = ? and (? is null or id <> ?)",
                Integer.class,
                code, currentRoleId, currentRoleId);
        if (exists != null && exists > 0) {
            throw ICVAnalysisException.ALREADY_EXISTS.with("角色编码已存在");
        }
    }

    private void ensurePermissionCodeAvailable(String code, Integer currentPermissionId) {
        Integer exists = jdbcTemplate.queryForObject(
                "select count(*) from tbl_permission where code = ? and (? is null or id <> ?)",
                Integer.class,
                code, currentPermissionId, currentPermissionId);
        if (exists != null && exists > 0) {
            throw ICVAnalysisException.ALREADY_EXISTS.with("权限编码已存在");
        }
    }

    private void ensureRoleIdsValid(List<Integer> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        List<Integer> validIds = jdbcTemplate.queryForList(
                "select id from tbl_role where id in (" + buildInClause(roleIds.size()) + ")",
                Integer.class,
                roleIds.toArray());
        if (validIds.size() != roleIds.size()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("存在无效角色 ID");
        }
    }

    private void ensurePermissionIdsValid(List<Integer> permissionIds) {
        if (permissionIds == null || permissionIds.isEmpty()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("权限列表不能为空");
        }
        List<Integer> validIds = jdbcTemplate.queryForList(
                "select id from tbl_permission where id in (" + buildInClause(permissionIds.size()) + ")",
                Integer.class,
                permissionIds.toArray());
        if (validIds.size() != permissionIds.size()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("存在无效权限 ID");
        }
    }

    private boolean isProtectedRole(Integer roleId) {
        String code = jdbcTemplate.query(
                "select code from tbl_role where id = ? limit 1",
                rs -> rs.next() ? rs.getString("code") : null,
                roleId);
        return "admin".equals(code) || "student".equals(code);
    }

    private boolean isProtectedPermission(Integer permissionId) {
        String code = jdbcTemplate.query(
                "select code from tbl_permission where id = ? limit 1",
                rs -> rs.next() ? rs.getString("code") : null,
                permissionId);
        return code != null && code.startsWith("report:export");
    }

    /** 构建 SQL IN 子句的占位符（如 "?,?,?"） */
    private String buildInClause(int size) {
        return String.join(",", java.util.Collections.nCopies(size, "?"));
    }
}
