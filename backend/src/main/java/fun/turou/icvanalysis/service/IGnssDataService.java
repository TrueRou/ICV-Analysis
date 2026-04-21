package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.payload.GnssParseResult;
import fun.turou.icvanalysis.payload.common.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

/**
 * GNSS数据服务接口
 *
 * @author hby
 * @since 2026-04-14
 */
public interface IGnssDataService {

    /**
     * 解析并保存GNSS数据文件
     *
     * @param file 上传的文件
     * @return 解析结果详情
     */
    GnssParseResult parseAndSave(MultipartFile file) throws IOException;

    /**
     * 解析并保存GNSS数据文件（从文件路径）
     *
     * @param filePath 文件路径
     * @return 解析结果详情
     */
    GnssParseResult parseAndSave(Path filePath) throws IOException;

    /**
     * 批量保存GNSS数据
     *
     * @param dataList GNSS数据列表
     * @return 保存的数据条数
     */
    int batchSave(List<GnssData> dataList);

    /**
     * 查询所有GNSS数据
     *
     * @return GNSS数据列表
     */
    List<GnssData> listAll();

    /**
     * 分页查询GNSS数据
     */
    PageResponse<GnssData> listPaged(String startTime, String endTime, int page, int size);

    /**
     * 获取GNSS数据总数
     */
    long count();

    /**
     * 根据ID查询GNSS数据
     *
     * @param id 数据ID
     * @return GNSS数据对象
     */
    GnssData getById(Integer id);

    /**
     * 根据时间范围查询GNSS数据
     *
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return GNSS数据列表
     */
    List<GnssData> listByTimeRange(String startTime, String endTime);

    /**
     * 删除所有GNSS数据
     *
     * @return 删除的数据条数
     */
    int deleteAll();

    /**
     * 获取按分钟降采样的GNSS时间戳列表
     *
     * @return 每分钟取第一个时间戳
     */
    List<LocalDateTime> listDistinctTimestampsByMinute();

}
