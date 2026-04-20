package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.UserMapper;
import fun.turou.icvanalysis.payload.UserRoleAssignRequest;
import fun.turou.icvanalysis.payload.UserUpdateAdminRequest;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.payload.common.RoleResponse;
import fun.turou.icvanalysis.payload.common.UserResponse;
import fun.turou.icvanalysis.service.AuditService;
import fun.turou.icvanalysis.service.AuthorizationService;
import fun.turou.icvanalysis.internal.util.MapStructUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理员用户控制器
 * <p>提供用户管理相关的管理接口，包括用户查询、更新、删除和角色分配等功能</p>
 */
@Validated
@RestController
@RequiredArgsConstructor
public class AdminUserController {
    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    /**
     * 获取用户列表
     * <p>支持按用户名模糊搜索，需要 user:manage 权限</p>
     *
     * @param page     页码，默认 1
     * @param pageSize 每页大小，默认 20
     * @param username 用户名搜索关键字（可选）
     * @return 分页用户列表
     */
    @GetMapping("/admin/users")
    @SaCheckPermission("user:manage")
    public CommonResponse<PageResponse<UserResponse>> listUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String username) {
        StringBuilder sql = new StringBuilder("select * from tbl_user where 1=1");
        StringBuilder countSql = new StringBuilder("select count(*) from tbl_user where 1=1");

        if (username != null && !username.isEmpty()) {
            sql.append(" and username like ?");
            countSql.append(" and username like ?");
        }

        sql.append(" order by id limit ?, ?");

        Integer total;
        List<UserResponse> items;
        if (username != null && !username.isEmpty()) {
            String likePattern = "%" + username + "%";
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, likePattern);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                UserResponse r = new UserResponse();
                r.setId(rs.getInt("id"));
                r.setUsername(rs.getString("username"));
                r.setEmail(rs.getString("email"));
                return r;
            }, likePattern, (page - 1) * pageSize, pageSize);
        } else {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                UserResponse r = new UserResponse();
                r.setId(rs.getInt("id"));
                r.setUsername(rs.getString("username"));
                r.setEmail(rs.getString("email"));
                return r;
            }, (page - 1) * pageSize, pageSize);
        }

        return CommonResponse.success(new PageResponse<UserResponse>() {{
            setPage(page);
            setSize(pageSize);
            setTotal(total.longValue());
            setItems(items);
        }});
    }

    /**
     * 获取指定用户信息
     * <p>需要 user:manage 权限</p>
     *
     * @param id 用户 ID
     * @return 用户信息
     */
    @GetMapping("/admin/users/{id}")
    @SaCheckPermission("user:manage")
    public CommonResponse<UserResponse> getUser(@PathVariable Integer id) {
        User user = userMapper.selectOneById(id);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
        return CommonResponse.success(MapStructUtils.INSTANCE.toUserResponse(user));
    }

    /**
     * 更新用户信息
     * <p>需要 user:manage 权限，支持更新邮箱和密码</p>
     *
     * @param id  用户 ID
     * @param req 更新请求
     * @return 更新后的用户信息
     */
    @PutMapping("/admin/users/{id}")
    @SaCheckPermission("user:manage")
    @Transactional
    public CommonResponse<UserResponse> updateUser(@PathVariable Integer id,
                                                     @RequestBody @Valid UserUpdateAdminRequest req) {
        User user = userMapper.selectOneById(id);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }

        if (req.getEmail() != null) {
            user.setEmail(req.getEmail());
        }
        if (req.getPassword() != null) {
            user.setPassword(req.getPassword());
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.update(user);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_UPDATE,
                AuditService.TARGET_USER, id, user.getUsername(), Map.of("updatedFields", req.getEmail() != null ? "email" : "password"));

        return CommonResponse.success(MapStructUtils.INSTANCE.toUserResponse(user));
    }

    /**
     * 删除用户
     * <p>需要 user:manage 权限，不能删除当前登录用户</p>
     *
     * @param id 用户 ID
     * @return 空响应
     */
    @DeleteMapping("/admin/users/{id}")
    @SaCheckPermission("user:manage")
    @Transactional
    public CommonResponse<Void> deleteUser(@PathVariable Integer id) {
        User user = userMapper.selectOneById(id);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
        if (id == StpUtil.getLoginIdAsInt()) {
            throw ICVAnalysisException.FORBIDDEN.with("不能删除当前登录用户");
        }

        jdbcTemplate.update("delete from tbl_user_role where user_id = ?", id);
        userMapper.deleteById(id);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_DELETE,
                AuditService.TARGET_USER, id, user.getUsername(), null);

        return CommonResponse.success(null);
    }

    /**
     * 获取用户的角色列表
     * <p>需要 user:manage 权限</p>
     *
     * @param id 用户 ID
     * @return 角色列表
     */
    @GetMapping("/admin/users/{id}/roles")
    @SaCheckPermission("user:manage")
    public CommonResponse<List<RoleResponse>> getUserRoles(@PathVariable Integer id) {
        User user = userMapper.selectOneById(id);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }

        List<RoleResponse> roles = jdbcTemplate.query(
                "select r.id, r.code, r.name, r.description from tbl_role r " +
                        "join tbl_user_role ur on ur.role_id = r.id " +
                        "where ur.user_id = ? order by r.id",
                (rs, rowNum) -> {
                    RoleResponse r = new RoleResponse();
                    r.setId(rs.getInt("id"));
                    r.setCode(rs.getString("code"));
                    r.setName(rs.getString("name"));
                    r.setDescription(rs.getString("description"));
                    return r;
                },
                id);

        return CommonResponse.success(roles);
    }

    /**
     * 为用户分配角色
     * <p>需要 user:manage 权限，会替换用户的全部角色</p>
     *
     * @param id  用户 ID
     * @param req 角色分配请求
     * @return 分配结果
     */
    @PutMapping("/admin/users/{id}/roles")
    @SaCheckPermission("user:manage")
    @Transactional
    public CommonResponse<Map<String, Object>> assignUserRoles(
            @PathVariable Integer id,
            @RequestBody @Valid UserRoleAssignRequest req) {
        User user = userMapper.selectOneById(id);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }

        if (req.getRoleIds() == null || req.getRoleIds().isEmpty()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("至少需要分配一个角色");
        }

        Integer validCount = jdbcTemplate.queryForObject(
                "select count(*) from tbl_role where id in (" +
                        req.getRoleIds().stream().map(String::valueOf).collect(Collectors.joining(",")) + ")",
                Integer.class);
        if (validCount == null || validCount != req.getRoleIds().size()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("存在无效的角色ID");
        }

        jdbcTemplate.update("delete from tbl_user_role where user_id = ?", id);
        for (Integer roleId : req.getRoleIds()) {
            jdbcTemplate.update("insert into tbl_user_role (user_id, role_id, created_at) values (?, ?, ?)",
                    id, roleId, LocalDateTime.now());
        }

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_ASSIGN_ROLE,
                AuditService.TARGET_USER, id, user.getUsername(), Map.of("roleIds", req.getRoleIds()));

        List<Map<String, Object>> roles = jdbcTemplate.queryForList(
                "select r.id, r.code, r.name, r.description from tbl_role r " +
                        "join tbl_user_role ur on ur.role_id = r.id " +
                        "where ur.user_id = ? order by r.id", id);

        return CommonResponse.success(Map.of("roles", roles));
    }
}
