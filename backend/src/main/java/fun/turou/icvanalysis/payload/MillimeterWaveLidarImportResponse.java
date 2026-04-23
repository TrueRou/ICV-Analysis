package fun.turou.icvanalysis.payload;

import lombok.Data;

/**
 * 毫米波雷达导入结果。
 */
@Data
public class MillimeterWaveLidarImportResponse {
    /**
     * 扫描记录 ID。
     */
    private Integer scanId;

    /**
     * 导入的源文件名。
     */
    private String fileName;

    /**
     * 传感器 ID。
     */
    private Integer sensorId;

    /**
     * 导入后的总帧数。
     */
    private Integer totalFrames;

    /**
     * 实际入库目标对象总数。
     */
    private Integer objectsStored;

    /**
     * 导入状态。
     */
    private String status;

    /**
     * 文件中解析到的目标对象总数。
     */
    private Integer totalObjectsInFile;

    /**
     * 实际采用的采样比。
     */
    private Integer samplingRatio;

    /**
     * 推荐采样比。
     */
    private Integer recommendedSamplingRatio;
}
