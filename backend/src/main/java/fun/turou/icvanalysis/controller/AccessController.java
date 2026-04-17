package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.payload.UserRoleAssignRequest;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.payload.common.PermissionResponse;
import fun.turou.icvanalysis.payload.common.RoleResponse;
import fun.turou.icvanalysis.payload.common.UserAccessResponse;
import fun.turou.icvanalysis.payload.common.UserResponse;
import fun.turou.icvanalysis.service.AuthorizationService;
import fun.turou.icvanalysis.service.IUserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限访问控制器
 * <p>提供用户权限查询、角色管理、权限列表等接口</p>
 */
@Validated
@RestController
@RequiredArgsConstructor
public class AccessController {
    private final IUserService userService;
    private final AuthorizationService authorizationService;

    @GetMapping("/users/me/access")
    @SaCheckPermission(value = "user:access", orRole = "admin")
    public CommonResponse<UserAccessResponse> getCurrentUserAccess() {
        int userId = StpUtil.getLoginIdAsInt();
        User currentUser = userService.getUserById(userId);
        return CommonResponse.success(authorizationService.getUserAccess(currentUser));
    }

    @GetMapping("/admin/users")
    @SaCheckPermission("user:manage")
    public CommonResponse<PageResponse<UserResponse>> pageUsers(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword) {
        return CommonResponse.success(authorizationService.pageUsers(page, size, keyword));
    }

    @GetMapping("/admin/users/{userId}")
    @SaCheckPermission("user:manage")
    public CommonResponse<UserResponse> getUserDetail(@PathVariable Integer userId) {
        return CommonResponse.success(authorizationService.getUserDetail(userId));
    }

    @GetMapping("/admin/users/{userId}/access")
    @SaCheckPermission("user:manage")
    public CommonResponse<UserAccessResponse> getUserAccess(@PathVariable Integer userId) {
        return CommonResponse.success(authorizationService.getUserAccessByUserId(userId));
    }

    @GetMapping("/admin/roles")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<RoleResponse>> listRoles() {
        return CommonResponse.success(authorizationService.listRoles());
    }

    @GetMapping("/admin/roles/page")
    @SaCheckPermission("role:manage")
    public CommonResponse<PageResponse<RoleResponse>> pageRoles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword) {
        return CommonResponse.success(authorizationService.pageRoles(page, size, keyword));
    }

    @GetMapping("/admin/roles/{roleId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<RoleResponse> getRoleDetail(@PathVariable Integer roleId) {
        return CommonResponse.success(authorizationService.getRoleDetail(roleId));
    }

    @PostMapping("/admin/roles")
    @SaCheckPermission("role:manage")
    public CommonResponse<RoleResponse> createRole(@RequestBody @Valid RoleUpsertRequest request) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.createRole(
                currentUserId,
                request.getCode(),
                request.getName(),
                request.getDescription()));
    }

    @PutMapping("/admin/roles/{roleId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<RoleResponse> updateRole(@PathVariable Integer roleId, @RequestBody @Valid RoleUpsertRequest request) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.updateRole(
                currentUserId,
                roleId,
                request.getCode(),
                request.getName(),
                request.getDescription()));
    }

    @DeleteMapping("/admin/roles/{roleId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<Void> deleteRole(@PathVariable Integer roleId) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        authorizationService.deleteRole(currentUserId, roleId);
        return CommonResponse.success(null);
    }

    @GetMapping("/admin/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> listPermissions() {
        return CommonResponse.success(authorizationService.listPermissions());
    }

    @GetMapping("/admin/permissions/page")
    @SaCheckPermission("role:manage")
    public CommonResponse<PageResponse<PermissionResponse>> pagePermissions(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword) {
        return CommonResponse.success(authorizationService.pagePermissions(page, size, keyword));
    }

    @GetMapping("/admin/permissions/{permissionId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<PermissionResponse> getPermissionDetail(@PathVariable Integer permissionId) {
        return CommonResponse.success(authorizationService.getPermissionDetail(permissionId));
    }

    @PostMapping("/admin/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<PermissionResponse> createPermission(@RequestBody @Valid PermissionUpsertRequest request) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.createPermission(
                currentUserId,
                request.getCode(),
                request.getName(),
                request.getDescription()));
    }

    @PutMapping("/admin/permissions/{permissionId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<PermissionResponse> updatePermission(@PathVariable Integer permissionId, @RequestBody @Valid PermissionUpsertRequest request) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.updatePermission(
                currentUserId,
                permissionId,
                request.getCode(),
                request.getName(),
                request.getDescription()));
    }

    @DeleteMapping("/admin/permissions/{permissionId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<Void> deletePermission(@PathVariable Integer permissionId) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        authorizationService.deletePermission(currentUserId, permissionId);
        return CommonResponse.success(null);
    }

    @GetMapping("/admin/roles/{roleId}/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> listRolePermissions(@PathVariable Integer roleId) {
        return CommonResponse.success(authorizationService.listRolePermissions(roleId));
    }

    @PutMapping("/admin/roles/{roleId}/permissions")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> replaceRolePermissions(
            @PathVariable Integer roleId,
            @RequestBody @Valid RolePermissionAssignRequest request) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.replaceRolePermissions(currentUserId, roleId, request.getPermissionIds()));
    }

    @PostMapping("/admin/roles/{roleId}/permissions/{permissionId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> bindRolePermission(
            @PathVariable Integer roleId,
            @PathVariable Integer permissionId) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.bindRolePermission(currentUserId, roleId, permissionId));
    }

    @DeleteMapping("/admin/roles/{roleId}/permissions/{permissionId}")
    @SaCheckPermission("role:manage")
    public CommonResponse<List<PermissionResponse>> unbindRolePermission(
            @PathVariable Integer roleId,
            @PathVariable Integer permissionId) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.unbindRolePermission(currentUserId, roleId, permissionId));
    }

    @PutMapping("/admin/users/{userId}/roles")
    @SaCheckPermission("user:manage")
    public CommonResponse<UserAccessResponse> assignUserRoles(
            @PathVariable Integer userId,
            @RequestBody @Valid UserRoleAssignRequest request) {
        int currentUserId = StpUtil.getLoginIdAsInt();
        return CommonResponse.success(authorizationService.assignRoles(currentUserId, userId, request.getRoleIds()));
    }

    @Data
    public static class RoleUpsertRequest {
        @NotBlank(message = "角色编码不能为空")
        private String code;
        @NotBlank(message = "角色名称不能为空")
        private String name;
        private String description;
    }

    @Data
    public static class PermissionUpsertRequest {
        @NotBlank(message = "权限编码不能为空")
        private String code;
        @NotBlank(message = "权限名称不能为空")
        private String name;
        private String description;
    }

    @Data
    public static class RolePermissionAssignRequest {
        @NotEmpty(message = "权限列表不能为空")
        private List<Integer> permissionIds;
    }
}
