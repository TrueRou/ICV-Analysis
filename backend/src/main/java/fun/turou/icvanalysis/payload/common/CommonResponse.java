package fun.turou.icvanalysis.payload.common;

import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CommonResponse<T> {
    private int code;
    private String message;
    private T data;

    public static <T> CommonResponse<T> success(T data) {
        return new CommonResponse<>(200, "请求成功", data);
    }

    public static <T> CommonResponse<T> error(ICVAnalysisException ex) {
        return new CommonResponse<>(ex.getHttpStatus().value(), ex.getMessage(), null);
    }
}
