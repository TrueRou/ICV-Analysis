package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.mybatisflex.core.activerecord.Model;

import java.io.Serial;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 *  实体类。
 *
 * @author aaa
 * @since 2026-04-14
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_gnss_data")
public class GnssData extends Model<GnssData> {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @Id(keyType = KeyType.Auto)
    private Integer id;

    /**
     * 时间戳
     */
    private LocalDateTime timestamp;

    /**
     * 报文头 - $GPCHC
     */
    private String header;

    /**
     * GPS周 - 自1980-1-6至当前的星期数
     */
    private Integer gpsWeek;

    /**
     * GPS时间 - 自本周日00:00:00至当前的秒数
     */
    private BigDecimal gpsTime;

    /**
     * 航向角 - 0至359.99度，北偏东顺时针为正
     */
    private BigDecimal heading;

    /**
     * 俯仰角 - (-90至90度)，车头上扬为正
     */
    private BigDecimal pitch;

    /**
     * 横滚角 - (-180至180度)，车身右侧为正
     */
    private BigDecimal roll;

    /**
     * 陀螺X轴
     */
    private BigDecimal gyroX;

    /**
     * 陀螺Y轴
     */
    private BigDecimal gyroY;

    /**
     * 陀螺Z轴
     */
    private BigDecimal gyroZ;

    /**
     * 加速度X轴
     */
    private BigDecimal accX;

    /**
     * 加速度Y轴
     */
    private BigDecimal accY;

    /**
     * 加速度Z轴
     */
    private BigDecimal accZ;

    /**
     * 纬度 - (-90°至90°)
     */
    private BigDecimal latitude;

    /**
     * 经度 - (-180°至180°)
     */
    private BigDecimal longitude;

    /**
     * 高度 - 单位：米
     */
    private BigDecimal altitude;

    /**
     * 东向速度 - 单位：米/秒
     */
    private BigDecimal ve;

    /**
     * 北向速度 - 单位：米/秒
     */
    private BigDecimal vn;

    /**
     * 天向速度 - 单位：米/秒
     */
    private BigDecimal vu;

    /**
     * 车辆速度
     */
    private BigDecimal v;

    /**
     * 主天线卫星数
     */
    private Integer nsv1;

    /**
     * 副天线卫星数
     */
    private Integer nsv2;

    /**
     * 系统/卫星状态
     */
    private Integer status;

    /**
     * 差分延时
     */
    private Integer age;

    /**
     * 预留/警告
     */
    private Integer warning;

    /**
     * 校验
     */
    private String cs;

    /**
     * 固定包尾
     */
    private String crlf;

    /**
     * 原始数据行
     */
    private String rawData;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

}
