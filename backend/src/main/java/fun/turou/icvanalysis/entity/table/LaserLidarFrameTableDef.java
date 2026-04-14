package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 激光雷达帧表定义层。
 */
public class LaserLidarFrameTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarFrameTableDef LASER_LIDAR_FRAME = new LaserLidarFrameTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn SCAN_ID = new QueryColumn(this, "scan_id");
    public final QueryColumn FRAME_INDEX = new QueryColumn(this, "frame_index");
    public final QueryColumn PACKET_INDEX = new QueryColumn(this, "packet_index");
    public final QueryColumn POINT_COUNT = new QueryColumn(this, "point_count");
    public final QueryColumn PACKET_UTC_TIME = new QueryColumn(this, "packet_utc_time");
    public final QueryColumn PCAP_TIMESTAMP = new QueryColumn(this, "pcap_timestamp");
    public final QueryColumn AZIMUTH_START_DEG = new QueryColumn(this, "azimuth_start_deg");
    public final QueryColumn AZIMUTH_END_DEG = new QueryColumn(this, "azimuth_end_deg");
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[] {
            ID, SCAN_ID, FRAME_INDEX, PACKET_INDEX, POINT_COUNT, PACKET_UTC_TIME,
            PCAP_TIMESTAMP, AZIMUTH_START_DEG, AZIMUTH_END_DEG, CREATED_AT
    };

    public LaserLidarFrameTableDef() {
        super("", "tbl_laser_lidar_frame");
    }

    private LaserLidarFrameTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public LaserLidarFrameTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LaserLidarFrameTableDef("", "tbl_laser_lidar_frame", alias));
    }
}
