package fun.turou.icvanalysis.payload;

import lombok.Data;

/**
 * 机械激光雷达导入结果。
 */
@Data
public class LaserLidarImportResponse {
    /**
     * 扫描记录 ID。
     */
    private Integer scanId;

    /**
     * 抓包文件名。
     */
    private String captureFile;

    /**
     * 导入帧数。
     */
    private Integer importedFrames;

    /**
     * 导入点数。
     */
    private Integer importedPoints;

    /**
     * 下采样比例。
     */
    private Integer downsampleRatio;
}
