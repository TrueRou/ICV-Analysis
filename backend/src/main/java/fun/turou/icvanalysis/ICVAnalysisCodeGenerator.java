package fun.turou.icvanalysis;

import com.mybatisflex.codegen.Generator;
import com.mybatisflex.codegen.config.GlobalConfig;
import com.zaxxer.hikari.HikariDataSource;

public class ICVAnalysisCodeGenerator {
    public static void main(String[] args) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl("jdbc:mysql://43.139.192.17:3306/icvanalysis?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        dataSource.setUsername("readonly");
        dataSource.setPassword("g5gss7RNNw0wh1r5gZ5H");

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