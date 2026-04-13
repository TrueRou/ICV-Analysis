package fun.turou.icvanalysis;

import com.mybatisflex.codegen.Generator;
import com.mybatisflex.codegen.config.GlobalConfig;
import com.zaxxer.hikari.HikariDataSource;

public class ICVAnalysisCodeGenerator {
    public static void main(String[] args) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl("jdbc:mysql://localhost:3306/icvanalysis?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        dataSource.setUsername("root");
        dataSource.setPassword("nekomeow");

        GlobalConfig globalConfig = createGlobalConfigUseStyle1();
        Generator generator = new Generator(dataSource, globalConfig);
        generator.generate();
    }

    public static GlobalConfig createGlobalConfigUseStyle1() {
        GlobalConfig globalConfig = new GlobalConfig();

        globalConfig.setBasePackage("fun.turou.icvanalysis");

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