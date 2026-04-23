package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 角色更新请求。
 */
@Data
public class RoleUpdateRequest {
    /**
     * 角色名称。
     */
    @NotBlank(message = "角色名称不能为空")
    private String name;

    /**
     * 角色描述。
     */
    private String description;
}
