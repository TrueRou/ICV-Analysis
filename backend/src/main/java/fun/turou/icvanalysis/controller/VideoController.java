package fun.turou.icvanalysis.controller;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.mapper.VideoFileRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 视频文件查询控制器。
 *
 * <p>提供已上传视频文件列表的查询接口。</p>
 */
@Slf4j
@RestController
@RequestMapping("/video")
@RequiredArgsConstructor
public class VideoController {

    private final VideoFileRecordMapper videoFileMapper;

    /**
     * 获取已上传的视频文件列表。
     */
    @GetMapping("/files")
    public ResponseEntity<?> getFileList() {
        try {
            QueryWrapper query = QueryWrapper.create().orderBy("upload_time", false);
            List<VideoFileRecord> files = videoFileMapper.selectListByQuery(query);
            List<Map<String, Object>> fileList = files.stream().map(this::convertToMap).toList();
            return ResponseEntity.ok(Map.of("success", true, "data", fileList, "total", files.size()));
        } catch (Exception e) {
            log.error("获取文件列表失败", e);
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    /**
     * 将视频文件记录转换为前端使用的键值结构。
     *
     * @param record 视频文件记录
     * @return 映射后的文件信息
     */
    private Map<String, Object> convertToMap(VideoFileRecord record) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", record.getId());
        map.put("fileName", record.getOriginalName());
        map.put("storedName", record.getStoredName());
        map.put("fileSize", record.getFileSize());
        map.put("fileType", record.getFileType());
        map.put("description", record.getDescription());
        map.put("uploadTime", record.getUploadTime().toString());
        map.put("duration", record.getDuration());
        map.put("resolution", record.getResolution());
        return map;
    }
}
