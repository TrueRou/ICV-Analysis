package fun.turou.icvanalysis.payload;

import lombok.Data;

/**
 * 毫米波雷达导入结果。
 */
@Data
public class MillimeterWaveLidarImportResponse {
    private Integer scanId;
    private String fileName;
    private Integer sensorId;
    private Integer totalFrames;
    private Integer objectsStored;
    private String status;
    private Integer totalObjectsInFile;
    private Integer samplingRatio;
    private Integer recommendedSamplingRatio;
}
