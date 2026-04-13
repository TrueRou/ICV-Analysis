package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 激光雷达导入结果。
 */
@Data
public class LaserLidarImportResponse {
    private String captureFile;
    private Integer importedPackets;
    private Integer importedPoints;
    private Integer observedDifopPackets;
    private Integer motorRpm;
    private Double horizontalCorrectionA1Deg;
    private Double horizontalCorrectionA2Deg;
    private String echoMode;
}
