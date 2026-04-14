package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import com.mybatisflex.core.activerecord.Model;

import java.io.Serial;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * GNSS数据实体类 - 存储$GPCHC协议解析后的数据
 *
 * @author hby
 * @since 2026-04-14
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_gnss_data")
public class GnssData extends Model<GnssData> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    /** 时间戳 */
    private LocalDateTime timestamp;

    /** 报文头 - $GPCHC */
    private String header;

    /** GPS周 - 自1980-1-6至当前的星期数 */
    private Integer gpsWeek;

    /** GPS时间 - 自本周日00:00:00至当前的秒数 */
    private Double gpsTime;

    /** 航向角 - 0至359.99度，北偏东顺时针为正 */
    private Double heading;

    /** 俯仰角 - (-90至90度)，车头上扬为正 */
    private Double pitch;

    /** 横滚角 - (-180至180度)，车身右侧为正 */
    private Double roll;

    /** 陀螺X轴 */
    private Double gyroX;

    /** 陀螺Y轴 */
    private Double gyroY;

    /** 陀螺Z轴 */
    private Double gyroZ;

    /** 加速度X轴 */
    private Double accX;

    /** 加速度Y轴 */
    private Double accY;

    /** 加速度Z轴 */
    private Double accZ;

    /** 纬度 - (-90°至90°) */
    private Double latitude;

    /** 经度 - (-180°至180°) */
    private Double longitude;

    /** 高度 - 单位：米 */
    private Double altitude;

    /** 东向速度 - 单位：米/秒 */
    private Double ve;

    /** 北向速度 - 单位：米/秒 */
    private Double vn;

    /** 天向速度 - 单位：米/秒 */
    private Double vu;

    /** 车辆速度 */
    private Double v;

    /** 主天线卫星数 */
    private Integer nsv1;

    /** 副天线卫星数 */
    private Integer nsv2;

    /**
     * 系统/卫星状态
     * 低半字节：0初始化, 1卫导模式, 2组合导航模式, 3纯惯导模式
     * 高半字节：0不定位不定向, 1单点定位定向, 2伪距差分定位定向, 3组合推算, 4RTK稳定解定位定向, 5RTK浮点解定位定向, 6单点定位不定向, 7伪距差分定位不定向, 8RTK稳定解定位不定向, 9RTK浮点解定位不定向
     */
    private Integer status;

    /** 差分延时 */
    private Integer age;

    /** 预留 */
    private Integer warning;

    /** 校验 */
    private String cs;

    /** 固定包尾 */
    private String crlf;

    /** 原始数据行 */
    private String rawData;

    /** 创建时间 */
    private LocalDateTime createdAt;

}
