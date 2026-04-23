package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 毫米波雷达帧（目标对象）响应。
 */
@Data
public class MillimeterWaveLidarFrameResponse {
    /** 记录 ID。 */
    private Integer id;
    /** 所属扫描 ID。 */
    private Integer scanId;
    /** 目标时间戳。 */
    private LocalDateTime timestamp;
    /** 测量计数器。 */
    private Integer measCounter;
    /** 帧内目标数量。 */
    private Integer nofObjects;
    /** 接口版本。 */
    private Integer interfaceVersion;
    /** 目标 ID。 */
    private Integer objectId;
    /** 纵向距离。 */
    private Double distLong;
    /** 横向距离。 */
    private Double distLat;
    /** 纵向相对速度。 */
    private Double vrelLong;
    /** 横向相对速度。 */
    private Double vrelLat;
    /** 雷达散射截面（RCS）。 */
    private Double rcs;
    /** 动态属性。 */
    private Integer dynProp;
    /** 纵向距离 RMS。 */
    private Integer distLongRms;
    /** 横向距离 RMS。 */
    private Integer distLatRms;
    /** 纵向速度 RMS。 */
    private Integer vrelLongRms;
    /** 横向速度 RMS。 */
    private Integer vrelLatRms;
    /** 纵向加速度 RMS。 */
    private Integer arelLongRms;
    /** 横向加速度 RMS。 */
    private Integer arelLatRms;
    /** 朝向角 RMS。 */
    private Integer orientationRms;
    /** 存在概率。 */
    private Integer probOfExist;
    /** 测量状态。 */
    private Integer measState;
    /** 纵向相对加速度。 */
    private Double arelLong;
    /** 横向相对加速度。 */
    private Double arelLat;
    /** 朝向角。 */
    private Double orientationAngle;
    /** 目标长度。 */
    private Double objectLength;
    /** 目标宽度。 */
    private Double objectWidth;
    /** 目标类别。 */
    private Integer objectClass;
    /** 碰撞预警标记。 */
    private Integer collisionWarning;
    /** 创建时间。 */
    private LocalDateTime createdAt;
}
