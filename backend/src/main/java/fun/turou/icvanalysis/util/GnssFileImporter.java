package fun.turou.icvanalysis.util;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.payload.GnssParseResult;
import fun.turou.icvanalysis.service.IGnssParserService;
import fun.turou.icvanalysis.service.IGnssDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * GNSS文件导入工具
 * 用于命令行直接导入GNSS数据文件并保存到数据库
 *
 * 使用方法:
 * java -jar app.jar --import-gnss-file=/path/to/parsed_gnss_data.txt
 *
 * @author hby
 * @since 2026-04-14
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GnssFileImporter implements CommandLineRunner {

    private final IGnssParserService gnssParserService;
    private final IGnssDataService gnssDataService;

    @Override
    public void run(String... args) throws Exception {
        // 检查是否有导入文件的参数
        String filePath = null;
        for (String arg : args) {
            if (arg.startsWith("--import-gnss-file=")) {
                filePath = arg.substring("--import-gnss-file=".length());
                break;
            }
        }

        if (filePath != null) {
            importGnssFile(filePath);
        }
    }

    /**
     * 导入GNSS文件并保存到数据库
     *
     * @param filePath 文件路径
     */
    public void importGnssFile(String filePath) {
        log.info("开始导入GNSS文件: {}", filePath);

        try {
            Path path = Paths.get(filePath);

            // 解析并保存到数据库
            GnssParseResult result = gnssDataService.parseAndSave(path);

            // 输出解析统计信息
            log.info("========================================");
            log.info("文件导入完成: {}", result.getFilename());
            log.info("总行数: {}", result.getTotalLines());
            log.info("成功解析: {} ({}%)", result.getSuccessCount(), String.format("%.2f", result.getSuccessRate()));
            log.info("解析失败: {}", result.getFailedCount());
            log.info("重复数据: {} (已跳过)", result.getDuplicateCount());
            log.info("成功保存: {}", result.getSavedCount());
            log.info("========================================");

            // 如果有错误，输出前5个错误
            if (!result.getErrors().isEmpty()) {
                log.warn("解析错误详情 (前5条):");
                result.getErrors().stream().limit(5).forEach(error -> {
                    log.warn("  第{}行: {}", error.getLineNumber(), error.getErrorMessage());
                });
            }

            // 打印前5条数据作为示例
            List<GnssData> dataList = gnssParserService.parseFile(path);
            int previewCount = Math.min(5, dataList.size());
            log.info("前{}条数据预览:", previewCount);
            for (int i = 0; i < previewCount; i++) {
                GnssData data = dataList.get(i);
                log.info("[{}] 时间: {}, 经度: {}, 纬度: {}, 高度: {}",
                    i + 1,
                    data.getTimestamp(),
                    data.getLongitude(),
                    data.getLatitude(),
                    data.getAltitude()
                );
            }

        } catch (IOException e) {
            log.error("导入GNSS文件失败: {}", filePath, e);
        }
    }

}
