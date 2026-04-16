package fun.turou.icvanalysis.controller;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.entity.VideoProcessRecord;
import fun.turou.icvanalysis.mapper.VideoFileRecordMapper;
import fun.turou.icvanalysis.mapper.VideoProcessRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/video")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class VideoProcessController {

    private final VideoFileRecordMapper videoFileMapper;
    private final VideoProcessRecordMapper processRecordMapper;

    @PostMapping("/{videoId}/process")
    public ResponseEntity<?> processVideo(
            @PathVariable Long videoId,
            @RequestParam(defaultValue = "70") Integer quality,
            @RequestParam(defaultValue = "1") Integer frameInterval,
            @RequestParam(required = false) Integer targetWidth,
            @RequestParam(required = false) Integer targetHeight) {

        try {
            VideoFileRecord video = videoFileMapper.selectOneById(videoId);
            if (video == null) {
                return ResponseEntity.notFound().build();
            }

            VideoProcessRecord existingRecord = processRecordMapper.selectOneByQuery(
                    QueryWrapper.create().eq("video_file_id", videoId).orderBy("created_at", false).limit(1)
            );

            if (existingRecord != null && existingRecord.getStatus().equals(VideoProcessRecord.ProcessStatus.PROCESSING.name())) {
                return ResponseEntity.ok(Map.of(
                        "success", false,
                        "message", "视频正在处理中",
                        "data", Map.of("processId", existingRecord.getId(), "status", existingRecord.getStatus())
                ));
            }

            VideoProcessRecord processRecord = VideoProcessRecord.create()
                    .setVideoFileId(videoId)
                    .setOriginalName(video.getOriginalName())
                    .setStoredName(video.getStoredName())
                    .setVideoPath(video.getFilePath())
                    .setCompressionQuality(quality)
                    .setTargetWidth(targetWidth)
                    .setTargetHeight(targetHeight)
                    .setStatus(VideoProcessRecord.ProcessStatus.PENDING.name())
                    .setCreatedAt(LocalDateTime.now());

            processRecordMapper.insert(processRecord);
            Long processId = processRecord.getId();

            new Thread(() -> executeVideoProcessor(processId, video, quality, frameInterval, targetWidth, targetHeight)).start();

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "视频处理已启动",
                    "data", Map.of("processId", processId, "videoId", videoId, "status", "PROCESSING")
            ));

        } catch (Exception e) {
            log.error("启动视频处理失败", e);
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private void executeVideoProcessor(
            Long processId, VideoFileRecord video, Integer quality, Integer frameInterval, Integer targetWidth, Integer targetHeight) {
        try {
            VideoProcessRecord record = processRecordMapper.selectOneById(processId);
            if (record == null) return;

            record.setStatus(VideoProcessRecord.ProcessStatus.PROCESSING.name());
            record.setUpdatedAt(LocalDateTime.now());
            processRecordMapper.update(record);

            String cameraId = extractCameraPosition(video.getOriginalName());
            log.info("从文件名提取摄像头位置: {} -> {}", video.getOriginalName(), cameraId);

            String pythonCmd = "python";
            // Make sure the script is available here, for example in the project root
            String scriptPath = "../video_processor.py"; 
            String videoPath = video.getFilePath();

            StringBuilder cmdBuilder = new StringBuilder();
            cmdBuilder.append(pythonCmd).append(" ")
                    .append(scriptPath).append(" ")
                    .append("\"").append(videoPath).append("\" ")
                    .append("-c \"").append(cameraId).append("\" ")
                    .append("-q ").append(quality).append(" ")
                    .append("-i ").append(frameInterval);

            if (targetWidth != null && targetHeight != null) {
                cmdBuilder.append(" -w ").append(targetWidth).append(" --height ").append(targetHeight);
            }

            String command = cmdBuilder.toString();
            log.info("执行视频处理命令: {}", command);

            ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c", command);
            pb.directory(new File("."));
            pb.redirectErrorStream(true);
            Process process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "GBK"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("[VideoProcessor] {}", line);
                }
            }

            int exitCode = process.waitFor();
            record = processRecordMapper.selectOneById(processId);
            if (exitCode == 0) {
                record.setStatus(VideoProcessRecord.ProcessStatus.COMPLETED.name());
                record.setCompletedAt(LocalDateTime.now());
            } else {
                record.setStatus(VideoProcessRecord.ProcessStatus.FAILED.name());
                record.setErrorMessage("Python processor exited with code: " + exitCode);
            }
            record.setUpdatedAt(LocalDateTime.now());
            processRecordMapper.update(record);

        } catch (Exception e) {
            log.error("视频处理执行异常", e);
            VideoProcessRecord record = processRecordMapper.selectOneById(processId);
            if (record != null) {
                record.setStatus(VideoProcessRecord.ProcessStatus.FAILED.name());
                record.setErrorMessage(e.getMessage());
                record.setUpdatedAt(LocalDateTime.now());
                processRecordMapper.update(record);
            }
        }
    }

    @GetMapping("/{videoId}/status")
    public ResponseEntity<?> getProcessStatus(@PathVariable Long videoId) {
        try {
            VideoProcessRecord record = processRecordMapper.selectOneByQuery(
                    QueryWrapper.create().eq("video_file_id", videoId).orderBy("created_at", false).limit(1)
            );
            if (record == null) {
                return ResponseEntity.ok(Map.of("success", true, "data", Map.of("videoId", videoId, "status", "NOT_PROCESSED")));
            }
            Map<String, Object> data = new HashMap<>();
            data.put("processId", record.getId());
            data.put("videoId", videoId);
            data.put("status", record.getStatus());
            data.put("originalName", record.getOriginalName());
            data.put("createdAt", record.getCreatedAt());
            data.put("updatedAt", record.getUpdatedAt());
            return ResponseEntity.ok(Map.of("success", true, "data", data));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/processes")
    public ResponseEntity<?> getProcessList(@RequestParam(required = false) String status) {
        try {
            QueryWrapper query = QueryWrapper.create().orderBy("created_at", false);
            if (status != null && !status.isEmpty()) {
                query.eq("status", status.toUpperCase());
            }
            List<VideoProcessRecord> records = processRecordMapper.selectListByQuery(query);
            return ResponseEntity.ok(Map.of("success", true, "data", records));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private String extractCameraPosition(String filename) {
        String[] cameraPositions = {"右前", "右后", "左前", "左后", "正前", "正后"};
        for (String position : cameraPositions) {
            if (filename.contains(position)) return position;
        }
        String nameWithoutExt = filename;
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex > 0) nameWithoutExt = filename.substring(0, lastDotIndex);
        String[] parts = nameWithoutExt.split("_");
        if (parts.length >= 2) return parts[1];
        return nameWithoutExt;
    }
}
