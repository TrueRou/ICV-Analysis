package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import fun.turou.icvanalysis.payload.common.AuditLogResponse;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.LoginLogResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 审计日志控制器
 * <p>提供审计日志和登录日志的查询接口，用于安全审计和监控</p>
 */
@Validated
@RestController
@RequiredArgsConstructor
public class AuditController {
    private final AuditService auditService;

    /**
     * 获取操作审计日志列表
     * <p>需要 role:manage 权限，支持按操作类型和用户 ID 过滤</p>
     *
     * @param page     页码，默认 1
     * @param pageSize 每页大小，默认 20
     * @param action   操作类型过滤（可选）
     * @param userId   用户 ID 过滤（可选）
     * @return 分页审计日志列表
     */
    @GetMapping("/admin/audit-logs")
    @SaCheckPermission("role:manage")
    public CommonResponse<PageResponse<AuditLogResponse>> listAuditLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Integer userId) {
        return CommonResponse.success(auditService.listAuditLogs(page, pageSize, action, userId));
    }

    /**
     * 获取登录日志列表
     * <p>需要 role:manage 权限，支持按用户名和登录状态过滤</p>
     *
     * @param page     页码，默认 1
     * @param pageSize 每页大小，默认 20
     * @param username 用户名过滤（可选）
     * @param status   登录状态过滤（可选）
     * @return 分页登录日志列表
     */
    @GetMapping("/admin/login-logs")
    @SaCheckPermission("role:manage")
    public CommonResponse<PageResponse<LoginLogResponse>> listLoginLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String status) {
        return CommonResponse.success(auditService.listLoginLogs(page, pageSize, username, status));
    }
}
