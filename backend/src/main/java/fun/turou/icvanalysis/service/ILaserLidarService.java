package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.LaserLidarImportResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarPointResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 机械激光雷达业务服务接口。
 *
 * <p>定义激光雷达数据导入与分页查询能力，包括扫描、帧与点级别数据。</p>
 */
public interface ILaserLidarService {

    /**
     * 从 PCAP 文件导入激光雷达数据。
     *
     * @param pcapFile PCAP 文件
     * @param downsampleRatio 下采样比例（>= 1）
     * @return 导入结果
     */
    LaserLidarImportResponse importFromPcap(MultipartFile pcapFile, Integer downsampleRatio);

    /**
     * 分页查询扫描数据。
     *
     * @param captureFile 抓包文件名（可选）
     * @param startTime 开始时间（可选）
     * @param endTime 结束时间（可选）
     * @param page 页码
     * @param size 每页条数
     * @return 扫描分页结果
     */
    PageResponse<LaserLidarScanResponse> listScans(String captureFile, Double startTime, Double endTime,
        Integer page, Integer size);

    /**
     * 按扫描 ID 获取扫描详情。
     *
     * @param scanId 扫描 ID
     * @return 扫描详情
     */
    LaserLidarScanResponse getScan(Integer scanId);

    /**
     * 分页查询帧数据。
     *
     * @param scanId 扫描 ID
     * @param frameIndexStart 起始帧序号（可选）
     * @param frameIndexEnd 结束帧序号（可选）
     * @param page 页码
     * @param size 每页条数
     * @return 帧分页结果
     */
    PageResponse<LaserLidarFrameResponse> listFrames(Integer scanId, Integer frameIndexStart, Integer frameIndexEnd,
        Integer page, Integer size);

    /**
     * 分页查询点数据。
     *
     * @param scanId 扫描 ID（可选）
     * @param frameId 帧 ID（可选）
     * @param startTime 开始时间（可选）
     * @param endTime 结束时间（可选）
     * @param page 页码
     * @param size 每页条数
     * @return 点数据分页结果
     */
    PageResponse<LaserLidarPointResponse> listPoints(Integer scanId, Integer frameId,
        Double startTime, Double endTime, Integer page, Integer size);
}
