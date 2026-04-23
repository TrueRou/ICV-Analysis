package fun.turou.icvanalysis.service.impl;

import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.GnssDataMapper;
import fun.turou.icvanalysis.payload.GnssParseResult;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.IGnssParserService;
import fun.turou.icvanalysis.service.IGnssDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static fun.turou.icvanalysis.entity.table.GnssDataTableDef.GNSS_DATA;

/**
 * GNSS数据服务实现
 *
 * @author hby
 * @since 2026-04-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GnssDataService implements IGnssDataService {

    private final GnssDataMapper gnssDataMapper;
    private final IGnssParserService gnssParserService;

    /**
     * 支持的文件扩展名
     */
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("txt", "nmea", "gpchc", "csv");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GnssParseResult parseAndSave(MultipartFile file) throws IOException {
        // 验证文件类型
        validateFileType(file.getOriginalFilename());

        log.info("开始解析GNSS文件: {}", file.getOriginalFilename());

        // 解析文件并获取统计信息
        IGnssParserService.ParseStatistics statistics = gnssParserService.parseFileWithStatistics(file);

        if (statistics.getDataList().isEmpty()) {
            log.warn("文件中没有解析到有效的GNSS数据");
            return GnssParseResult.builder()
                    .filename(file.getOriginalFilename())
                    .totalLines(statistics.getTotalLines())
                    .successCount(0)
                    .failedCount(statistics.getFailedCount())
                    .duplicateCount(0)
                    .savedCount(0)
                    .errors(statistics.getErrors())
                    .build();
        }

        // 过滤重复数据
        List<GnssData> uniqueDataList = filterDuplicates(statistics.getDataList());
        int duplicateCount = statistics.getDataList().size() - uniqueDataList.size();

        // 保存数据
        int savedCount = batchSave(uniqueDataList);

        return GnssParseResult.builder()
                .filename(file.getOriginalFilename())
                .totalLines(statistics.getTotalLines())
                .successCount(statistics.getSuccessCount())
                .failedCount(statistics.getFailedCount())
                .duplicateCount(duplicateCount)
                .savedCount(savedCount)
                .errors(statistics.getErrors())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GnssParseResult parseAndSave(Path filePath) throws IOException {
        String filename = filePath.getFileName().toString();

        // 验证文件类型
        validateFileType(filename);

        log.info("开始解析GNSS文件: {}", filePath);

        // 解析文件并获取统计信息
        IGnssParserService.ParseStatistics statistics = gnssParserService.parseFileWithStatistics(filePath);

        if (statistics.getDataList().isEmpty()) {
            log.warn("文件中没有解析到有效的GNSS数据");
            return GnssParseResult.builder()
                    .filename(filename)
                    .totalLines(statistics.getTotalLines())
                    .successCount(0)
                    .failedCount(statistics.getFailedCount())
                    .duplicateCount(0)
                    .savedCount(0)
                    .errors(statistics.getErrors())
                    .build();
        }

        // 过滤重复数据
        List<GnssData> uniqueDataList = filterDuplicates(statistics.getDataList());
        int duplicateCount = statistics.getDataList().size() - uniqueDataList.size();

        // 保存数据
        int savedCount = batchSave(uniqueDataList);

        return GnssParseResult.builder()
                .filename(filename)
                .totalLines(statistics.getTotalLines())
                .successCount(statistics.getSuccessCount())
                .failedCount(statistics.getFailedCount())
                .duplicateCount(duplicateCount)
                .savedCount(savedCount)
                .errors(statistics.getErrors())
                .build();
    }

    /**
     * 验证文件类型
     *
     * @param filename 文件名
     */
    private void validateFileType(String filename) {
        if (filename == null || filename.isEmpty()) {
            throw ICVAnalysisException.BAD_REQUEST.with("文件名不能为空");
        }

        String extension = getFileExtension(filename).toLowerCase();
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw ICVAnalysisException.BAD_REQUEST.with(
                "不支持的文件类型: " + extension + "，仅支持: " + String.join(", ", SUPPORTED_EXTENSIONS)
            );
        }
    }

    /**
     * 获取文件扩展名
     *
     * @param filename 文件名
     * @return 扩展名
     */
    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        return lastDotIndex == -1 ? "" : filename.substring(lastDotIndex + 1);
    }

    /**
     * 过滤重复数据（基于时间戳和GPS时间）
     *
     * @param dataList 原始数据列表
     * @return 去重后的数据列表
     */
    private List<GnssData> filterDuplicates(List<GnssData> dataList) {
        // 使用 Set 记录已存在的数据标识（timestamp + gpsWeek + gpsTime）
        Set<String> existingKeys = new HashSet<>();
        List<GnssData> uniqueList = new ArrayList<>();

        // 查询数据库中已存在的数据标识
        List<GnssData> allExistingData = gnssDataMapper.selectAll();
        for (GnssData data : allExistingData) {
            String key = generateDuplicateKey(data);
            existingKeys.add(key);
        }

        // 过滤重复数据
        for (GnssData data : dataList) {
            String key = generateDuplicateKey(data);
            if (!existingKeys.contains(key)) {
                existingKeys.add(key);
                uniqueList.add(data);
            } else {
                log.debug("跳过重复数据: timestamp={}, gpsWeek={}, gpsTime={}",
                    data.getTimestamp(), data.getGpsWeek(), data.getGpsTime());
            }
        }

        int duplicateCount = dataList.size() - uniqueList.size();
        if (duplicateCount > 0) {
            log.info("过滤了 {} 条重复数据", duplicateCount);
        }

        return uniqueList;
    }

    /**
     * 生成重复检测的Key
     *
     * @param data GNSS数据
     * @return 唯一标识
     */
    private String generateDuplicateKey(GnssData data) {
        return String.format("%s_%d_%.3f",
            data.getTimestamp(),
            data.getGpsWeek() != null ? data.getGpsWeek() : 0,
            data.getGpsTime() != null ? data.getGpsTime() : 0.0
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchSave(List<GnssData> dataList) {
        if (dataList == null || dataList.isEmpty()) {
            return 0;
        }

        log.info("批量保存 {} 条GNSS数据", dataList.size());

        // 分批插入，每批100条，避免MySQL数据包大小限制
        int batchSize = 100;
        int totalCount = 0;

        for (int i = 0; i < dataList.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, dataList.size());
            List<GnssData> batch = dataList.subList(i, endIndex);

            gnssDataMapper.insertBatch(batch);
            totalCount += batch.size();

            log.debug("已保存 {}/{} 条数据", totalCount, dataList.size());
        }

        log.info("成功保存 {} 条GNSS数据", totalCount);
        return totalCount;
    }

    @Override
    public List<GnssData> listAll() {
        return gnssDataMapper.selectAll();
    }

    @Override
    public PageResponse<GnssData> listPaged(String startTime, String endTime, int page, int size) {
        QueryCondition condition = null;
        if (startTime != null && !startTime.isBlank()) {
            condition = GNSS_DATA.TIMESTAMP.ge(parseDateTime(startTime));
        }
        if (endTime != null && !endTime.isBlank()) {
            QueryCondition endCond = GNSS_DATA.TIMESTAMP.le(parseDateTime(endTime));
            condition = condition == null ? endCond : condition.and(endCond);
        }

        int safePage = Math.max(page, 1);
        int safeSize = Math.max(size, 1);
        int offset = (safePage - 1) * safeSize;

        QueryWrapper query = QueryWrapper.create()
                .orderBy(GNSS_DATA.TIMESTAMP, false)
                .limit(offset, safeSize);

        if (condition != null) {
            query.where(condition);
        }

        List<GnssData> items = gnssDataMapper.selectListByQuery(query);

        long total = condition == null
                ? gnssDataMapper.selectCountByCondition(GNSS_DATA.ID.ge(0))
                : gnssDataMapper.selectCountByCondition(condition);

        PageResponse<GnssData> response = new PageResponse<>();
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setTotal(total);
        response.setItems(items);
        return response;
    }

    @Override
    public long count() {
        return gnssDataMapper.selectCountByCondition(GNSS_DATA.ID.ge(0));
    }

    @Override
    public GnssData getById(Integer id) {
        return gnssDataMapper.selectOneById(id);
    }

    @Override
    public List<GnssData> listByTimeRange(String startTime, String endTime) {
        LocalDateTime start = parseDateTime(startTime);
        LocalDateTime end = parseDateTime(endTime);

        return gnssDataMapper.selectListByCondition(
            GNSS_DATA.TIMESTAMP.between(start, end)
        );
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            throw ICVAnalysisException.BAD_REQUEST.with("时间参数不能为空");
        }

        try {
            return LocalDateTime.parse(value, DateTimeFormatter.ISO_DATE_TIME);
        } catch (DateTimeParseException exception) {
            throw ICVAnalysisException.BAD_REQUEST.with("时间格式错误，请使用 ISO 8601（如 2026-04-15T10:30:00）");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAll() {
        log.info("删除所有GNSS数据");
        return gnssDataMapper.deleteByCondition(GNSS_DATA.ID.ge(0));
    }

    @Override
    public List<LocalDateTime> listDistinctTimestampsByMinute() {
        List<GnssData> all = gnssDataMapper.selectListByQuery(
                QueryWrapper.create()
                        .select(GNSS_DATA.TIMESTAMP)
                        .orderBy(GNSS_DATA.TIMESTAMP, true)
        );

        List<LocalDateTime> result = new ArrayList<>();
        LocalDateTime lastMinute = null;
        for (GnssData d : all) {
            LocalDateTime truncated = d.getTimestamp().truncatedTo(ChronoUnit.MINUTES);
            if (!truncated.equals(lastMinute)) {
                result.add(d.getTimestamp());
                lastMinute = truncated;
            }
        }
        return result;
    }

}
