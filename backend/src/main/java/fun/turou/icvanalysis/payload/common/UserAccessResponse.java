package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.util.List;

/**
 * 用户权限访问信息响应
 */
@Data
public class UserAccessResponse {
    /** 用户 ID */
    private Integer userId;
    /** 用户名 */
    private String username;
    /** 用户拥有的角色列表 */
    private List<RoleResponse> roles;
    /** 用户拥有的权限编码列表 */
    private List<String> permissions;
}