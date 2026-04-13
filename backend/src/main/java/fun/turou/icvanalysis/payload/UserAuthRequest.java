package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户令牌创建请求
 */
@Data
public class UserAuthRequest {
    /**
     * 用户名
     */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /**
     * 密码
     */
    @NotBlank(message = "密码不能为空")
    private String password;
}
