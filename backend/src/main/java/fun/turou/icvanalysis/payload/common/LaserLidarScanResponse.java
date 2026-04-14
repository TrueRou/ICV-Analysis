package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 激光雷达扫描批次响应。
 */
@Data
public class LaserLidarScanResponse {
    private Integer id;
    private String captureFile;
    private Integer motorRpm;
    private String echoMode;
    private Double horizontalCorrectionA1Deg;
    private Double horizontalCorrectionA2Deg;
    private Double horizontalCorrectionA3Deg;
    private Double horizontalCorrectionA4Deg;
    private Integer importedPackets;
    private Integer importedPoints;
    private Integer importedFrames;
    private Integer observedDifopPackets;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private LocalDateTime createdAt;
}
