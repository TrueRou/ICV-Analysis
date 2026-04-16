package fun.turou.icvanalysis.service;

import cn.hutool.jwt.JWT;
import fun.turou.icvanalysis.payload.UserCreateRequest;
import fun.turou.icvanalysis.payload.UserAuthRequest;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.payload.UserUpdateRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

/**
 * 用户服务接口
 * <p>
 * 提供用户认证、注册和令牌管理等核心功能。
 * 包含对用户数据的访问控制和权限管理方法。
 * </p>
 *
 * @author TuRou
 * @since 2025-09-08
 */
public interface IUserService {

    /**
     * 根据会话或者 JWT 进行认证登录，返回用户实体
     *
     * @param req            HTTP 请求对象
     * @param resp           HTTP 响应对象，用于刷新或清除 Cookie
     * @param allowAnonymous 是否允许匿名访问
     * @return 用户实体对象（可能为空）
     */
    User auth(HttpServletRequest req, HttpServletResponse resp, boolean allowAnonymous);

    /**
     * 根据认证策略进行认证登录，返回用户实体
     *
     * @param req 用户登录请求
     */
    User auth(UserAuthRequest req);

    /**
     * 创建新用户
     *
     * @param req 用户注册请求参数
     * @return 创建的用户实体对象
     */
    User create(UserCreateRequest req);

    /**
     * 创建带有指定权限列表的新用户
     *
     * @param req         用户注册请求参数
     * @param permissions 用户权限列表
     * @return 创建的用户实体对象
     */
    User create(UserCreateRequest req, List<String> permissions);

    /**
     * 更新用户信息
     *
     * @param user 需要更新的用户实体对象
     * @param req  用户更新请求参数
     * @return 更新后的用户实体对象
     */
    User update(User user, UserUpdateRequest req);

    /**
     * 验证 JWT 访问令牌的有效性
     *
     * @param token JWT 令牌字符串
     * @return JWT 对象
     */
    JWT verifyAccessToken(String token);

    /**
     * 验证 JWT 刷新令牌的有效性
     *
     * @param token JWT 令牌字符串
     * @return JWT 对象
     */
    JWT verifyRefreshToken(String token);

    /**
     * 为用户生成访问令牌
     *
     * @param user 用户实体对象
     * @return 访问令牌字符串
     */
    String generateAccessToken(User user);

    /**
     * 为用户生成刷新令牌
     *
     * @param user 用户实体对象
     * @return 刷新令牌字符串
     */
    String generateRefreshToken(User user);

    /**
     * 根据用户ID获取用户信息
     *
     * @param userId 用户ID
     * @return 用户实体对象
     */
    User getUserById(int userId);
}
