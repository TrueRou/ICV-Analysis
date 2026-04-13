package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 用户响应
 */
@Data
public class UserResponse {
    /**
     * 用户 ID
     */
    private Integer id;
    /**
     * 用户名
     */
    private String username;
    /**
     * 邮箱
     */
    private String email;
}
