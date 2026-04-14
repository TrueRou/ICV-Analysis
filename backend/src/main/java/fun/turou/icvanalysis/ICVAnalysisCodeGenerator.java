package fun.turou.icvanalysis;

import com.mybatisflex.codegen.Generator;
import com.mybatisflex.codegen.config.GlobalConfig;
import com.zaxxer.hikari.HikariDataSource;
import fun.turou.icvanalysis.internal.util.LocalEnvUtils;

public class ICVAnalysisCodeGenerator {
    public static void main(String[] args) {
        String jdbcUrl = args.length > 0 ? args[0]
                : LocalEnvUtils.get("DATABASE_URL",
                        "jdbc:mysql://localhost:3306/icvanalysis?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        String username = args.length > 1 ? args[1] : LocalEnvUtils.get("DATABASE_USERNAME", "root");
        String password = args.length > 2 ? args[2] : LocalEnvUtils.get("DATABASE_PASSWORD", "");

        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(jdbcUrl);
        dataSource.setUsername(username);
        dataSource.setPassword(password);

        GlobalConfig globalConfig = createGlobalConfigUseStyle1();
        Generator generator = new Generator(dataSource, globalConfig);
        generator.generate();
    }

    public static GlobalConfig createGlobalConfigUseStyle1() {
        GlobalConfig globalConfig = new GlobalConfig();

        globalConfig.setBasePackage("fun.turou.icvanalysis");
        // globalConfig.setEntityOverwriteEnable(true);

        globalConfig.setTablePrefix("tbl_");
        globalConfig.setEntityGenerateEnable(true);
        globalConfig.setEntityWithLombok(true);
        globalConfig.setWithActiveRecord(true);
        globalConfig.setEntityJdkVersion(21);

        globalConfig.setTableDefGenerateEnable(true);

        globalConfig.setMapperPackage("fun.turou.icvanalysis.mapper");
        globalConfig.setMapperGenerateEnable(true);

        return globalConfig;
    }
}