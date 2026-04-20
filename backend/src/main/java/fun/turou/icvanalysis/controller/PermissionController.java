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

/**
 * 权限控制器
 * <p>提供权限管理相关的管理接口，包括权限增删改查等功能</p>
 */
@Validated
@RestController
@RequiredArgsConstructor
public class PermissionController {
    private final PermissionMapper permissionMapper;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;

    /**
     * 获取指定权限信息
     * <p>需要 role:manage 权限</p>
     *
     * @param id 权限 ID
     * @return 权限信息
     */
    @GetMapping("/admin/permissions/{id}")
    @SaCheckPermission("role:manage")
    public CommonResponse<PermissionResponse> getPermission(@PathVariable Integer id) {
        Permission permission = permissionMapper.selectOneById(id);
        if (permission == null) {
            throw ICVAnalysisException.NOT_FOUND.with("权限不存在");
        }
        return CommonResponse.success(toPermissionResponse(permission));
    }

    /**
     * 获取所有权限列表
     * <p>需要 role:manage 权限</p>
     *
     * @return 权限列表
     */
    @GetMapping("/admin/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> listPermissions() {
        List<Permission> permissions = permissionMapper.selectAll();
        List<PermissionResponse> responses = permissions.stream()
                .map(this::toPermissionResponse)
                .collect(Collectors.toList());
        return CommonResponse.success(responses);
    }

    /**
     * 创建新权限
     * <p>需要 role:manage 权限，权限编码必须唯一</p>
     *
     * @param req 权限创建请求
     * @return 创建后的权限信息
     */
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

    /**
     * 更新权限信息
     * <p>需要 role:manage 权限</p>
     *
     * @param id  权限 ID
     * @param req 权限更新请求
     * @return 更新后的权限信息
     */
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

    /**
     * 删除权限
     * <p>需要 role:manage 权限，删除权限会同时解除与所有角色的关联</p>
     *
     * @param id 权限 ID
     * @return 空响应
     */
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

    /**
     * 将 Permission 实体转换为 PermissionResponse DTO
     *
     * @param permission 权限实体
     * @return 权限响应 DTO
     */
    private PermissionResponse toPermissionResponse(Permission permission) {
        PermissionResponse r = new PermissionResponse();
        r.setId(permission.getId());
        r.setCode(permission.getCode());
        r.setName(permission.getName());
        r.setDescription(permission.getDescription());
        return r;
    }
}
