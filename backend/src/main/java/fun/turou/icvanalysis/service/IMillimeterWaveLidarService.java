package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.MillimeterWaveLidarImportResponse;
import fun.turou.icvanalysis.payload.common.MillimeterWaveLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.MillimeterWaveLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

/**
 * 毫米波雷达数据服务接口
 * <p>
 * 提供毫米波雷达（如大陆ARS408）CAN总线原始数据文件的导入解析，
 * 以及扫描记录、帧（目标对象）数据的分页查询能力。
 * 导入时解析CAN帧中的目标状态（0x60A）、常规属性（0x60B）、质量信息（0x60C）、
 * 扩展属性（0x60D）及碰撞预警（0x60E）消息，聚合为完整的目标对象后持久化。
 *
 * @author turou
 * @since 2026-04-14
 */
public interface IMillimeterWaveLidarService {

    /**
     * 导入毫米波雷达原始数据文件
     * <p>
     * 解析 .bin/.log/.txt 格式的CAN总线录制文件，从中提取雷达目标对象数据并持久化到数据库。
     * 同一次导入的数据归属同一扫描记录（scan）。
     *
     * @param file          上传的CAN总线录制文件（.bin/.log/.txt）
     * @param sensorId      传感器编号，用于区分多传感器场景
     * @param samplingRatio 采样比，如10表示每10个测量周期保留1个
     * @return 导入结果摘要，包含扫描ID、解析的CAN帧数、目标对象数等统计信息
     */
    MillimeterWaveLidarImportResponse importData(MultipartFile file, int sensorId, int samplingRatio);

    /**
     * 分页查询扫描记录列表
     *
     * @param fileName  文件名过滤条件（模糊匹配），为{@code null}时不过滤
     * @param startTime 创建时间下限，为{@code null}时不限制
     * @param endTime   创建时间上限，为{@code null}时不限制
     * @param page      页码，从1开始
     * @param size      每页记录数
     * @return 分页扫描记录列表
     */
    PageResponse<MillimeterWaveLidarScanResponse> listScans(String fileName, LocalDateTime startTime,
        LocalDateTime endTime, Integer page, Integer size);

    /**
     * 分页查询指定扫描下的帧（目标对象）列表
     *
     * @param scanId            所属扫描记录ID
     * @param measCounterStart  测量周期起始值（含），为{@code null}时不限制
     * @param measCounterEnd    测量周期结束值（含），为{@code null}时不限制
     * @param page              页码，从1开始
     * @param size              每页记录数
     * @return 分页帧列表
     */
    PageResponse<MillimeterWaveLidarFrameResponse> listFrames(Integer scanId, Integer measCounterStart,
        Integer measCounterEnd, Integer page, Integer size);
}
