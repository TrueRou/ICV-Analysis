package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class RolePermissionAssignRequest {
    @NotEmpty(message = "权限列表不能为空")
    private List<Integer> permissionIds;
}
