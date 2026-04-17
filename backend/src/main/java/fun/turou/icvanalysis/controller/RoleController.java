package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.entity.Role;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.RoleMapper;
import fun.turou.icvanalysis.payload.RoleCreateRequest;
import fun.turou.icvanalysis.payload.RolePermissionAssignRequest;
import fun.turou.icvanalysis.payload.RoleUpdateRequest;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.PermissionResponse;
import fun.turou.icvanalysis.payload.common.RoleResponse;
import fun.turou.icvanalysis.service.AuditService;
import fun.turou.icvanalysis.service.AuthorizationService;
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

@Validated
@RestController
@RequiredArgsConstructor
public class RoleController {
    private final RoleMapper roleMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    @GetMapping("/admin/roles/{id}")
    @SaCheckPermission("role:manage")
    public CommonResponse<RoleResponse> getRole(@PathVariable Integer id) {
        Role role = roleMapper.selectOneById(id);
        if (role == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }
        return CommonResponse.success(toRoleResponse(role));
    }

    @GetMapping("/admin/roles")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<RoleResponse>> listRoles() {
        List<Role> roles = roleMapper.selectAll();
        List<RoleResponse> responses = roles.stream()
                .map(this::toRoleResponse)
                .collect(Collectors.toList());
        return CommonResponse.success(responses);
    }

    @PostMapping("/admin/roles")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<RoleResponse> createRole(@RequestBody @Valid RoleCreateRequest req) {
        Integer existing = jdbcTemplate.queryForObject(
                "select count(*) from tbl_role where code = ?", Integer.class, req.getCode());
        if (existing != null && existing > 0) {
            throw ICVAnalysisException.ALREADY_EXISTS.with("角色编码已存在");
        }

        Role role = Role.create()
                .setCode(req.getCode())
                .setName(req.getName())
                .setDescription(req.getDescription())
                .setCreatedAt(LocalDateTime.now())
                .setUpdatedAt(LocalDateTime.now());
        roleMapper.insert(role);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_CREATE,
                AuditService.TARGET_ROLE, role.getId(), req.getCode() + ":" + req.getName(), null);

        return CommonResponse.success(toRoleResponse(role));
    }

    @PutMapping("/admin/roles/{id}")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<RoleResponse> updateRole(@PathVariable Integer id,
                                                   @RequestBody @Valid RoleUpdateRequest req) {
        Role role = roleMapper.selectOneById(id);
        if (role == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }

        role.setName(req.getName());
        role.setDescription(req.getDescription());
        role.setUpdatedAt(LocalDateTime.now());
        roleMapper.update(role);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_UPDATE,
                AuditService.TARGET_ROLE, role.getId(), role.getCode() + ":" + role.getName(), null);

        return CommonResponse.success(toRoleResponse(role));
    }

    @DeleteMapping("/admin/roles/{id}")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<Void> deleteRole(@PathVariable Integer id) {
        Role role = roleMapper.selectOneById(id);
        if (role == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }
        if ("admin".equals(role.getCode())) {
            throw ICVAnalysisException.FORBIDDEN.with("不能删除管理员角色");
        }

        jdbcTemplate.update("delete from tbl_role_permission where role_id = ?", id);
        jdbcTemplate.update("delete from tbl_user_role where role_id = ?", id);
        roleMapper.deleteById(id);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_DELETE,
                AuditService.TARGET_ROLE, id, role.getCode(), null);

        return CommonResponse.success(null);
    }

    @GetMapping("/admin/roles/{id}/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> getRolePermissions(@PathVariable Integer id) {
        Role role = roleMapper.selectOneById(id);
        if (role == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }

        List<PermissionResponse> permissions = jdbcTemplate.query(
                "select p.id, p.code, p.name, p.description from tbl_permission p " +
                        "join tbl_role_permission rp on rp.permission_id = p.id " +
                        "where rp.role_id = ? order by p.id",
                (rs, rowNum) -> {
                    PermissionResponse r = new PermissionResponse();
                    r.setId(rs.getInt("id"));
                    r.setCode(rs.getString("code"));
                    r.setName(rs.getString("name"));
                    r.setDescription(rs.getString("description"));
                    return r;
                },
                id);

        return CommonResponse.success(permissions);
    }

    @PutMapping("/admin/roles/{id}/permissions")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<List<PermissionResponse>> assignPermissions(
            @PathVariable Integer id,
            @RequestBody @Valid RolePermissionAssignRequest req) {
        Role role = roleMapper.selectOneById(id);
        if (role == null) {
            throw ICVAnalysisException.NOT_FOUND.with("角色不存在");
        }

        Integer validCount = jdbcTemplate.queryForObject(
                "select count(*) from tbl_permission where id in (" +
                        String.join(",", req.getPermissionIds().stream().map(String::valueOf).collect(Collectors.joining(","))) + ")",
                Integer.class);
        if (validCount == null || validCount != req.getPermissionIds().size()) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("存在无效的权限ID");
        }

        jdbcTemplate.update("delete from tbl_role_permission where role_id = ?", id);
        for (Integer permId : req.getPermissionIds()) {
            jdbcTemplate.update("insert into tbl_role_permission (role_id, permission_id, created_at) values (?, ?, ?)",
                    id, permId, LocalDateTime.now());
        }

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_ASSIGN_PERMISSION,
                AuditService.TARGET_ROLE, id, role.getCode(), Map.of("permissionIds", req.getPermissionIds()));

        List<PermissionResponse> permissions = jdbcTemplate.query(
                "select p.id, p.code, p.name, p.description from tbl_permission p " +
                        "join tbl_role_permission rp on rp.permission_id = p.id " +
                        "where rp.role_id = ? order by p.id",
                (rs, rowNum) -> {
                    PermissionResponse r = new PermissionResponse();
                    r.setId(rs.getInt("id"));
                    r.setCode(rs.getString("code"));
                    r.setName(rs.getString("name"));
                    r.setDescription(rs.getString("description"));
                    return r;
                },
                id);

        return CommonResponse.success(permissions);
    }

    private RoleResponse toRoleResponse(Role role) {
        RoleResponse r = new RoleResponse();
        r.setId(role.getId());
        r.setCode(role.getCode());
        r.setName(role.getName());
        r.setDescription(role.getDescription());
        return r;
    }
}
