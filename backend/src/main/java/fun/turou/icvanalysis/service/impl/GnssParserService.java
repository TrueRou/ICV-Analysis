package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.payload.GnssParseResult;
import fun.turou.icvanalysis.service.IGnssParserService;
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
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GNSS文件解析服务实现
 * 负责解析$GPCHC协议格式的GNSS数据文件
 *
 * @author hby
 * @since 2026-04-14
 */
@Slf4j
@Service
public class GnssParserService implements IGnssParserService {

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS");

    private static final DateTimeFormatter PAREN_TIMESTAMP_FORMATTER =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS");

    /**
     * 匹配 (timestamp) $GPCHC,... 格式
     * 例如: (2026-01-12 16:28:34.236866) $GPCHC,2401,...
     */
    private static final Pattern PAREN_TIMESTAMP_PATTERN =
        Pattern.compile("^\\(([^)]+)\\)\\s+(.+)$");

    @Override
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

    @Override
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

    @Override
    public List<GnssData> parseFile(MultipartFile file) throws IOException {
        return parseFileWithStatistics(file).getDataList();
    }

    @Override
    public List<GnssData> parseFile(Path filePath) throws IOException {
        return parseFileWithStatistics(filePath).getDataList();
    }

    @Override
    public GnssData parseLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }

        // 检测是否为 (timestamp) $GPCHC,... 格式（MQTT demo 格式）
        String timestampStr = null;
        String csvPart;
        Matcher matcher = PAREN_TIMESTAMP_PATTERN.matcher(line.trim());
        if (matcher.matches()) {
            timestampStr = matcher.group(1).trim();
            csvPart = matcher.group(2).trim();
        } else {
            // 原有格式: timestamp,$GPCHC,...
            csvPart = line;
        }

        // 移除中文字段说明文本（全角括号内的内容）
        String cleanedLine = csvPart.replaceAll("（[^）]*）", "");

        // 按逗号分割
        String[] parts = cleanedLine.split(",");

        // 判断起始字段：如果 parts[0] 是 $GPCHC 开头，说明时间戳已从括号中提取
        int offset;
        if (parts.length > 0 && parts[0].trim().startsWith("$GPCHC")) {
            offset = 0; // 括号格式，$GPCHC 是第一个字段
        } else {
            offset = 1; // 原有格式，parts[0] 是时间戳，parts[1] 是 $GPCHC
            timestampStr = parts[0].trim();
        }

        // 检查是否为有效的GPCHC数据
        if (parts.length < (23 + offset)) {
            log.warn("数据字段不足，期望至少{}个字段，实际{}个", 23 + offset, parts.length);
            return null;
        }

        try {
            GnssData data = GnssData.create();

            // 保存原始数据
            data.setRawData(line);

            // 1. 时间戳
            data.setTimestamp(parseTimestamp(timestampStr));

            // 2. 报文头 - $GPCHC
            data.setHeader(parts[offset].trim());

            // 3. GPS周
            data.setGpsWeek(parseInt(parts[offset + 1]));

            // 4. GPS时间
            data.setGpsTime(parseDouble(parts[offset + 2]));

            // 5. 航向角
            data.setHeading(parseDouble(parts[offset + 3]));

            // 6. 俯仰角
            data.setPitch(parseDouble(parts[offset + 4]));

            // 7. 横滚角
            data.setRoll(parseDouble(parts[offset + 5]));

            // 8. 陀螺X轴
            data.setGyroX(parseDouble(parts[offset + 6]));

            // 9. 陀螺Y轴
            data.setGyroY(parseDouble(parts[offset + 7]));

            // 10. 陀螺Z轴
            data.setGyroZ(parseDouble(parts[offset + 8]));

            // 11. 加速度X轴
            data.setAccX(parseDouble(parts[offset + 9]));

            // 12. 加速度Y轴
            data.setAccY(parseDouble(parts[offset + 10]));

            // 13. 加速度Z轴
            data.setAccZ(parseDouble(parts[offset + 11]));

            // 14. 纬度
            data.setLatitude(parseDouble(parts[offset + 12]));

            // 15. 经度
            data.setLongitude(parseDouble(parts[offset + 13]));

            // 16. 高度
            data.setAltitude(parseDouble(parts[offset + 14]));

            // 17. 东向速度
            data.setVe(parseDouble(parts[offset + 15]));

            // 18. 北向速度
            data.setVn(parseDouble(parts[offset + 16]));

            // 19. 天向速度
            data.setVu(parseDouble(parts[offset + 17]));

            // 20. 车辆速度
            data.setV(parseDouble(parts[offset + 18]));

            // 21. 主天线卫星数
            data.setNsv1(parseInt(parts[offset + 19]));

            // 22. 副天线卫星数
            data.setNsv2(parseInt(parts[offset + 20]));

            // 23. 系统/卫星状态
            data.setStatus(parseInt(parts[offset + 21]));

            // 24. 差分延时
            data.setAge(parseInt(parts[offset + 22]));

            // 25-26. 预留字段、校验、固定包尾（如果有的话）
            // demo 格式: ...,age,cs（cs 含 * 号，如 00a2*0A）
            // 原有格式: ...,age,warning,cs,crlf
            if (parts.length > offset + 23) {
                String field = parts[offset + 23].trim();
                if (field.contains("*")) {
                    // 含 * 号，是校验码，无 warning 字段
                    data.setCs(field);
                } else {
                    data.setWarning(parseInt(field));
                    if (parts.length > offset + 24) {
                        data.setCs(parts[offset + 24]);
                    }
                    if (parts.length > offset + 25) {
                        data.setCrlf(parts[offset + 25]);
                    }
                }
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
        if (timestampStr == null || timestampStr.trim().isEmpty()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(timestampStr, TIMESTAMP_FORMATTER);
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(timestampStr, PAREN_TIMESTAMP_FORMATTER);
            } catch (Exception e2) {
                try {
                    return LocalDateTime.parse(timestampStr);
                } catch (Exception ex) {
                    log.warn("无法解析时间戳: {}", timestampStr);
                    return LocalDateTime.now();
                }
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
