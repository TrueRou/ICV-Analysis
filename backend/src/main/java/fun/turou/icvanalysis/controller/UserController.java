package fun.turou.icvanalysis.controller;

import cn.hutool.jwt.JWT;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.internal.util.MapStructUtils;
import fun.turou.icvanalysis.mapper.UserMapper;
import fun.turou.icvanalysis.payload.*;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.UserResponse;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.service.IUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
    public CommonResponse<UserResponse> getCurrentUser(HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User user = userService.auth(httpReq, httpResp, false);
        UserResponse response = MapStructUtils.INSTANCE.toUserResponse(user);
        return CommonResponse.success(response);
    }

    /**
     * 更新当前用户信息
     */
    @PatchMapping("/users/me")
    public CommonResponse<UserResponse> updateCurrentUser(@RequestBody @Valid UserUpdateRequest req,
            HttpServletRequest httpReq, HttpServletResponse httpResp) {
        User user = userService.auth(httpReq, httpResp, false);
        User currentUser = userMapper.selectOneById(user.getId()); // 保证是最新数据
        userService.update(currentUser, req);
        return CommonResponse.success(MapStructUtils.INSTANCE.toUserResponse(user));
    }

    /**
     * 创建访问令牌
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
            JWT jwt = userService.verifyRefreshToken(refreshToken);
            currentUser = userMapper.selectOneById(Integer.parseInt(jwt.getPayload("sub").toString()));
        } else {
            throw ICVAnalysisException.VALIDATION_ERROR.with("不支持的 grant_type 类型");
        }

        UserAuthResponse response = new UserAuthResponse();
        int offsetMinute = Integer.parseInt(environment.getProperty("icvanalysis.jwt.access-expiration-minutes", "60"));
        response.setAccessToken(userService.generateAccessToken(currentUser));
        response.setRefreshToken(userService.generateRefreshToken(currentUser));
        response.setExpiresIn(offsetMinute * 60L);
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

    @PostMapping("/auth/logout")
    public CommonResponse<String> logout() {
        return CommonResponse.success("已退出登录，请客户端自行清理令牌");
    }
}
