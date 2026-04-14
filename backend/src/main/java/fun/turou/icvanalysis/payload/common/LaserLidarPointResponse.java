package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 激光雷达点响应。
 */
@Data
public class LaserLidarPointResponse {
    private Integer id;
    private Integer scanId;
    private Integer frameId;
    private Integer packetIndex;
    private Integer blockIndex;
    private Integer channelIndex;
    private Integer returnIndex;
    private String echoMode;
    private Long deviceTimestampUs;
    private LocalDateTime packetUtcTime;
    private LocalDateTime firingTimeUtc;
    private Integer rawDistance;
    private Double distanceMeters;
    private Integer intensity;
    private Double relativeAzimuthDeg;
    private Double horizontalCorrectionDeg;
    private Double correctedAzimuthDeg;
    private Double verticalAngleDeg;
    private Double xxMeters;
    private Double yyMeters;
    private Double zzMeters;
}
