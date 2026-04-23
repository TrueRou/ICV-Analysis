package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 权限创建请求。
 */
@Data
public class PermissionCreateRequest {
    /**
     * 权限编码（唯一标识）。
     */
    @NotBlank(message = "权限编码不能为空")
    private String code;

    /**
     * 权限名称。
     */
    @NotBlank(message = "权限名称不能为空")
    private String name;

    /**
     * 权限描述。
     */
    private String description;
}
