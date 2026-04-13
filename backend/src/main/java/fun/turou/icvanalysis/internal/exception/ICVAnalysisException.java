package fun.turou.icvanalysis.internal.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public class ICVAnalysisException extends RuntimeException {
    private HttpStatus httpStatus;
    private String message;

    public static final ICVAnalysisException NOT_FOUND = new ICVAnalysisException(HttpStatus.NOT_FOUND, "资源不存在");
    public static final ICVAnalysisException ALREADY_EXISTS = new ICVAnalysisException(HttpStatus.CONFLICT, "资源已存在");
    public static final ICVAnalysisException INVALID_CREDENTIALS = new ICVAnalysisException(HttpStatus.UNAUTHORIZED,
            "无效的凭据");
    public static final ICVAnalysisException VALIDATION_ERROR = new ICVAnalysisException(HttpStatus.BAD_REQUEST,
            "验证错误");
    public static final ICVAnalysisException EXPIRED_CREDENTIALS = new ICVAnalysisException(HttpStatus.UNAUTHORIZED,
            "凭据已过期");
    public static final ICVAnalysisException FORBIDDEN = new ICVAnalysisException(HttpStatus.FORBIDDEN, "没有权限执行该操作");
    public static final ICVAnalysisException BAD_REQUEST = new ICVAnalysisException(HttpStatus.BAD_REQUEST, "错误的请求");
    public static final ICVAnalysisException INTERNAL_SERVER_ERROR = new ICVAnalysisException(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "内部错误");
    public static final ICVAnalysisException SERVICE_UNAVAILABLE = new ICVAnalysisException(
            HttpStatus.SERVICE_UNAVAILABLE,
            "服务不可用");

    public ICVAnalysisException with(String message) {
        return new ICVAnalysisException(this.httpStatus, message);
    }
}
