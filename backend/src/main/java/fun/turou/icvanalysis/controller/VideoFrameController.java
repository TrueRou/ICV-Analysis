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
@RequestMapping("/api/v1/frames")
@RequiredArgsConstructor
public class VideoFrameController {

    private final VideoFrameRecordMapper videoFrameMapper;
    private final ImageStorageService imageStorageService;

    @GetMapping("/{cameraId}/playback")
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

    @GetMapping("/image/{relativePath:.+}")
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

    @GetMapping("/{cameraId}/count")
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

    @DeleteMapping("/{id}")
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
