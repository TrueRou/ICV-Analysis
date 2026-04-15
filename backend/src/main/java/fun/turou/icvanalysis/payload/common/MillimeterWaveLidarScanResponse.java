package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 毫米波雷达扫描记录响应。
 */
@Data
public class MillimeterWaveLidarScanResponse {
    private Integer id;
    private String fileName;
    private Integer sensorId;
    private Integer totalFrames;
    private Integer objectsStored;
    private String status;
    private LocalDateTime createdAt;
}
