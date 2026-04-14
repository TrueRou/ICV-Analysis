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

@RestController
@RequiredArgsConstructor
public class AccessController {
    private final IUserService userService;
    private final AuthorizationService authorizationService;

    @GetMapping("/users/me/access")
    public CommonResponse<UserAccessResponse> getCurrentUserAccess(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(authorizationService.getUserAccess(currentUser));
    }

    @GetMapping("/admin/roles")
    public CommonResponse<List<RoleResponse>> listRoles(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        authorizationService.requirePermission(currentUser.getId(), "role:manage");
        return CommonResponse.success(authorizationService.listRoles());
    }

    @GetMapping("/admin/permissions")
    public CommonResponse<List<PermissionResponse>> listPermissions(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        authorizationService.requirePermission(currentUser.getId(), "role:manage");
        return CommonResponse.success(authorizationService.listPermissions());
    }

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