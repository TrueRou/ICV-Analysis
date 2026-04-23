package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 审计日志响应。
 */
@Data
public class AuditLogResponse {
    /** 审计日志 ID。 */
    private Integer id;
    /** 操作用户 ID。 */
    private Integer userId;
    /** 操作用户名。 */
    private String username;
    /** 操作类型。 */
    private String action;
    /** 目标类型。 */
    private String targetType;
    /** 目标 ID。 */
    private Integer targetId;
    /** 目标描述。 */
    private String targetDesc;
    /** 扩展详情（JSON 字符串）。 */
    private String details;
    /** 客户端 IP。 */
    private String ipAddress;
    /** 创建时间。 */
    private String createdAt;
}
