package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.UserCreateRequest;
import fun.turou.icvanalysis.payload.UserAuthRequest;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.payload.UserUpdateRequest;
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
     * 根据用户ID获取用户信息
     *
     * @param userId 用户ID
     * @return 用户实体对象
     */
    User getUserById(int userId);
}
