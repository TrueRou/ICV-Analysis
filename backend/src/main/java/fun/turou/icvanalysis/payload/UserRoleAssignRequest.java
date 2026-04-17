package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 用户角色分配请求
 */
@Data
public class UserRoleAssignRequest {
    /** 要分配的角色 ID 列表 */
    @NotEmpty(message = "角色列表不能为空")
    private List<Integer> roleIds;
}
