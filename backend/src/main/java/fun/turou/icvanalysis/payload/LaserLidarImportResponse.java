package fun.turou.icvanalysis.payload;

import lombok.Data;

/**
 * 激光雷达导入结果。
 */
@Data
public class LaserLidarImportResponse {
    private Integer scanId;
    private String captureFile;
    private Integer importedPackets;
    private Integer importedPoints;
    private Integer importedFrames;
    private Integer observedDifopPackets;
    private Integer motorRpm;
    private Double horizontalCorrectionA1Deg;
    private Double horizontalCorrectionA2Deg;
    private Double horizontalCorrectionA3Deg;
    private Double horizontalCorrectionA4Deg;
    private String echoMode;
    private Long totalPointsInFile;
    private Integer samplingRatio;
    private Boolean limitReached;
    private Integer recommendedSamplingRatio;
}
