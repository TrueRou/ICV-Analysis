package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 机械激光雷达点数据响应。
 */
@Data
public class LaserLidarPointResponse {
    /** 点记录 ID。 */
    private Integer id;
    /** 扫描 ID。 */
    private Integer scanId;
    /** 帧 ID。 */
    private Integer frameId;
    /** 点时间戳（秒）。 */
    private Double timestamp;
    /** X 坐标。 */
    private Double x;
    /** Y 坐标。 */
    private Double y;
    /** Z 坐标。 */
    private Double z;
    /** 反射强度。 */
    private Integer intensity;
}
