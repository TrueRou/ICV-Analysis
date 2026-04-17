package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import fun.turou.icvanalysis.payload.common.AuditLogResponse;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.LoginLogResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@org.springframework.validation.annotation.Validated
@RestController
@RequiredArgsConstructor
public class AuditController {
    private final AuditService auditService;

    @GetMapping("/admin/audit-logs")
    @SaCheckPermission("role:manage")
    public CommonResponse<PageResponse<AuditLogResponse>> listAuditLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Integer userId) {
        return CommonResponse.success(auditService.listAuditLogs(page, pageSize, action, userId));
    }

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
