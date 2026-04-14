package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * GNSS数据表定义层
 *
 * @author hby
 * @since 2026-04-14
 */
public class GnssDataTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 单例实例
     */
    public static final GnssDataTableDef GNSS_DATA = new GnssDataTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");
    public final QueryColumn HEADER = new QueryColumn(this, "header");
    public final QueryColumn GPS_WEEK = new QueryColumn(this, "gps_week");
    public final QueryColumn GPS_TIME = new QueryColumn(this, "gps_time");
    public final QueryColumn HEADING = new QueryColumn(this, "heading");
    public final QueryColumn PITCH = new QueryColumn(this, "pitch");
    public final QueryColumn ROLL = new QueryColumn(this, "roll");
    public final QueryColumn GYRO_X = new QueryColumn(this, "gyro_x");
    public final QueryColumn GYRO_Y = new QueryColumn(this, "gyro_y");
    public final QueryColumn GYRO_Z = new QueryColumn(this, "gyro_z");
    public final QueryColumn ACC_X = new QueryColumn(this, "acc_x");
    public final QueryColumn ACC_Y = new QueryColumn(this, "acc_y");
    public final QueryColumn ACC_Z = new QueryColumn(this, "acc_z");
    public final QueryColumn LATITUDE = new QueryColumn(this, "latitude");
    public final QueryColumn LONGITUDE = new QueryColumn(this, "longitude");
    public final QueryColumn ALTITUDE = new QueryColumn(this, "altitude");
    public final QueryColumn VE = new QueryColumn(this, "ve");
    public final QueryColumn VN = new QueryColumn(this, "vn");
    public final QueryColumn VU = new QueryColumn(this, "vu");
    public final QueryColumn V = new QueryColumn(this, "v");
    public final QueryColumn NSV1 = new QueryColumn(this, "nsv1");
    public final QueryColumn NSV2 = new QueryColumn(this, "nsv2");
    public final QueryColumn STATUS = new QueryColumn(this, "status");
    public final QueryColumn AGE = new QueryColumn(this, "age");
    public final QueryColumn WARNING = new QueryColumn(this, "warning");
    public final QueryColumn CS = new QueryColumn(this, "cs");
    public final QueryColumn CRLF = new QueryColumn(this, "crlf");
    public final QueryColumn RAW_DATA = new QueryColumn(this, "raw_data");
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * 所有字段
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{
        ID, TIMESTAMP, HEADER, GPS_WEEK, GPS_TIME, HEADING, PITCH, ROLL,
        GYRO_X, GYRO_Y, GYRO_Z, ACC_X, ACC_Y, ACC_Z, LATITUDE, LONGITUDE,
        ALTITUDE, VE, VN, VU, V, NSV1, NSV2, STATUS, AGE, WARNING, CS, CRLF,
        RAW_DATA, CREATED_AT
    };

    public GnssDataTableDef() {
        super("", "tbl_gnss_data");
    }

    private GnssDataTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public GnssDataTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new GnssDataTableDef("", "tbl_gnss_data", alias));
    }

}
