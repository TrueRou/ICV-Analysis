package fun.turou.icvanalysis.service;

import cn.dev33.satoken.stp.StpUtil;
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

    public PageResponse<AuditLogResponse> listAuditLogs(int page, int pageSize, String action, Integer userId) {
        StringBuilder sql = new StringBuilder(
                "select al.*, u.username from tbl_audit_log al left join tbl_user u on al.user_id = u.id where 1=1");
        StringBuilder countSql = new StringBuilder("select count(*) from tbl_audit_log al where 1=1");

        if (action != null && !action.isEmpty()) {
            sql.append(" and al.action = '").append(action).append("'");
            countSql.append(" and al.action = '").append(action).append("'");
        }
        if (userId != null) {
            sql.append(" and al.user_id = ").append(userId);
            countSql.append(" and al.user_id = ").append(userId);
        }

        sql.append(" order by al.created_at desc limit ").append((page - 1) * pageSize).append(", ").append(pageSize);

        Integer total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class);

        List<AuditLogResponse> items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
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
        });

        return new PageResponse<AuditLogResponse>() {{
            setPage(page);
            setSize(pageSize);
            setTotal(total.longValue());
            setItems(items);
        }};
    }

    public PageResponse<LoginLogResponse> listLoginLogs(int page, int pageSize, String username, String status) {
        StringBuilder sql = new StringBuilder(
                "select ll.*, u.username as user_realname from tbl_login_log ll left join tbl_user u on ll.user_id = u.id where 1=1");
        StringBuilder countSql = new StringBuilder("select count(*) from tbl_login_log ll where 1=1");

        if (username != null && !username.isEmpty()) {
            sql.append(" and ll.username = '").append(username).append("'");
            countSql.append(" and ll.username = '").append(username).append("'");
        }
        if (status != null && !status.isEmpty()) {
            sql.append(" and ll.login_status = '").append(status).append("'");
            countSql.append(" and ll.login_status = '").append(status).append("'");
        }

        sql.append(" order by ll.created_at desc limit ").append((page - 1) * pageSize).append(", ").append(pageSize);

        Integer total = jdbcTemplate.queryForObject(countSql.toString(), Integer.class);

        List<LoginLogResponse> items = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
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
        });

        return new PageResponse<LoginLogResponse>() {{
            setPage(page);
            setSize(pageSize);
            setTotal(total.longValue());
            setItems(items);
        }};
    }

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
