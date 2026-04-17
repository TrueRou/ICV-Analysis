package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PermissionUpdateRequest {
    @NotBlank(message = "权限名称不能为空")
    private String name;

    private String description;
}
