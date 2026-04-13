package fun.turou.icvanalysis.payload;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 用户令牌创建响应
 */
@Data
public class UserAuthResponse {
    /**
     * 访问令牌
     */
    @JsonProperty("access_token")
    private String accessToken;

    /**
     * 刷新令牌
     */
    @JsonProperty("refresh_token")
    private String refreshToken;

    /**
     * 令牌类型
     */
    @JsonProperty("token_type")
    private String tokenType;

    /**
     * 令牌过期时间（秒）
     */
    @JsonProperty("expires_in")
    private Long expiresIn;
}
