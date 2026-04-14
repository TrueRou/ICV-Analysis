package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.mapper.GnssDataMapper;
import fun.turou.icvanalysis.service.GnssParserService;
import fun.turou.icvanalysis.service.IGnssDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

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
    private final GnssParserService gnssParserService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int parseAndSave(MultipartFile file) throws IOException {
        log.info("开始解析GNSS文件: {}", file.getOriginalFilename());
        
        List<GnssData> dataList = gnssParserService.parseFile(file);
        
        if (dataList.isEmpty()) {
            log.warn("文件中没有解析到有效的GNSS数据");
            return 0;
        }
        
        return batchSave(dataList);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int parseAndSave(Path filePath) throws IOException {
        log.info("开始解析GNSS文件: {}", filePath);
        
        List<GnssData> dataList = gnssParserService.parseFile(filePath);
        
        if (dataList.isEmpty()) {
            log.warn("文件中没有解析到有效的GNSS数据");
            return 0;
        }
        
        return batchSave(dataList);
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
    public GnssData getById(Integer id) {
        return gnssDataMapper.selectOneById(id);
    }

    @Override
    public List<GnssData> listByTimeRange(String startTime, String endTime) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime start = LocalDateTime.parse(startTime, formatter);
        LocalDateTime end = LocalDateTime.parse(endTime, formatter);
        
        return gnssDataMapper.selectListByCondition(
            GNSS_DATA.TIMESTAMP.between(start, end)
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAll() {
        log.info("删除所有GNSS数据");
        return gnssDataMapper.deleteByCondition(GNSS_DATA.ID.ge(0));
    }

}
