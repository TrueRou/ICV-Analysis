package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.LocalDateTime;
import com.mybatisflex.core.activerecord.Model;

import java.io.Serial;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 *  实体类。
 *
 * @author turou
 * @since 2026-04-23
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_mm_wave_object")
public class MmWaveObject extends Model<MmWaveObject> {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @Id(keyType = KeyType.Auto)
    private Integer id;

    /**
     * 所属扫描记录ID
     */
    private Integer scanId;

    /**
     * 时间戳
     */
    private LocalDateTime timestamp;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 测量周期计数器
     */
    private Integer measCounter;

    /**
     * 当前周期目标数量
     */
    private Integer nofObjects;

    /**
     * 接口版本
     */
    private Integer interfaceVersion;

    /**
     * 雷达分配的目标ID
     */
    private Integer objectId;

    /**
     * 纵向距离(m)，res=0.2，offset=-500
     */
    private Double distLong;

    /**
     * 横向距离(m)，res=0.2，offset=-204.6
     */
    private Double distLat;

    /**
     * 纵向相对速度(m/s)，res=0.25，offset=-128
     */
    private Double vrelLong;

    /**
     * 横向相对速度(m/s)，res=0.25，offset=-64
     */
    private Double vrelLat;

    /**
     * 雷达截面积(dBm²)，res=0.5，offset=-64
     */
    private Double rcs;

    /**
     * 动态属性（运动/静止等）
     */
    private Integer dynProp;

    /**
     * 纵向距离RMS
     */
    private Integer distLongRms;

    /**
     * 横向距离RMS
     */
    private Integer distLatRms;

    /**
     * 纵向速度RMS
     */
    private Integer vrelLongRms;

    /**
     * 横向速度RMS
     */
    private Integer vrelLatRms;

    /**
     * 纵向加速度RMS
     */
    private Integer arelLongRms;

    /**
     * 横向加速度RMS
     */
    private Integer arelLatRms;

    /**
     * 方向角RMS
     */
    private Integer orientationRms;

    /**
     * 存在概率
     */
    private Integer probOfExist;

    /**
     * 测量状态
     */
    private Integer measState;

    /**
     * 纵向加速度(m/s²)，res=0.01，offset=-10
     */
    private Double arelLong;

    /**
     * 横向加速度(m/s²)，res=0.01，offset=-2.5
     */
    private Double arelLat;

    /**
     * 方向角(°)，res=0.4，offset=-180
     */
    private Double orientationAngle;

    /**
     * 目标长度(m)，res=0.2
     */
    private Double objectLength;

    /**
     * 目标宽度(m)，res=0.2
     */
    private Double objectWidth;

    /**
     * 目标分类
     */
    private Integer objectClass;

    /**
     * 碰撞预警
     */
    private Integer collisionWarning;

}
