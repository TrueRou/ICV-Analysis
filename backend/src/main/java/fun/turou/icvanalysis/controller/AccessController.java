package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.UserAccessResponse;
import fun.turou.icvanalysis.service.AuthorizationService;
import fun.turou.icvanalysis.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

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
    @SaCheckPermission(value = "user:access", orRole = "admin")
    public CommonResponse<UserAccessResponse> getCurrentUserAccess() {
        int userId = StpUtil.getLoginIdAsInt();
        User currentUser = userService.getUserById(userId);
        return CommonResponse.success(authorizationService.getUserAccess(currentUser));
    }
}