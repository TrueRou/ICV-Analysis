package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * 用户响应
 */
@Data
public class UserResponse {
    /**
     * 用户 UUID
     */
    private UUID id;
    /**
     * 用户名
     */
    private String username;
    /**
     * 邮箱
     */
    private String email;
    /**
     * 用户权限
     */
    private List<String> permissions;
}
