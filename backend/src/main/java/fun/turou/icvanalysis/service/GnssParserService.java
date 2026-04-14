package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.payload.GnssParseResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * GNSS文件解析服务
 * 负责解析$GPCHC协议格式的GNSS数据文件
 *
 * @author hby
 * @since 2026-04-14
 */
@Slf4j
@Service
public class GnssParserService {

    private static final DateTimeFormatter TIMESTAMP_FORMATTER = 
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS");

    /**
     * 解析统计信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParseStatistics {
        private List<GnssData> dataList = new ArrayList<>();
        private int totalLines = 0;
        private int successCount = 0;
        private int failedCount = 0;
        private List<GnssParseResult.ParseError> errors = new ArrayList<>();
    }

    /**
     * 解析GNSS数据文件（带统计信息）
     *
     * @param file 上传的文件
     * @return 解析统计信息
     */
    public ParseStatistics parseFileWithStatistics(MultipartFile file) throws IOException {
        ParseStatistics statistics = new ParseStatistics();
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream()))) {
            String line;
            int lineNumber = 0;
            
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                statistics.setTotalLines(lineNumber);
                
                try {
                    GnssData data = parseLine(line);
                    if (data != null) {
                        statistics.getDataList().add(data);
                        statistics.setSuccessCount(statistics.getSuccessCount() + 1);
                    } else {
                        statistics.setFailedCount(statistics.getFailedCount() + 1);
                        statistics.getErrors().add(new GnssParseResult.ParseError(
                            lineNumber, line, "数据格式无效或为空行"
                        ));
                    }
                } catch (Exception e) {
                    statistics.setFailedCount(statistics.getFailedCount() + 1);
                    statistics.getErrors().add(new GnssParseResult.ParseError(
                        lineNumber, line, e.getMessage()
                    ));
                    log.warn("解析第{}行数据失败: {}", lineNumber, e.getMessage());
                }
            }
        }
        
        log.info("文件解析完成: 总行数={}, 成功={}, 失败={}", 
            statistics.getTotalLines(), 
            statistics.getSuccessCount(), 
            statistics.getFailedCount());
        return statistics;
    }

    /**
     * 解析GNSS数据文件（从文件路径，带统计信息）
     *
     * @param filePath 文件路径
     * @return 解析统计信息
     */
    public ParseStatistics parseFileWithStatistics(Path filePath) throws IOException {
        ParseStatistics statistics = new ParseStatistics();
        
        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;
            int lineNumber = 0;
            
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                statistics.setTotalLines(lineNumber);
                
                try {
                    GnssData data = parseLine(line);
                    if (data != null) {
                        statistics.getDataList().add(data);
                        statistics.setSuccessCount(statistics.getSuccessCount() + 1);
                    } else {
                        statistics.setFailedCount(statistics.getFailedCount() + 1);
                        statistics.getErrors().add(new GnssParseResult.ParseError(
                            lineNumber, line, "数据格式无效或为空行"
                        ));
                    }
                } catch (Exception e) {
                    statistics.setFailedCount(statistics.getFailedCount() + 1);
                    statistics.getErrors().add(new GnssParseResult.ParseError(
                        lineNumber, line, e.getMessage()
                    ));
                    log.warn("解析第{}行数据失败: {}", lineNumber, e.getMessage());
                }
            }
        }
        
        log.info("文件解析完成: 总行数={}, 成功={}, 失败={}", 
            statistics.getTotalLines(), 
            statistics.getSuccessCount(), 
            statistics.getFailedCount());
        return statistics;
    }

    /**
     * 解析GNSS数据文件（兼容旧版本）
     *
     * @param file 上传的文件
     * @return 解析后的GNSS数据列表
     */
    public List<GnssData> parseFile(MultipartFile file) throws IOException {
        return parseFileWithStatistics(file).getDataList();
    }

    /**
     * 解析GNSS数据文件（从文件路径，兼容旧版本）
     *
     * @param filePath 文件路径
     * @return 解析后的GNSS数据列表
     */
    public List<GnssData> parseFile(Path filePath) throws IOException {
        return parseFileWithStatistics(filePath).getDataList();
    }

    /**
     * 解析单行GNSS数据
     *
     * 数据格式示例：
     * 2025-09-12T16:56:46.400000（时间戳）,$GPCHC（报文头）,2383（GPS周）,464224.400（GPS时间）,13.38（航向角）,-0.05（俯仰角）,1.33（横滚角）,0.050（陀螺X轴）,-0.030（陀螺Y轴）,0.000（陀螺Z轴）,-0.022800（加速度X轴）,0.016400（加速度Y轴）,0.995900（加速度Z轴）,29.549742（纬度）,106.354816（经度）,310.67（高度）,-0.005（东向速度）,-0.007（北向速度）,0.005（天向速度）,0.008（车辆速度）,28（主天线卫星数）,37（副天线卫星数）,61（系统/卫星状态）,0（差分延时）
     *
     * @param line 原始数据行
     * @return 解析后的GnssData对象
     */
    public GnssData parseLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }

        // 移除字段说明文本（括号内的内容）
        String cleanedLine = line.replaceAll("（[^）]*）", "");
        
        // 按逗号分割
        String[] parts = cleanedLine.split(",");
        
        // 检查是否为有效的GPCHC数据
        if (parts.length < 24) {
            log.warn("数据字段不足，期望至少24个字段，实际{}个", parts.length);
            return null;
        }

        try {
            GnssData data = GnssData.create();
            
            // 保存原始数据
            data.setRawData(line);
            
            // 1. 时间戳 (格式: 2025-09-12T16:56:46.400000)
            String timestampStr = parts[0].trim();
            data.setTimestamp(parseTimestamp(timestampStr));
            
            // 2. 报文头 - $GPCHC
            data.setHeader(parts[1].trim());
            
            // 3. GPS周
            data.setGpsWeek(parseInt(parts[2]));
            
            // 4. GPS时间
            data.setGpsTime(parseDouble(parts[3]));
            
            // 5. 航向角
            data.setHeading(parseDouble(parts[4]));
            
            // 6. 俯仰角
            data.setPitch(parseDouble(parts[5]));
            
            // 7. 横滚角
            data.setRoll(parseDouble(parts[6]));
            
            // 8. 陀螺X轴
            data.setGyroX(parseDouble(parts[7]));
            
            // 9. 陀螺Y轴
            data.setGyroY(parseDouble(parts[8]));
            
            // 10. 陀螺Z轴
            data.setGyroZ(parseDouble(parts[9]));
            
            // 11. 加速度X轴
            data.setAccX(parseDouble(parts[10]));
            
            // 12. 加速度Y轴
            data.setAccY(parseDouble(parts[11]));
            
            // 13. 加速度Z轴
            data.setAccZ(parseDouble(parts[12]));
            
            // 14. 纬度
            data.setLatitude(parseDouble(parts[13]));
            
            // 15. 经度
            data.setLongitude(parseDouble(parts[14]));
            
            // 16. 高度
            data.setAltitude(parseDouble(parts[15]));
            
            // 17. 东向速度
            data.setVe(parseDouble(parts[16]));
            
            // 18. 北向速度
            data.setVn(parseDouble(parts[17]));
            
            // 19. 天向速度
            data.setVu(parseDouble(parts[18]));
            
            // 20. 车辆速度
            data.setV(parseDouble(parts[19]));
            
            // 21. 主天线卫星数
            data.setNsv1(parseInt(parts[20]));
            
            // 22. 副天线卫星数
            data.setNsv2(parseInt(parts[21]));
            
            // 23. 系统/卫星状态
            data.setStatus(parseInt(parts[22]));
            
            // 24. 差分延时
            data.setAge(parseInt(parts[23]));
            
            // 25-26. 预留字段、校验、固定包尾（如果有的话）
            if (parts.length > 24) {
                data.setWarning(parseInt(parts[24]));
            }
            if (parts.length > 25) {
                data.setCs(parts[25]);
            }
            if (parts.length > 26) {
                data.setCrlf(parts[26]);
            }
            
            // 设置创建时间
            data.setCreatedAt(LocalDateTime.now());
            
            return data;
        } catch (Exception e) {
            log.error("解析数据行失败: {}", line, e);
            return null;
        }
    }

    /**
     * 解析时间戳字符串
     *
     * @param timestampStr 时间戳字符串
     * @return LocalDateTime对象
     */
    private LocalDateTime parseTimestamp(String timestampStr) {
        try {
            // 处理格式: 2025-09-12T16:56:46.400000
            return LocalDateTime.parse(timestampStr, TIMESTAMP_FORMATTER);
        } catch (Exception e) {
            // 尝试其他格式
            try {
                return LocalDateTime.parse(timestampStr);
            } catch (Exception ex) {
                log.warn("无法解析时间戳: {}", timestampStr);
                return LocalDateTime.now();
            }
        }
    }

    /**
     * 安全解析整数
     *
     * @param value 字符串值
     * @return 整数值，解析失败返回null
     */
    private Integer parseInt(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            log.warn("无法解析整数: {}", value);
            return null;
        }
    }

    /**
     * 安全解析双精度浮点数
     *
     * @param value 字符串值
     * @return 双精度浮点数值，解析失败返回null
     */
    private Double parseDouble(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            log.warn("无法解析浮点数: {}", value);
            return null;
        }
    }
}
