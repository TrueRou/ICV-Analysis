package fun.turou.icvanalysis;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("fun.turou.icvanalysis.mapper")
public class ICVAnalysisApplication {

    public static void main(String[] args) {
        SpringApplication.run(ICVAnalysisApplication.class, args);
    }
}