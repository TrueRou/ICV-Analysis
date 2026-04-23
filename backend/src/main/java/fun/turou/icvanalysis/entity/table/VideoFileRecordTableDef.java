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
public class VideoFileRecordTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final VideoFileRecordTableDef VIDEO_FILE_RECORD = new VideoFileRecordTableDef();

    
    public final QueryColumn ID = new QueryColumn(this, "id");

    
    public final QueryColumn DURATION = new QueryColumn(this, "duration");

    
    public final QueryColumn FILE_PATH = new QueryColumn(this, "file_path");

    
    public final QueryColumn FILE_SIZE = new QueryColumn(this, "file_size");

    
    public final QueryColumn FILE_TYPE = new QueryColumn(this, "file_type");

    
    public final QueryColumn RESOLUTION = new QueryColumn(this, "resolution");

    
    public final QueryColumn STORED_NAME = new QueryColumn(this, "stored_name");

    
    public final QueryColumn UPLOAD_TIME = new QueryColumn(this, "upload_time");

    
    public final QueryColumn DESCRIPTION = new QueryColumn(this, "description");

    
    public final QueryColumn ORIGINAL_NAME = new QueryColumn(this, "original_name");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, ORIGINAL_NAME, STORED_NAME, FILE_PATH, FILE_SIZE, FILE_TYPE, DESCRIPTION, DURATION, RESOLUTION, UPLOAD_TIME};

    public VideoFileRecordTableDef() {
        super("", "tbl_video_file_record");
    }

    private VideoFileRecordTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public VideoFileRecordTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new VideoFileRecordTableDef("", "tbl_video_file_record", alias));
    }

}
