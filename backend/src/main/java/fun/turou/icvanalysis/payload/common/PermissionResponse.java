package fun.turou.icvanalysis.payload.common;

import lombok.Data;

@Data
public class PermissionResponse {
    private Integer id;
    private String code;
    private String name;
    private String description;
}