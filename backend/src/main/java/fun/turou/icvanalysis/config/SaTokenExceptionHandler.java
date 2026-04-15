package fun.turou.icvanalysis.config;

import cn.dev33.satoken.exception.*;
import cn.dev33.satoken.stp.StpUtil;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Sa-Token 全局异常处理类
 * <p>将 Sa-Token 异常转换为项目统一的响应格式</p>
 */
@Slf4j
@RestControllerAdvice
public class SaTokenExceptionHandler {

    /**
     * 处理未登录异常
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<CommonResponse<Object>> handleNotLoginException(NotLoginException e) {
        log.warn("未登录访问, 类型: {}", e.getType());
        String message;
        String type = e.getType();
        if (NotLoginException.NOT_TOKEN.equals(type)) {
            message = "未提供 Token";
        } else if (NotLoginException.INVALID_TOKEN.equals(type)) {
            message = "无效的 Token";
        } else if (NotLoginException.TOKEN_TIMEOUT.equals(type)) {
            message = "Token 已过期";
        } else if (NotLoginException.BE_REPLACED.equals(type)) {
            message = "Token 已被顶下线";
        } else if (NotLoginException.KICK_OUT.equals(type)) {
            message = "Token 已被踢下线";
        } else if (NotLoginException.TOKEN_FREEZE.equals(type)) {
            message = "Token 已被冻结";
        } else if (NotLoginException.NO_PREFIX.equals(type)) {
            message = "Token 缺少前缀";
        } else {
            message = "未登录，请先登录";
        }
        ICVAnalysisException exception = ICVAnalysisException.INVALID_CREDENTIALS.with(message);
        CommonResponse<Object> response = CommonResponse.error(exception);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    /**
     * 处理缺少权限异常
     */
    @ExceptionHandler(NotPermissionException.class)
    public ResponseEntity<CommonResponse<Object>> handleNotPermissionException(NotPermissionException e) {
        log.warn("权限不足: 需要权限 [{}], 当前用户: {}", e.getPermission(), StpUtil.getLoginIdDefaultNull());
        ICVAnalysisException exception = ICVAnalysisException.FORBIDDEN.with("缺少权限: " + e.getPermission());
        CommonResponse<Object> response = CommonResponse.error(exception);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    /**
     * 处理缺少角色异常
     */
    @ExceptionHandler(NotRoleException.class)
    public ResponseEntity<CommonResponse<Object>> handleNotRoleException(NotRoleException e) {
        log.warn("角色不足: 需要角色 [{}], 当前用户: {}", e.getRole(), StpUtil.getLoginIdDefaultNull());
        ICVAnalysisException exception = ICVAnalysisException.FORBIDDEN.with("缺少角色: " + e.getRole());
        CommonResponse<Object> response = CommonResponse.error(exception);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    /**
     * 处理二级认证异常
     */
    @ExceptionHandler(NotSafeException.class)
    public ResponseEntity<CommonResponse<Object>> handleNotSafeException(NotSafeException e) {
        log.warn("二级认证异常: {}", e.getMessage());
        ICVAnalysisException exception = ICVAnalysisException.FORBIDDEN.with("需要二级认证: " + e.getService());
        CommonResponse<Object> response = CommonResponse.error(exception);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    /**
     * 处理请求参数异常
     */
    @ExceptionHandler(SaTokenException.class)
    public ResponseEntity<CommonResponse<Object>> handleSaTokenException(SaTokenException e) {
        log.error("Sa-Token 异常: {}", e.getMessage(), e);
        ICVAnalysisException exception = ICVAnalysisException.BAD_REQUEST.with("请求异常: " + e.getMessage());
        CommonResponse<Object> response = CommonResponse.error(exception);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }
}
