package fun.turou.icvanalysis.controller;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
import fun.turou.icvanalysis.mapper.VideoFrameRecordMapper;
import fun.turou.icvanalysis.service.ImageStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/video")
@RequiredArgsConstructor
/**
 * 视频处理流程控制器。
 * <p>
 * 负责视频处理任务管理，以及视频帧查询与资源访问。
 */
public class VideoController {

    private final VideoFrameRecordMapper videoFrameMapper;
    private final ImageStorageService imageStorageService;

    /**
     * 获取所有已有帧数据的摄像头标识列表。
     *
     * @return 去重后的 cameraId 列表
     */
    @GetMapping("/frames/cameras")
    public ResponseEntity<List<String>> listCameraIds() {
        List<String> cameraIds = videoFrameMapper.selectListByQuery(QueryWrapper.create())
                .stream()
                .map(VideoFrameRecord::getCameraId)
                .distinct()
                .toList();
        return ResponseEntity.ok(cameraIds);
    }

    /**
     * 按摄像头与时间范围查询回放帧列表。
     *
     * @param cameraId 摄像头标识
     * @param startTime 查询起始时间（ISO-8601）
     * @param endTime 查询结束时间（ISO-8601）
     * @return 按时间升序返回的视频帧记录列表
     */
    @GetMapping("/frames/{cameraId}/playback")
    public ResponseEntity<List<VideoFrameRecord>> getPlayback(
            @PathVariable String cameraId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {

        long start = startTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long end = endTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

        List<VideoFrameRecord> frames = videoFrameMapper.selectListByQuery(
                QueryWrapper.create().eq("camera_id", cameraId)
                        .between("timestamp", start, end)
                        .orderBy("timestamp", true)
        );
        return ResponseEntity.ok(frames);
    }

    /**
     * 根据相对路径读取并返回图片资源。
     *
     * @param relativePath 图片相对路径
     * @return 图片存在时返回内联资源响应，不存在时返回 404
     */
    @GetMapping("/frames/image/{relativePath:.+}")
    public ResponseEntity<Resource> getImage(@PathVariable String relativePath) {
        Path imagePath = imageStorageService.getImagePath(relativePath);

        if (!imagePath.toFile().exists()) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = new FileSystemResource(imagePath.toFile());

        String contentType = relativePath.endsWith(".png") ? MediaType.IMAGE_PNG_VALUE : MediaType.IMAGE_JPEG_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + imagePath.getFileName() + "\"")
                .body(resource);
    }

    /**
     * 统计指定摄像头帧数量。
     * <p>
     * 当提供起止时间时统计时间窗口内的帧数量；否则统计该摄像头全部帧数量。
     *
     * @param cameraId 摄像头标识
     * @param startTime 起始时间（可选）
     * @param endTime 结束时间（可选）
     * @return 包含摄像头标识与计数结果的响应体
     */
    @GetMapping("/frames/{cameraId}/count")
    public ResponseEntity<Map<String, Object>> countFrames(
            @PathVariable String cameraId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {

        long count;
        if (startTime != null && endTime != null) {
            long start = startTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            long end = endTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            count = videoFrameMapper.selectCountByQuery(
                    QueryWrapper.create().eq("camera_id", cameraId).between("timestamp", start, end)
            );
        } else {
            count = videoFrameMapper.selectCountByQuery(QueryWrapper.create().eq("camera_id", cameraId));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("cameraId", cameraId);
        result.put("count", count);
        return ResponseEntity.ok(result);
    }

    /**
     * 删除单条视频帧记录及其对应图片文件。
     *
     * @param id 视频帧记录主键
     * @return 删除成功返回 200，不存在返回 404
     */
    @DeleteMapping("/frames/{id}")
    public ResponseEntity<Void> deleteFrame(@PathVariable Long id) {
        VideoFrameRecord record = videoFrameMapper.selectOneById(id);
        if (record != null) {
            imageStorageService.deleteImage(record.getImagePath());
            videoFrameMapper.deleteById(id);
            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }

}
