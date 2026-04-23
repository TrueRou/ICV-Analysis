package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 机械激光雷达扫描响应。
 */
@Data
public class LaserLidarScanResponse {
    /** 扫描记录 ID。 */
    private Integer id;
    /** 抓包文件名。 */
    private String captureFile;
    /** 导入帧数。 */
    private Integer importedFrames;
    /** 导入点数。 */
    private Integer importedPoints;
    /** 下采样比例。 */
    private Integer downsampleRatio;
    /** 创建时间。 */
    private LocalDateTime createdAt;
}
