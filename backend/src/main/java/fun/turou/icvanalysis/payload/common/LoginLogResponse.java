package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 登录日志响应。
 */
@Data
public class LoginLogResponse {
    /** 日志 ID。 */
    private Integer id;
    /** 用户 ID。 */
    private Integer userId;
    /** 用户名。 */
    private String username;
    /** 登录状态（SUCCESS/FAILED）。 */
    private String loginStatus;
    /** 登录失败原因。 */
    private String failureReason;
    /** 客户端 IP。 */
    private String ipAddress;
    /** 创建时间。 */
    private String createdAt;
}
