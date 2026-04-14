package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class UserRoleAssignRequest {
    @NotEmpty(message = "角色列表不能为空")
    private List<Integer> roleIds;
}