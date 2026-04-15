package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 权限信息响应
 */
@Data
public class PermissionResponse {
    /** 权限 ID */
    private Integer id;
    /** 权限编码 */
    private String code;
    /** 权限名称 */
    private String name;
    /** 权限描述 */
    private String description;
}