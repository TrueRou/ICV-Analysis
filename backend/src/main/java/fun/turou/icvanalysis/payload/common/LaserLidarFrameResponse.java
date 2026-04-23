package fun.turou.icvanalysis.payload.common;

import lombok.Data;

/**
 * 机械激光雷达帧数据响应。
 */
@Data
public class LaserLidarFrameResponse {
    /** 帧记录 ID。 */
    private Integer id;
    /** 扫描 ID。 */
    private Integer scanId;
    /** 帧序号。 */
    private Integer frameIndex;
    /** 点数量。 */
    private Integer pointCount;
    /** 帧起始时间戳（秒）。 */
    private Double timestampStart;
    /** 帧结束时间戳（秒）。 */
    private Double timestampEnd;
}
