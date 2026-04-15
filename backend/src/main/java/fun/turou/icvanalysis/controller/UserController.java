package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.internal.util.MapStructUtils;
import fun.turou.icvanalysis.mapper.UserMapper;
import fun.turou.icvanalysis.payload.*;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.UserResponse;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.service.IUserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器
 */
@Validated
@RestController
@RequiredArgsConstructor
public class UserController {
    private final Environment environment;
    private final IUserService userService;
    private final UserMapper userMapper;

    /**
     * 获取当前用户信息
     */
    @GetMapping("/users/me")
    @SaCheckLogin
    public CommonResponse<UserResponse> getCurrentUser() {
        // 从 Sa-Token 获取当前登录用户ID
        int userId = StpUtil.getLoginIdAsInt();
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
        UserResponse response = MapStructUtils.INSTANCE.toUserResponse(user);
        return CommonResponse.success(response);
    }

    /**
     * 更新当前用户信息
     */
    @PatchMapping("/users/me")
    @SaCheckLogin
    public CommonResponse<UserResponse> updateCurrentUser(@RequestBody @Valid UserUpdateRequest req) {
        int userId = StpUtil.getLoginIdAsInt();
        User currentUser = userMapper.selectOneById(userId);
        if (currentUser == null) {
            throw ICVAnalysisException.NOT_FOUND.with("用户不存在");
        }
        userService.update(currentUser, req);
        return CommonResponse.success(MapStructUtils.INSTANCE.toUserResponse(currentUser));
    }

    /**
     * 创建访问令牌（使用 Sa-Token）
     *
     * @param grantType    授权类型，支持 "password" 和 "refresh_token"
     * @param username     用户名（仅在 grant_type 为 "password" 时需要
     * @param password     密码（仅在 grant_type 为 "password" 时需要）
     * @param refreshToken 刷新令牌（仅在 grant_type 为 "refresh_token" 时需要）
     * @return 令牌创建响应
     */
    @PostMapping("/auth/token")
    public UserAuthResponse createToken(
            @RequestParam("grant_type") @Valid @NotBlank(message = "Grant type cannot be blank") String grantType,
            @RequestParam(value = "username", required = false) @Valid String username,
            @RequestParam(value = "password", required = false) @Valid String password,
            @RequestParam(value = "refresh_token", required = false) @Valid String refreshToken) {
        User currentUser;
        if (grantType.equals("password")) {
            UserAuthRequest loginRequest = new UserAuthRequest();
            loginRequest.setUsername(username);
            loginRequest.setPassword(password);

            currentUser = userService.auth(loginRequest);
        } else if (grantType.equals("refresh_token")) {
            if (refreshToken == null)
                throw ICVAnalysisException.VALIDATION_ERROR.with("需要提供 refresh_token");
            // 使用 Sa-Token 验证刷新令牌
            Object loginId = StpUtil.getLoginId();
            currentUser = userMapper.selectOneById(Integer.parseInt(loginId.toString()));
        } else {
            throw ICVAnalysisException.VALIDATION_ERROR.with("不支持的 grant_type 类型");
        }

        // 使用 Sa-Token 登录
        StpUtil.login(currentUser.getId());

        UserAuthResponse response = new UserAuthResponse();
        response.setAccessToken(StpUtil.getTokenValue());
        response.setRefreshToken(StpUtil.getTokenValue()); // Sa-Token 使用同一个 Token
        response.setExpiresIn(StpUtil.getTokenTimeout());
        response.setTokenType("Bearer");
        return response;
    }

    /**
     * 创建用户
     */
    @PostMapping("/auth/register")
    public CommonResponse<UserResponse> register(@RequestBody @Valid UserCreateRequest req) {
        User user = userService.create(req);
        UserResponse response = MapStructUtils.INSTANCE.toUserResponse(user);
        return CommonResponse.success(response);
    }
}
