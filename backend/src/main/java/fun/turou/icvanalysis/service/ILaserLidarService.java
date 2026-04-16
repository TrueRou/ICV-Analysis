package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.LaserLidarImportResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarPointResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

/**
 * 激光雷达数据服务接口
 * <p>
 * 提供激光雷达（LiDAR）PCAP数据文件的导入解析，以及扫描记录、帧、点云数据的分页查询能力。
 *
 * @author turou
 * @since 2026-04-14
 */
public interface ILaserLidarService {

    /**
     * 导入PCAP文件并解析激光雷达数据
     * <p>
     * 解析PCAP文件中的MSOP（主数据）和DIFOP（设备信息）数据包，
     * 提取点云数据后按扫描→帧→点三级结构持久化到数据库。
     *
     * @param pcapFile      上传的PCAP抓包文件
     * @param maxPackets    最大解析数据包数量限制，为{@code null}时解析全部数据包
     * @param samplingRatio 采样比，如10表示每10个点保留1个，为{@code null}时不采样
     * @return 导入结果摘要，包含扫描ID、导入的数据包/帧/点数量及设备参数
     */
    LaserLidarImportResponse importFromPcap(MultipartFile pcapFile, Integer maxPackets, Integer samplingRatio);

    /**
     * 分页查询扫描记录列表
     *
     * @param captureFile 抓包文件名过滤条件，为{@code null}时不过滤
     * @param startTime   扫描开始时间下限，为{@code null}时不限制
     * @param endTime     扫描开始时间上限，为{@code null}时不限制
     * @param page        页码，从1开始
     * @param size        每页记录数
     * @return 分页扫描记录列表
     */
    PageResponse<LaserLidarScanResponse> listScans(String captureFile, LocalDateTime startTime, LocalDateTime endTime,
        Integer page, Integer size);

    /**
     * 根据扫描ID查询单条扫描记录详情
     *
     * @param scanId 扫描记录ID
     * @return 扫描记录详情
     */
    LaserLidarScanResponse getScan(Integer scanId);

    /**
     * 分页查询指定扫描下的帧列表
     *
     * @param scanId          所属扫描记录ID
     * @param frameIndexStart 帧索引起始值（含），为{@code null}时不限制
     * @param frameIndexEnd   帧索引结束值（含），为{@code null}时不限制
     * @param page            页码，从1开始
     * @param size            每页记录数
     * @return 分页帧列表
     */
    PageResponse<LaserLidarFrameResponse> listFrames(Integer scanId, Integer frameIndexStart, Integer frameIndexEnd,
        Integer page, Integer size);

    /**
     * 分页查询点云数据
     *
     * @param scanId       所属扫描记录ID，为{@code null}时不过滤
     * @param frameId      所属帧ID，为{@code null}时不过滤
     * @param channelIndex 通道索引（0-31），为{@code null}时不过滤
     * @param startTime    点云时间戳下限，为{@code null}时不限制
     * @param endTime      点云时间戳上限，为{@code null}时不限制
     * @param page         页码，从1开始
     * @param size         每页记录数
     * @return 分页点云数据列表
     */
    PageResponse<LaserLidarPointResponse> listPoints(Integer scanId, Integer frameId, Integer channelIndex,
        LocalDateTime startTime, LocalDateTime endTime, Integer page, Integer size);
}
