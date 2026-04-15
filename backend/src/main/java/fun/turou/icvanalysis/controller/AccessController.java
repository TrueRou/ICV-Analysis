package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.payload.UserRoleAssignRequest;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.PermissionResponse;
import fun.turou.icvanalysis.payload.common.RoleResponse;
import fun.turou.icvanalysis.payload.common.UserAccessResponse;
import fun.turou.icvanalysis.service.AuthorizationService;
import fun.turou.icvanalysis.service.IUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限访问控制器
 * <p>提供用户权限查询、角色管理、权限列表等接口</p>
 */
@RestController
@RequiredArgsConstructor
public class AccessController {
    private final IUserService userService;
    private final AuthorizationService authorizationService;

    /**
     * 获取当前登录用户的权限信息
     * <p>返回用户拥有的角色列表和权限编码列表</p>
     */
    @GetMapping("/users/me/access")
    public CommonResponse<UserAccessResponse> getCurrentUserAccess(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(authorizationService.getUserAccess(currentUser));
    }

    /**
     * 获取系统所有角色列表
     * <p>需要 role:manage 权限</p>
     */
    @GetMapping("/admin/roles")
    public CommonResponse<List<RoleResponse>> listRoles(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        authorizationService.requirePermission(currentUser.getId(), "role:manage");
        return CommonResponse.success(authorizationService.listRoles());
    }

    /**
     * 获取系统所有权限列表
     * <p>需要 role:manage 权限</p>
     */
    @GetMapping("/admin/permissions")
    public CommonResponse<List<PermissionResponse>> listPermissions(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        authorizationService.requirePermission(currentUser.getId(), "role:manage");
        return CommonResponse.success(authorizationService.listPermissions());
    }

    /**
     * 为指定用户分配角色
     * <p>需要 user:manage 权限，会替换该用户的全部角色</p>
     *
     * @param userId 目标用户 ID
     */
    @PutMapping("/admin/users/{userId}/roles")
    public CommonResponse<UserAccessResponse> assignUserRoles(
            @PathVariable Integer userId,
            @RequestBody @Valid UserRoleAssignRequest request,
            HttpServletRequest httpReq,
            HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(authorizationService.assignRoles(currentUser.getId(), userId, request.getRoleIds()));
    }
}