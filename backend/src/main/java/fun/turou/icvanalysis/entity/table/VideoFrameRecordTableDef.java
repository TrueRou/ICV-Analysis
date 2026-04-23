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
public class VideoFrameRecordTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final VideoFrameRecordTableDef VIDEO_FRAME_RECORD = new VideoFrameRecordTableDef();

    
    public final QueryColumn ID = new QueryColumn(this, "id");

    
    public final QueryColumn WIDTH = new QueryColumn(this, "width");

    
    public final QueryColumn HEIGHT = new QueryColumn(this, "height");

    
    public final QueryColumn REMARK = new QueryColumn(this, "remark");

    
    public final QueryColumn CAMERA_ID = new QueryColumn(this, "camera_id");

    
    public final QueryColumn DATETIME = new QueryColumn(this, "datetime");

    
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    
    public final QueryColumn IMAGE_PATH = new QueryColumn(this, "image_path");

    
    public final QueryColumn IMAGE_SIZE = new QueryColumn(this, "image_size");

    
    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");

    
    public final QueryColumn FRAME_NUMBER = new QueryColumn(this, "frame_number");

    
    public final QueryColumn IMAGE_FORMAT = new QueryColumn(this, "image_format");

    
    public final QueryColumn SOURCE_TOPIC = new QueryColumn(this, "source_topic");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, CAMERA_ID, FRAME_NUMBER, TIMESTAMP, DATETIME, IMAGE_FORMAT, WIDTH, HEIGHT, IMAGE_PATH, SOURCE_TOPIC, IMAGE_SIZE, CREATED_AT, REMARK};

    public VideoFrameRecordTableDef() {
        super("", "tbl_video_frame_record");
    }

    private VideoFrameRecordTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public VideoFrameRecordTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new VideoFrameRecordTableDef("", "tbl_video_frame_record", alias));
    }

}
