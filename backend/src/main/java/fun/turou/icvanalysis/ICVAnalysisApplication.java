package fun.turou.icvanalysis;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("fun.turou.icvanalysis.mapper")
@EnableAsync
@EnableScheduling
public class ICVAnalysisApplication {

    public static void main(String[] args) {
        SpringApplication.run(ICVAnalysisApplication.class, args);
    }
}