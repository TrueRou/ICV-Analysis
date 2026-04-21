package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

public class LaserLidarFrameTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarFrameTableDef LASER_LIDAR_FRAME = new LaserLidarFrameTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn SCAN_ID = new QueryColumn(this, "scan_id");
    public final QueryColumn FRAME_INDEX = new QueryColumn(this, "frame_index");
    public final QueryColumn POINT_COUNT = new QueryColumn(this, "point_count");
    public final QueryColumn TIMESTAMP_START = new QueryColumn(this, "timestamp_start");
    public final QueryColumn TIMESTAMP_END = new QueryColumn(this, "timestamp_end");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[] {
            ID, SCAN_ID, FRAME_INDEX, POINT_COUNT, TIMESTAMP_START, TIMESTAMP_END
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
