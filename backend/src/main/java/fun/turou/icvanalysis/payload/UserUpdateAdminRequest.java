package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 管理员更新用户信息请求。
 */
@Data
public class UserUpdateAdminRequest {
    /**
     * 用户邮箱。
     */
    @Email(message = "邮箱格式不正确")
    private String email;

    /**
     * 新密码（至少 8 位，且包含字母与数字）。
     */
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d]{8,}$", message = "密码必须至少包含8个字符，且包含字母和数字")
    private String password;
}
