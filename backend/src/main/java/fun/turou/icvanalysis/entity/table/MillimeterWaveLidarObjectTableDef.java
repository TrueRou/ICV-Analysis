package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 雷达目标数据表定义层。
 *
 * @author turou
 * @since 2026-04-13
 */
public class MillimeterWaveLidarObjectTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     *
     */
    public static final MillimeterWaveLidarObjectTableDef LIDAR_OBJECT = new MillimeterWaveLidarObjectTableDef();


    public final QueryColumn ID = new QueryColumn(this, "id");


    public final QueryColumn SESSION_ID = new QueryColumn(this, "session_id");


    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");


    public final QueryColumn MEAS_COUNTER = new QueryColumn(this, "meas_counter");


    public final QueryColumn OBJECT_ID = new QueryColumn(this, "object_id");


    public final QueryColumn NOF_OBJECTS = new QueryColumn(this, "nof_objects");


    public final QueryColumn DIST_LONG = new QueryColumn(this, "dist_long");


    public final QueryColumn DIST_LAT = new QueryColumn(this, "dist_lat");


    public final QueryColumn VREL_LONG = new QueryColumn(this, "vrel_long");


    public final QueryColumn VREL_LAT = new QueryColumn(this, "vrel_lat");


    public final QueryColumn RCS = new QueryColumn(this, "rcs");


    public final QueryColumn DYN_PROP = new QueryColumn(this, "dyn_prop");


    public final QueryColumn DIST_LONG_RMS = new QueryColumn(this, "dist_long_rms");


    public final QueryColumn DIST_LAT_RMS = new QueryColumn(this, "dist_lat_rms");


    public final QueryColumn VREL_LONG_RMS = new QueryColumn(this, "vrel_long_rms");


    public final QueryColumn VREL_LAT_RMS = new QueryColumn(this, "vrel_lat_rms");


    public final QueryColumn AREL_LONG_RMS = new QueryColumn(this, "arel_long_rms");


    public final QueryColumn AREL_LAT_RMS = new QueryColumn(this, "arel_lat_rms");


    public final QueryColumn ORIENTATION_RMS = new QueryColumn(this, "orientation_rms");


    public final QueryColumn PROB_OF_EXIST = new QueryColumn(this, "prob_of_exist");


    public final QueryColumn MEAS_STATE = new QueryColumn(this, "meas_state");


    public final QueryColumn AREL_LONG = new QueryColumn(this, "arel_long");


    public final QueryColumn AREL_LAT = new QueryColumn(this, "arel_lat");


    public final QueryColumn ORIENTATION_ANGLE = new QueryColumn(this, "orientation_angle");


    public final QueryColumn OBJECT_LENGTH = new QueryColumn(this, "object_length");


    public final QueryColumn OBJECT_WIDTH = new QueryColumn(this, "object_width");


    public final QueryColumn OBJECT_CLASS = new QueryColumn(this, "object_class");


    public final QueryColumn COLLISION_WARNING = new QueryColumn(this, "collision_warning");


    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, SESSION_ID, TIMESTAMP, MEAS_COUNTER, OBJECT_ID, NOF_OBJECTS, DIST_LONG, DIST_LAT, VREL_LONG, VREL_LAT, RCS, DYN_PROP, DIST_LONG_RMS, DIST_LAT_RMS, VREL_LONG_RMS, VREL_LAT_RMS, AREL_LONG_RMS, AREL_LAT_RMS, ORIENTATION_RMS, PROB_OF_EXIST, MEAS_STATE, AREL_LONG, AREL_LAT, ORIENTATION_ANGLE, OBJECT_LENGTH, OBJECT_WIDTH, OBJECT_CLASS, COLLISION_WARNING, CREATED_AT};

    public MillimeterWaveLidarObjectTableDef() {
        super("", "tbl_mm_wave_object");
    }

    private MillimeterWaveLidarObjectTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public MillimeterWaveLidarObjectTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new MillimeterWaveLidarObjectTableDef("", "tbl_mm_wave_object", alias));
    }

}
