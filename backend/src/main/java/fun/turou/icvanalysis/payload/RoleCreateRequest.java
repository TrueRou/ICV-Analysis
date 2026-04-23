package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 角色创建请求。
 */
@Data
public class RoleCreateRequest {
    /**
     * 角色编码（唯一标识）。
     */
    @NotBlank(message = "角色编码不能为空")
    private String code;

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
