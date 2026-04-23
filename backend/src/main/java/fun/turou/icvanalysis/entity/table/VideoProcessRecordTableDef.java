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
public class VideoProcessRecordTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final VideoProcessRecordTableDef VIDEO_PROCESS_RECORD = new VideoProcessRecordTableDef();

    
    public final QueryColumn ID = new QueryColumn(this, "id");

    
    public final QueryColumn FPS = new QueryColumn(this, "fps");

    
    public final QueryColumn STATUS = new QueryColumn(this, "status");

    
    public final QueryColumn BITRATE = new QueryColumn(this, "bitrate");

    
    public final QueryColumn CODEC_NAME = new QueryColumn(this, "codec_name");

    
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    
    public final QueryColumn FILE_MTIME = new QueryColumn(this, "file_mtime");

    
    public final QueryColumn UPDATED_AT = new QueryColumn(this, "updated_at");

    
    public final QueryColumn VIDEO_PATH = new QueryColumn(this, "video_path");

    
    public final QueryColumn FRAME_COUNT = new QueryColumn(this, "frame_count");

    
    public final QueryColumn STORED_NAME = new QueryColumn(this, "stored_name");

    
    public final QueryColumn VIDEO_WIDTH = new QueryColumn(this, "video_width");

    
    public final QueryColumn COMPLETED_AT = new QueryColumn(this, "completed_at");

    
    public final QueryColumn TARGET_WIDTH = new QueryColumn(this, "target_width");

    
    public final QueryColumn VIDEO_FILE_ID = new QueryColumn(this, "video_file_id");

    
    public final QueryColumn VIDEO_HEIGHT = new QueryColumn(this, "video_height");

    
    public final QueryColumn ERROR_MESSAGE = new QueryColumn(this, "error_message");

    
    public final QueryColumn ORIGINAL_NAME = new QueryColumn(this, "original_name");

    
    public final QueryColumn TARGET_HEIGHT = new QueryColumn(this, "target_height");

    
    public final QueryColumn FRAME_INTERVAL = new QueryColumn(this, "frame_interval");

    
    public final QueryColumn EXTRACTED_COUNT = new QueryColumn(this, "extracted_count");

    
    public final QueryColumn DURATION_SECONDS = new QueryColumn(this, "duration_seconds");

    
    public final QueryColumn OUTPUT_DIRECTORY = new QueryColumn(this, "output_directory");

    
    public final QueryColumn COMPRESSION_QUALITY = new QueryColumn(this, "compression_quality");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, VIDEO_FILE_ID, ORIGINAL_NAME, STORED_NAME, VIDEO_PATH, FRAME_COUNT, EXTRACTED_COUNT, FPS, DURATION_SECONDS, VIDEO_WIDTH, VIDEO_HEIGHT, CODEC_NAME, BITRATE, OUTPUT_DIRECTORY, COMPRESSION_QUALITY, TARGET_WIDTH, TARGET_HEIGHT, STATUS, ERROR_MESSAGE, CREATED_AT, UPDATED_AT, COMPLETED_AT, FRAME_INTERVAL, FILE_MTIME};

    public VideoProcessRecordTableDef() {
        super("", "tbl_video_process_record");
    }

    private VideoProcessRecordTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public VideoProcessRecordTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new VideoProcessRecordTableDef("", "tbl_video_process_record", alias));
    }

}
