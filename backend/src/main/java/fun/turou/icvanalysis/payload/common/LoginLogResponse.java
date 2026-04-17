package fun.turou.icvanalysis.payload.common;

import lombok.Data;

@Data
public class LoginLogResponse {
    private Integer id;
    private Integer userId;
    private String username;
    private String loginStatus;
    private String failureReason;
    private String ipAddress;
    private String createdAt;
}
