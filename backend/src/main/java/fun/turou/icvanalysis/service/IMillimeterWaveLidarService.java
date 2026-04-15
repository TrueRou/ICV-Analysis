package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 毫米波雷达数据服务接口
 * <p>
 * 提供毫米波雷达（如大陆ARS408）CAN总线原始数据文件的导入解析与目标数据导出能力。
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
     * 解析 .bin/.log 格式的CAN总线录制文件，从中提取雷达目标对象数据并持久化到数据库。
     * 同一{@code sessionName}下的数据归属同一采集会话。
     *
     * @param file        上传的CAN总线录制文件（.bin/.log）
     * @param sessionName 会话名称，用于标识一次数据采集
     * @param sensorType  传感器型号，如 "ARS408"
     * @param sensorId    传感器编号，用于区分多传感器场景
     * @return 导入结果摘要，包含会话ID、解析的CAN帧数、目标对象数等统计信息
     */
    Map<String, Object> importLidarFile(MultipartFile file, String sessionName,
                                        String sensorType, int sensorId);

    /**
     * 按会话ID导出雷达目标对象数据
     * <p>
     * 查询指定采集会话下的所有目标对象，按时间戳升序返回，可用于前端可视化或JSON导出。
     *
     * @param sessionId 采集会话ID
     * @return 该会话下的全部目标对象列表，按时间戳升序排列
     */
    List<MillimeterWaveLidarObject> exportObjectsToJson(String sessionId);
}
