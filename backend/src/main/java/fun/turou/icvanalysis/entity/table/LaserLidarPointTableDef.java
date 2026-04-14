package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 激光雷达点云明细表定义层。
 */
public class LaserLidarPointTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarPointTableDef LASER_LIDAR_POINT = new LaserLidarPointTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn SCAN_ID = new QueryColumn(this, "scan_id");
    public final QueryColumn FRAME_ID = new QueryColumn(this, "frame_id");
    public final QueryColumn CAPTURE_FILE = new QueryColumn(this, "capture_file");
    public final QueryColumn SOURCE_IP = new QueryColumn(this, "source_ip");
    public final QueryColumn DESTINATION_IP = new QueryColumn(this, "destination_ip");
    public final QueryColumn PACKET_INDEX = new QueryColumn(this, "packet_index");
    public final QueryColumn BLOCK_INDEX = new QueryColumn(this, "block_index");
    public final QueryColumn CHANNEL_INDEX = new QueryColumn(this, "channel_index");
    public final QueryColumn RETURN_INDEX = new QueryColumn(this, "return_index");
    public final QueryColumn ECHO_MODE = new QueryColumn(this, "echo_mode");
    public final QueryColumn DEVICE_TIMESTAMP_US = new QueryColumn(this, "device_timestamp_us");
    public final QueryColumn PACKET_UTC_TIME = new QueryColumn(this, "packet_utc_time");
    public final QueryColumn PCAP_TIMESTAMP = new QueryColumn(this, "pcap_timestamp");
    public final QueryColumn FIRING_TIME_UTC = new QueryColumn(this, "firing_time_utc");
    public final QueryColumn CHANNEL_FIRING_OFFSET_US = new QueryColumn(this, "channel_firing_offset_us");
    public final QueryColumn RAW_DISTANCE = new QueryColumn(this, "raw_distance");
    public final QueryColumn DISTANCE_METERS = new QueryColumn(this, "distance_meters");
    public final QueryColumn INTENSITY = new QueryColumn(this, "intensity");
    public final QueryColumn RELATIVE_AZIMUTH_DEG = new QueryColumn(this, "relative_azimuth_deg");
    public final QueryColumn HORIZONTAL_CORRECTION_DEG = new QueryColumn(this, "horizontal_correction_deg");
    public final QueryColumn CORRECTED_AZIMUTH_DEG = new QueryColumn(this, "corrected_azimuth_deg");
    public final QueryColumn VERTICAL_ANGLE_DEG = new QueryColumn(this, "vertical_angle_deg");
    public final QueryColumn X_METERS = new QueryColumn(this, "x_meters");
    public final QueryColumn Y_METERS = new QueryColumn(this, "y_meters");
    public final QueryColumn Z_METERS = new QueryColumn(this, "z_meters");
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[] {
            ID, SCAN_ID, FRAME_ID, CAPTURE_FILE, SOURCE_IP, DESTINATION_IP, PACKET_INDEX, BLOCK_INDEX,
            CHANNEL_INDEX, RETURN_INDEX, ECHO_MODE, DEVICE_TIMESTAMP_US, PACKET_UTC_TIME, PCAP_TIMESTAMP,
            FIRING_TIME_UTC, CHANNEL_FIRING_OFFSET_US, RAW_DISTANCE, DISTANCE_METERS, INTENSITY,
            RELATIVE_AZIMUTH_DEG, HORIZONTAL_CORRECTION_DEG, CORRECTED_AZIMUTH_DEG, VERTICAL_ANGLE_DEG,
            X_METERS, Y_METERS, Z_METERS, CREATED_AT
    };

    public LaserLidarPointTableDef() {
        super("", "tbl_laser_lidar_point");
    }

    private LaserLidarPointTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public LaserLidarPointTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LaserLidarPointTableDef("", "tbl_laser_lidar_point", alias));
    }
}
