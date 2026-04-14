package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.util.List;

@Data
public class UserAccessResponse {
    private Integer userId;
    private String username;
    private List<RoleResponse> roles;
    private List<String> permissions;
}