package fun.turou.icvanalysis.payload.common;

import lombok.Data;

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
    private Long deviceTimestampUs;
    private Double channelFiringOffsetUs;
    private Long realTimestampUs;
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
