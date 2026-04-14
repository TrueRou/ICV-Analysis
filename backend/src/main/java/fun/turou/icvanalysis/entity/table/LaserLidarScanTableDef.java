package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 激光雷达扫描批次表定义层。
 */
public class LaserLidarScanTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarScanTableDef LASER_LIDAR_SCAN = new LaserLidarScanTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn CAPTURE_FILE = new QueryColumn(this, "capture_file");
    public final QueryColumn MOTOR_RPM = new QueryColumn(this, "motor_rpm");
    public final QueryColumn ECHO_MODE = new QueryColumn(this, "echo_mode");
    public final QueryColumn HORIZONTAL_CORRECTION_A1_DEG = new QueryColumn(this, "horizontal_correction_a1_deg");
    public final QueryColumn HORIZONTAL_CORRECTION_A2_DEG = new QueryColumn(this, "horizontal_correction_a2_deg");
    public final QueryColumn HORIZONTAL_CORRECTION_A3_DEG = new QueryColumn(this, "horizontal_correction_a3_deg");
    public final QueryColumn HORIZONTAL_CORRECTION_A4_DEG = new QueryColumn(this, "horizontal_correction_a4_deg");
    public final QueryColumn IMPORTED_PACKETS = new QueryColumn(this, "imported_packets");
    public final QueryColumn IMPORTED_POINTS = new QueryColumn(this, "imported_points");
    public final QueryColumn IMPORTED_FRAMES = new QueryColumn(this, "imported_frames");
    public final QueryColumn OBSERVED_DIFOP_PACKETS = new QueryColumn(this, "observed_difop_packets");
    public final QueryColumn STARTED_AT = new QueryColumn(this, "started_at");
    public final QueryColumn ENDED_AT = new QueryColumn(this, "ended_at");
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[] {
            ID, CAPTURE_FILE, MOTOR_RPM, ECHO_MODE, HORIZONTAL_CORRECTION_A1_DEG,
            HORIZONTAL_CORRECTION_A2_DEG, HORIZONTAL_CORRECTION_A3_DEG, HORIZONTAL_CORRECTION_A4_DEG,
            IMPORTED_PACKETS, IMPORTED_POINTS, IMPORTED_FRAMES, OBSERVED_DIFOP_PACKETS,
            STARTED_AT, ENDED_AT, CREATED_AT
    };

    public LaserLidarScanTableDef() {
        super("", "tbl_laser_lidar_scan");
    }

    private LaserLidarScanTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public LaserLidarScanTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LaserLidarScanTableDef("", "tbl_laser_lidar_scan", alias));
    }
}
