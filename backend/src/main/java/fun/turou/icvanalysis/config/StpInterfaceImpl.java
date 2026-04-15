package fun.turou.icvanalysis.config;

import cn.dev33.satoken.stp.StpInterface;
import fun.turou.icvanalysis.service.AuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 自定义权限验证接口扩展
 * <p>Sa-Token 通过此接口获取用户的权限和角色列表</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    private final AuthorizationService authorizationService;

    /**
     * 返回指定账号id所拥有的权限码集合
     *
     * @param loginId   账号id
     * @param loginType 账号类型
     * @return 该账号id具有的权限码集合
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        try {
            Integer userId = Integer.parseInt(loginId.toString());
            List<String> permissions = new ArrayList<>(authorizationService.getUserPermissionCodes(userId));
            log.debug("获取用户 [{}] 权限列表: {}", userId, permissions);
            return permissions;
        } catch (Exception e) {
            log.error("获取用户 [{}] 权限列表失败: {}", loginId, e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 返回指定账号id所拥有的角色标识集合
     *
     * @param loginId   账号id
     * @param loginType 账号类型
     * @return 该账号id具有的角色标识集合
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        try {
            Integer userId = Integer.parseInt(loginId.toString());
            List<String> roles = authorizationService.listUserRoles(userId)
                    .stream()
                    .map(role -> role.getCode())
                    .toList();
            log.debug("获取用户 [{}] 角色列表: {}", userId, roles);
            return roles;
        } catch (Exception e) {
            log.error("获取用户 [{}] 角色列表失败: {}", loginId, e.getMessage());
            return new ArrayList<>();
        }
    }
}
