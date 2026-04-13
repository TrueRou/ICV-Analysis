package fun.turou.icvanalysis.internal.exception;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.mybatisflex.core.transaction.TransactionException;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.List;

@ControllerAdvice
public class ICVAnalysisExceptionHandler {

    private ResponseEntity<CommonResponse<Object>> createResponse(ICVAnalysisException icvanalysisException) {
        CommonResponse<Object> response = CommonResponse.error(icvanalysisException);
        return ResponseEntity.status(icvanalysisException.getHttpStatus()).body(response);
    }

    /**
     * 处理业务内部异常
     */
    @ExceptionHandler(ICVAnalysisException.class)
    public ResponseEntity<CommonResponse<Object>> icvanalysisException(ICVAnalysisException e) {
        return createResponse(e);
    }

    @ExceptionHandler(TransactionException.class)
    public ResponseEntity<CommonResponse<Object>> transactionException(TransactionException e) {
        if (e.getCause() instanceof ICVAnalysisException icvanalysisException) {
            return createResponse(icvanalysisException);
        }
        e.printStackTrace();
        return createResponse(ICVAnalysisException.INTERNAL_SERVER_ERROR.with("数据库事务异常"));
    }

    /**
     * 处理请求体验证错误
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<CommonResponse<Object>> validationBodyException(BindingResult exceptions) {
        if (exceptions.hasErrors()) {
            List<ObjectError> errors = exceptions.getAllErrors();
            if (!errors.isEmpty()) {
                return createResponse(
                        ICVAnalysisException.VALIDATION_ERROR.with(errors.getFirst().getDefaultMessage()));
            }
        }
        return createResponse(ICVAnalysisException.BAD_REQUEST.with("请求参数错误"));
    }

    @ExceptionHandler(ServletRequestBindingException.class)
    public ResponseEntity<CommonResponse<Object>> validationBodyException(ServletRequestBindingException exceptions) {
        return createResponse(ICVAnalysisException.VALIDATION_ERROR.with(exceptions.getDetailMessageCode()));
    }

    /**
     * 处理各种请求错误的情况
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<CommonResponse<Object>> formatException(HttpMessageNotReadableException e) {
        // 处理 JSON 解析异常
        if (e.getCause() instanceof InvalidFormatException) {
            // 处理枚举类转义失败的
            if (e.getLocalizedMessage().contains("not one of the values accepted for Enum class")) {
                return createResponse(ICVAnalysisException.BAD_REQUEST.with("非规定的枚举参数: " + e.getLocalizedMessage()));
            }
            return createResponse(ICVAnalysisException.BAD_REQUEST.with("JSON 格式错误: " + e.getLocalizedMessage()));
        }
        return createResponse(ICVAnalysisException.BAD_REQUEST.with("请求异常: " + e.getLocalizedMessage()));
    }

    /**
     * 请求方式错误
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<CommonResponse<Object>> requestMethodException(HttpRequestMethodNotSupportedException e) {
        return createResponse(ICVAnalysisException.BAD_REQUEST.with("请求方式错误: " + e.getLocalizedMessage()));
    }

    /**
     * 处理其他异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonResponse<Object>> globalException(Exception e) {
        e.printStackTrace();
        return createResponse(ICVAnalysisException.INTERNAL_SERVER_ERROR);
    }
}
