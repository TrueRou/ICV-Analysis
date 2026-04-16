package fun.turou.icvanalysis.config;

import cn.dev33.satoken.jwt.StpLogicJwtForSimple;
import cn.dev33.satoken.stp.StpLogic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Sa-Token JWT Simple 模式配置
 * <p>将 Token 格式从 UUID 替换为 JWT</p>
 */
@Configuration
public class SaTokenJwtConfig {

    /**
     * Sa-Token 整合 JWT（Simple 简单模式）
     * <p>注入 StpLogicJwtForSimple 替换默认的 StpLogic，使生成的 Token 使用 JWT 格式</p>
     *
     * @return StpLogicJwtForSimple 实例
     */
    @Bean
    public StpLogic getStpLogicJwt() {
        return new StpLogicJwtForSimple();
    }
}
