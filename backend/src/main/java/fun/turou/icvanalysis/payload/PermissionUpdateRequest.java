package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 权限更新请求。
 */
@Data
public class PermissionUpdateRequest {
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
