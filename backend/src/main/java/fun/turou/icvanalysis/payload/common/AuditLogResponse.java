package fun.turou.icvanalysis.payload.common;

import lombok.Data;

@Data
public class AuditLogResponse {
    private Integer id;
    private Integer userId;
    private String username;
    private String action;
    private String targetType;
    private Integer targetId;
    private String targetDesc;
    private String details;
    private String ipAddress;
    private String createdAt;
}
