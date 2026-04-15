package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 角色信息响应
 */
@Data
public class RoleResponse {
    /** 角色 ID */
    private Integer id;
    /** 角色编码 */
    private String code;
    /** 角色名称 */
    private String name;
    /** 角色描述 */
    private String description;
}