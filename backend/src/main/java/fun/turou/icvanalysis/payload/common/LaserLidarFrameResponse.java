package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 激光雷达帧响应。
 */
@Data
public class LaserLidarFrameResponse {
    private Integer id;
    private Integer scanId;
    private Integer frameIndex;
    private Integer packetIndex;
    private Integer pointCount;
    private LocalDateTime packetUtcTime;
    private LocalDateTime pcapTimestamp;
    private Double azimuthStartDeg;
    private Double azimuthEndDeg;
    private LocalDateTime createdAt;
}
