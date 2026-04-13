package fun.turou.icvanalysis;

import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.keygen.KeyGeneratorFactory;
import fun.turou.icvanalysis.internal.strategy.UUIDKeyGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("fun.turou.icvanalysis.mapper")
public class ICVAnalysisApplication {

    public static void main(String[] args) {
        handleMybatisFlexPk();
        SpringApplication.run(ICVAnalysisApplication.class, args);
    }

    private static void handleMybatisFlexPk() {
        FlexGlobalConfig.KeyConfig keyConfig = new FlexGlobalConfig.KeyConfig();

        keyConfig.setKeyType(KeyType.Generator);
        keyConfig.setValue("pkUuid");
        keyConfig.setBefore(true);

        FlexGlobalConfig.getDefaultConfig().setKeyConfig(keyConfig);
    }

    static {
        KeyGeneratorFactory.register("pkUuid", new UUIDKeyGenerator());
    }
}