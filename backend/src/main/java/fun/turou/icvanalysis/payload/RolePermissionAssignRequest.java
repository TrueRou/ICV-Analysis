package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 角色权限分配请求。
 */
@Data
public class RolePermissionAssignRequest {
    /**
     * 需要绑定到角色的权限 ID 列表。
     */
    @NotEmpty(message = "权限列表不能为空")
    private List<Integer> permissionIds;
}
