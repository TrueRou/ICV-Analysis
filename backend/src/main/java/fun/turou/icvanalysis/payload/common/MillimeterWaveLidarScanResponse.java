package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 毫米波雷达扫描记录响应。
 */
@Data
public class MillimeterWaveLidarScanResponse {
    /**
     * 扫描记录 ID。
     */
    private Integer id;

    /**
     * 源文件名。
     */
    private String fileName;

    /**
     * 传感器 ID。
     */
    private Integer sensorId;

    /**
     * 总帧数。
     */
    private Integer totalFrames;

    /**
     * 入库目标对象数。
     */
    private Integer objectsStored;

    /**
     * 扫描状态。
     */
    private String status;

    /**
     * 创建时间。
     */
    private LocalDateTime createdAt;
}
