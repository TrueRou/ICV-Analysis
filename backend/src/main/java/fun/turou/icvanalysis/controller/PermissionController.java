package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.entity.Permission;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.PermissionMapper;
import fun.turou.icvanalysis.payload.PermissionCreateRequest;
import fun.turou.icvanalysis.payload.PermissionUpdateRequest;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.PermissionResponse;
import fun.turou.icvanalysis.service.AuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Validated
@RestController
@RequiredArgsConstructor
public class PermissionController {
    private final PermissionMapper permissionMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;

    @GetMapping("/admin/permissions/{id}")
    @SaCheckPermission("role:manage")
    public CommonResponse<PermissionResponse> getPermission(@PathVariable Integer id) {
        Permission permission = permissionMapper.selectOneById(id);
        if (permission == null) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }
        return CommonResponse.success(toPermissionResponse(permission));
    }

    @GetMapping("/admin/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> listPermissions() {
        List<Permission> permissions = permissionMapper.selectAll();
        List<PermissionResponse> responses = permissions.stream()
                .map(this::toPermissionResponse)
                .collect(Collectors.toList());
        return CommonResponse.success(responses);
    }

    @PostMapping("/admin/permissions")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<PermissionResponse> createPermission(@RequestBody @Valid PermissionCreateRequest req) {
        Integer existing = jdbcTemplate.queryForObject(
                "select count(*) from tbl_permission where code = ?", Integer.class, req.getCode());
        if (existing != null && existing > 0) {
            throw ICVAnalysisException.ALREADY_EXISTS.with("权限编码已存在");
        }

        Permission permission = Permission.create()
                .setCode(req.getCode())
                .setName(req.getName())
                .setDescription(req.getDescription())
                .setCreatedAt(LocalDateTime.now())
                .setUpdatedAt(LocalDateTime.now());
        permissionMapper.insert(permission);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_CREATE,
                AuditService.TARGET_PERMISSION, permission.getId(), req.getCode() + ":" + req.getName(), null);

        return CommonResponse.success(toPermissionResponse(permission));
    }

    @PutMapping("/admin/permissions/{id}")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<PermissionResponse> updatePermission(@PathVariable Integer id,
                                                                 @RequestBody @Valid PermissionUpdateRequest req) {
        Permission permission = permissionMapper.selectOneById(id);
        if (permission == null) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }

        permission.setName(req.getName());
        permission.setDescription(req.getDescription());
        permission.setUpdatedAt(LocalDateTime.now());
        permissionMapper.update(permission);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_UPDATE,
                AuditService.TARGET_PERMISSION, permission.getId(), permission.getCode() + ":" + permission.getName(), null);

        return CommonResponse.success(toPermissionResponse(permission));
    }

    @DeleteMapping("/admin/permissions/{id}")
    @SaCheckPermission("role:manage")
    @Transactional
    public CommonResponse<Void> deletePermission(@PathVariable Integer id) {
        Permission permission = permissionMapper.selectOneById(id);
        if (permission == null) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }

        jdbcTemplate.update("delete from tbl_role_permission where permission_id = ?", id);
        permissionMapper.deleteById(id);

        int operatorId = StpUtil.getLoginIdAsInt();
        auditService.logWithoutRequest(operatorId, AuditService.ACTION_DELETE,
                AuditService.TARGET_PERMISSION, id, permission.getCode(), null);

        return CommonResponse.success(null);
    }

    private PermissionResponse toPermissionResponse(Permission permission) {
        PermissionResponse r = new PermissionResponse();
        r.setId(permission.getId());
        r.setCode(permission.getCode());
        r.setName(permission.getName());
        r.setDescription(permission.getDescription());
        return r;
    }
}
