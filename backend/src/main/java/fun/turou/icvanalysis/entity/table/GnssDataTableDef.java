package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 *  表定义层。
 *
 * @author aaa
 * @since 2026-04-14
 */
public class GnssDataTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final GnssDataTableDef GNSS_DATA = new GnssDataTableDef();

    /**
     * 车辆速度
     */
    public final QueryColumn V = new QueryColumn(this, "v");

    /**
     * 校验
     */
    public final QueryColumn CS = new QueryColumn(this, "cs");

    /**
     * 主键ID
     */
    public final QueryColumn ID = new QueryColumn(this, "id");

    /**
     * 东向速度 - 单位：米/秒
     */
    public final QueryColumn VE = new QueryColumn(this, "ve");

    /**
     * 北向速度 - 单位：米/秒
     */
    public final QueryColumn VN = new QueryColumn(this, "vn");

    /**
     * 天向速度 - 单位：米/秒
     */
    public final QueryColumn VU = new QueryColumn(this, "vu");

    /**
     * 差分延时
     */
    public final QueryColumn AGE = new QueryColumn(this, "age");

    /**
     * 加速度X轴
     */
    public final QueryColumn ACC_X = new QueryColumn(this, "acc_x");

    /**
     * 加速度Y轴
     */
    public final QueryColumn ACC_Y = new QueryColumn(this, "acc_y");

    /**
     * 加速度Z轴
     */
    public final QueryColumn ACC_Z = new QueryColumn(this, "acc_z");

    /**
     * 固定包尾
     */
    public final QueryColumn CRLF = new QueryColumn(this, "crlf");

    /**
     * 主天线卫星数
     */
    public final QueryColumn NSV1 = new QueryColumn(this, "nsv1");

    /**
     * 副天线卫星数
     */
    public final QueryColumn NSV2 = new QueryColumn(this, "nsv2");

    /**
     * 横滚角 - (-180至180度)，车身右侧为正
     */
    public final QueryColumn ROLL = new QueryColumn(this, "roll");

    /**
     * 陀螺X轴
     */
    public final QueryColumn GYRO_X = new QueryColumn(this, "gyro_x");

    /**
     * 陀螺Y轴
     */
    public final QueryColumn GYRO_Y = new QueryColumn(this, "gyro_y");

    /**
     * 陀螺Z轴
     */
    public final QueryColumn GYRO_Z = new QueryColumn(this, "gyro_z");

    /**
     * 俯仰角 - (-90至90度)，车头上扬为正
     */
    public final QueryColumn PITCH = new QueryColumn(this, "pitch");

    /**
     * 报文头 - $GPCHC
     */
    public final QueryColumn HEADER = new QueryColumn(this, "header");

    /**
     * 系统/卫星状态
     */
    public final QueryColumn STATUS = new QueryColumn(this, "status");

    /**
     * GPS时间 - 自本周日00:00:00至当前的秒数
     */
    public final QueryColumn GPS_TIME = new QueryColumn(this, "gps_time");

    /**
     * GPS周 - 自1980-1-6至当前的星期数
     */
    public final QueryColumn GPS_WEEK = new QueryColumn(this, "gps_week");

    /**
     * 航向角 - 0至359.99度，北偏东顺时针为正
     */
    public final QueryColumn HEADING = new QueryColumn(this, "heading");

    /**
     * 原始数据行
     */
    public final QueryColumn RAW_DATA = new QueryColumn(this, "raw_data");

    /**
     * 预留/警告
     */
    public final QueryColumn WARNING = new QueryColumn(this, "warning");

    /**
     * 高度 - 单位：米
     */
    public final QueryColumn ALTITUDE = new QueryColumn(this, "altitude");

    /**
     * 纬度 - (-90°至90°)
     */
    public final QueryColumn LATITUDE = new QueryColumn(this, "latitude");

    /**
     * 创建时间
     */
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * 经度 - (-180°至180°)
     */
    public final QueryColumn LONGITUDE = new QueryColumn(this, "longitude");

    /**
     * 时间戳
     */
    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, TIMESTAMP, HEADER, GPS_WEEK, GPS_TIME, HEADING, PITCH, ROLL, GYRO_X, GYRO_Y, GYRO_Z, ACC_X, ACC_Y, ACC_Z, LATITUDE, LONGITUDE, ALTITUDE, VE, VN, VU, V, NSV1, NSV2, STATUS, AGE, WARNING, CS, CRLF, RAW_DATA, CREATED_AT};

    public GnssDataTableDef() {
        super("", "tbl_gnss_data");
    }

    private GnssDataTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public GnssDataTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new GnssDataTableDef("", "tbl_gnss_data", alias));
    }

}
