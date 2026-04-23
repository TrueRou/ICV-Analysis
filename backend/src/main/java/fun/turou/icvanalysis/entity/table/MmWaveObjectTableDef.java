package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 *  表定义层。
 *
 * @author turou
 * @since 2026-04-23
 */
public class MmWaveObjectTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final MmWaveObjectTableDef MM_WAVE_OBJECT = new MmWaveObjectTableDef();

    /**
     * 主键ID
     */
    public final QueryColumn ID = new QueryColumn(this, "id");

    /**
     * 雷达截面积(dBm²)，res=0.5，offset=-64
     */
    public final QueryColumn RCS = new QueryColumn(this, "rcs");

    /**
     * 所属扫描记录ID
     */
    public final QueryColumn SCAN_ID = new QueryColumn(this, "scan_id");

    /**
     * 横向加速度(m/s²)，res=0.01，offset=-2.5
     */
    public final QueryColumn AREL_LAT = new QueryColumn(this, "arel_lat");

    /**
     * 横向距离(m)，res=0.2，offset=-204.6
     */
    public final QueryColumn DIST_LAT = new QueryColumn(this, "dist_lat");

    /**
     * 动态属性（运动/静止等）
     */
    public final QueryColumn DYN_PROP = new QueryColumn(this, "dyn_prop");

    /**
     * 横向相对速度(m/s)，res=0.25，offset=-64
     */
    public final QueryColumn VREL_LAT = new QueryColumn(this, "vrel_lat");

    /**
     * 纵向加速度(m/s²)，res=0.01，offset=-10
     */
    public final QueryColumn AREL_LONG = new QueryColumn(this, "arel_long");

    /**
     * 纵向距离(m)，res=0.2，offset=-500
     */
    public final QueryColumn DIST_LONG = new QueryColumn(this, "dist_long");

    /**
     * 雷达分配的目标ID
     */
    public final QueryColumn OBJECT_ID = new QueryColumn(this, "object_id");

    /**
     * 纵向相对速度(m/s)，res=0.25，offset=-128
     */
    public final QueryColumn VREL_LONG = new QueryColumn(this, "vrel_long");

    /**
     * 创建时间
     */
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * 测量状态
     */
    public final QueryColumn MEAS_STATE = new QueryColumn(this, "meas_state");

    /**
     * 时间戳
     */
    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");

    /**
     * 横向加速度RMS
     */
    public final QueryColumn AREL_LAT_RMS = new QueryColumn(this, "arel_lat_rms");

    /**
     * 横向距离RMS
     */
    public final QueryColumn DIST_LAT_RMS = new QueryColumn(this, "dist_lat_rms");

    /**
     * 当前周期目标数量
     */
    public final QueryColumn NOF_OBJECTS = new QueryColumn(this, "nof_objects");

    /**
     * 横向速度RMS
     */
    public final QueryColumn VREL_LAT_RMS = new QueryColumn(this, "vrel_lat_rms");

    /**
     * 纵向加速度RMS
     */
    public final QueryColumn AREL_LONG_RMS = new QueryColumn(this, "arel_long_rms");

    /**
     * 纵向距离RMS
     */
    public final QueryColumn DIST_LONG_RMS = new QueryColumn(this, "dist_long_rms");

    /**
     * 测量周期计数器
     */
    public final QueryColumn MEAS_COUNTER = new QueryColumn(this, "meas_counter");

    /**
     * 目标分类
     */
    public final QueryColumn OBJECT_CLASS = new QueryColumn(this, "object_class");

    /**
     * 目标宽度(m)，res=0.2
     */
    public final QueryColumn OBJECT_WIDTH = new QueryColumn(this, "object_width");

    /**
     * 存在概率
     */
    public final QueryColumn PROB_OF_EXIST = new QueryColumn(this, "prob_of_exist");

    /**
     * 纵向速度RMS
     */
    public final QueryColumn VREL_LONG_RMS = new QueryColumn(this, "vrel_long_rms");

    /**
     * 目标长度(m)，res=0.2
     */
    public final QueryColumn OBJECT_LENGTH = new QueryColumn(this, "object_length");

    /**
     * 方向角RMS
     */
    public final QueryColumn ORIENTATION_RMS = new QueryColumn(this, "orientation_rms");

    /**
     * 碰撞预警
     */
    public final QueryColumn COLLISION_WARNING = new QueryColumn(this, "collision_warning");

    /**
     * 接口版本
     */
    public final QueryColumn INTERFACE_VERSION = new QueryColumn(this, "interface_version");

    /**
     * 方向角(°)，res=0.4，offset=-180
     */
    public final QueryColumn ORIENTATION_ANGLE = new QueryColumn(this, "orientation_angle");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, SCAN_ID, TIMESTAMP, CREATED_AT, MEAS_COUNTER, NOF_OBJECTS, INTERFACE_VERSION, OBJECT_ID, DIST_LONG, DIST_LAT, VREL_LONG, VREL_LAT, RCS, DYN_PROP, DIST_LONG_RMS, DIST_LAT_RMS, VREL_LONG_RMS, VREL_LAT_RMS, AREL_LONG_RMS, AREL_LAT_RMS, ORIENTATION_RMS, PROB_OF_EXIST, MEAS_STATE, AREL_LONG, AREL_LAT, ORIENTATION_ANGLE, OBJECT_LENGTH, OBJECT_WIDTH, OBJECT_CLASS, COLLISION_WARNING};

    public MmWaveObjectTableDef() {
        super("", "tbl_mm_wave_object");
    }

    private MmWaveObjectTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public MmWaveObjectTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new MmWaveObjectTableDef("", "tbl_mm_wave_object", alias));
    }

}
