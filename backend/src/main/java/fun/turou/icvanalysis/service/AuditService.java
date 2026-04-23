package fun.turou.icvanalysis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.turou.icvanalysis.entity.AuditLog;
import fun.turou.icvanalysis.entity.LoginLog;
import fun.turou.icvanalysis.mapper.AuditLogMapper;
import fun.turou.icvanalysis.mapper.LoginLogMapper;
import fun.turou.icvanalysis.payload.common.AuditLogResponse;
import fun.turou.icvanalysis.payload.common.LoginLogResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 审计与登录日志服务。
 *
 * <p>负责记录登录行为、业务审计事件，并提供日志分页查询能力。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogMapper auditLogMapper;
    private final LoginLogMapper loginLogMapper;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public static final String ACTION_LOGIN = "LOGIN";
    public static final String ACTION_LOGOUT = "LOGOUT";
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_ASSIGN_ROLE = "ASSIGN_ROLE";
    public static final String ACTION_ASSIGN_PERMISSION = "ASSIGN_PERMISSION";

    public static final String TARGET_USER = "USER";
    public static final String TARGET_ROLE = "ROLE";
    public static final String TARGET_PERMISSION = "PERMISSION";

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";

    /**
     * 记录登录日志。
     *
     * @param userId 用户 ID
     * @param username 用户名
     * @param success 是否登录成功
     * @param failureReason 失败原因（成功时可为空）
     * @param request HTTP 请求对象
     */
    @Transactional
    public void logLogin(Integer userId, String username, boolean success, String failureReason,
                         HttpServletRequest request) {
        LoginLog loginLog = LoginLog.create()
                .setUserId(userId)
                .setUsername(username)
                .setLoginStatus(success ? STATUS_SUCCESS : STATUS_FAILED)
                .setFailureReason(failureReason)
                .setIpAddress(getClientIp(request))
                .setUserAgent(request.getHeader("User-Agent"))
                .setCreatedAt(LocalDateTime.now());
        loginLogMapper.insert(loginLog);
    }

    /**
     * 记录审计日志（含请求上下文）。
     *
     * @param operatorUserId 操作人用户 ID
     * @param action 操作类型
     * @param targetType 目标类型
     * @param targetId 目标 ID
     * @param targetDesc 目标描述
     * @param details 详情对象（会序列化为 JSON）
     * @param request HTTP 请求对象
     */
    @Transactional
    public void log(Integer operatorUserId, String action, String targetType, Integer targetId,
                    String targetDesc, Object details, HttpServletRequest request) {
        AuditLog auditLog = AuditLog.create()
                .setUserId(operatorUserId)
                .setAction(action)
                .setTargetType(targetType)
                .setTargetId(targetId)
                .setTargetDesc(targetDesc)
                .setDetails(serializeDetails(details))
                .setIpAddress(getClientIp(request))
                .setUserAgent(request != null ? request.getHeader("User-Agent") : null)
                .setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(auditLog);
    }

    /**
     * 记录审计日志（无请求上下文）。
     *
     * @param operatorUserId 操作人用户 ID
     * @param action 操作类型
     * @param targetType 目标类型
     * @param targetId 目标 ID
     * @param targetDesc 目标描述
     * @param details 详情对象（会序列化为 JSON）
     */
    @Transactional
    public void logWithoutRequest(Integer operatorUserId, String action, String targetType, Integer targetId,
                                  String targetDesc, Object details) {
        AuditLog auditLog = AuditLog.create()
                .setUserId(operatorUserId)
                .setAction(action)
                .setTargetType(targetType)
                .setTargetId(targetId)
                .setTargetDesc(targetDesc)
                .setDetails(serializeDetails(details))
                .setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(auditLog);
    }

    /**
     * 分页查询审计日志。
     *
     * @param page 页码（从 1 开始）
     * @param pageSize 每页条数
     * @param action 操作类型筛选（可选）
     * @param userId 用户 ID 筛选（可选）
     * @return 审计日志分页结果
     */
    public PageResponse<AuditLogResponse> listAuditLogs(int page, int pageSize, String action, Integer userId) {
        StringBuilder sql = new StringBuilder(
                "select al.*, u.username from tbl_audit_log al left join tbl_user u on al.user_id = u.id where 1=1");
        StringBuilder countSql = new StringBuilder("select count(*) from tbl_audit_log al where 1=1");

        if (action != null && !action.isEmpty()) {
            sql.append(" and al.action = ?");
            countSql.append(" and al.action = ?");
        }
        if (userId != null) {
            sql.append(" and al.user_id = ?");
            countSql.append(" and al.user_id = ?");
        }

        sql.append(" order by al.created_at desc limit ?, ?");

        Integer total;
        List<AuditLogResponse> items;
        if (action != null && !action.isEmpty() && userId != null) {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, action, userId);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                AuditLogResponse r = new AuditLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setAction(rs.getString("action"));
                r.setTargetType(rs.getString("target_type"));
                r.setTargetId(rs.getInt("target_id"));
                r.setTargetDesc(rs.getString("target_desc"));
                r.setDetails(rs.getString("details"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, action, userId, (page - 1) * pageSize, pageSize);
        } else if (action != null && !action.isEmpty()) {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, action);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                AuditLogResponse r = new AuditLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setAction(rs.getString("action"));
                r.setTargetType(rs.getString("target_type"));
                r.setTargetId(rs.getInt("target_id"));
                r.setTargetDesc(rs.getString("target_desc"));
                r.setDetails(rs.getString("details"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, action, (page - 1) * pageSize, pageSize);
        } else if (userId != null) {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, userId);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                AuditLogResponse r = new AuditLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setAction(rs.getString("action"));
                r.setTargetType(rs.getString("target_type"));
                r.setTargetId(rs.getInt("target_id"));
                r.setTargetDesc(rs.getString("target_desc"));
                r.setDetails(rs.getString("details"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, userId, (page - 1) * pageSize, pageSize);
        } else {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                AuditLogResponse r = new AuditLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setAction(rs.getString("action"));
                r.setTargetType(rs.getString("target_type"));
                r.setTargetId(rs.getInt("target_id"));
                r.setTargetDesc(rs.getString("target_desc"));
                r.setDetails(rs.getString("details"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, (page - 1) * pageSize, pageSize);
        }

        return new PageResponse<AuditLogResponse>() {{
            setPage(page);
            setSize(pageSize);
            setTotal(total.longValue());
            setItems(items);
        }};
    }

    /**
     * 分页查询登录日志。
     *
     * @param page 页码（从 1 开始）
     * @param pageSize 每页条数
     * @param username 用户名筛选（可选）
     * @param status 登录状态筛选（可选）
     * @return 登录日志分页结果
     */
    public PageResponse<LoginLogResponse> listLoginLogs(int page, int pageSize, String username, String status) {
        StringBuilder sql = new StringBuilder(
                "select ll.*, u.username as user_realname from tbl_login_log ll left join tbl_user u on ll.user_id = u.id where 1=1");
        StringBuilder countSql = new StringBuilder("select count(*) from tbl_login_log ll where 1=1");

        if (username != null && !username.isEmpty()) {
            sql.append(" and ll.username = ?");
            countSql.append(" and ll.username = ?");
        }
        if (status != null && !status.isEmpty()) {
            sql.append(" and ll.login_status = ?");
            countSql.append(" and ll.login_status = ?");
        }

        sql.append(" order by ll.created_at desc limit ?, ?");

        Integer total;
        List<LoginLogResponse> items;
        if (username != null && !username.isEmpty() && status != null && !status.isEmpty()) {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, username, status);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                LoginLogResponse r = new LoginLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setLoginStatus(rs.getString("login_status"));
                r.setFailureReason(rs.getString("failure_reason"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, username, status, (page - 1) * pageSize, pageSize);
        } else if (username != null && !username.isEmpty()) {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, username);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                LoginLogResponse r = new LoginLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setLoginStatus(rs.getString("login_status"));
                r.setFailureReason(rs.getString("failure_reason"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, username, (page - 1) * pageSize, pageSize);
        } else if (status != null && !status.isEmpty()) {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, status);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                LoginLogResponse r = new LoginLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setLoginStatus(rs.getString("login_status"));
                r.setFailureReason(rs.getString("failure_reason"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, status, (page - 1) * pageSize, pageSize);
        } else {
            total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class);
            items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
                LoginLogResponse r = new LoginLogResponse();
                r.setId(rs.getInt("id"));
                r.setUserId(rs.getInt("user_id"));
                r.setUsername(rs.getString("username"));
                r.setLoginStatus(rs.getString("login_status"));
                r.setFailureReason(rs.getString("failure_reason"));
                r.setIpAddress(rs.getString("ip_address"));
                Timestamp ts = rs.getTimestamp("created_at");
                r.setCreatedAt(ts != null ? ts.toLocalDateTime().toString() : null);
                return r;
            }, (page - 1) * pageSize, pageSize);
        }

        return new PageResponse<LoginLogResponse>() {{
            setPage(page);
            setSize(pageSize);
            setTotal(total.longValue());
            setItems(items);
        }};
    }

    /**
     * 将审计详情对象序列化为 JSON 字符串。
     *
     * @param details 详情对象
     * @return JSON 字符串；序列化失败时返回对象字符串表示
     */
    private String serializeDetails(Object details) {
        if (details == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize audit details", e);
            return details.toString();
        }
    }

    /**
     * 提取客户端 IP 地址。
     *
     * @param request HTTP 请求
     * @return 客户端 IP，无法获取时返回 {@code null}
     */
    private String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
