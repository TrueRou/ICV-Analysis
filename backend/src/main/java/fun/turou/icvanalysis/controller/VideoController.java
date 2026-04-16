package fun.turou.icvanalysis.controller;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
import fun.turou.icvanalysis.entity.VideoProcessRecord;
import fun.turou.icvanalysis.mapper.VideoFileRecordMapper;
import fun.turou.icvanalysis.mapper.VideoFrameRecordMapper;
import fun.turou.icvanalysis.mapper.VideoProcessRecordMapper;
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

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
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

    private final VideoFileRecordMapper videoFileMapper;
    private final VideoFrameRecordMapper videoFrameMapper;
    private final VideoProcessRecordMapper processRecordMapper;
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

    /**
     * 启动指定视频文件的处理流程。
     * <p>
     * 若存在同视频且状态为 PROCESSING 的最新任务，则返回该任务信息并拒绝重复启动。
     *
     * @param videoId 视频文件主键
     * @param quality 压缩质量，默认 70
     * @param frameInterval 抽帧间隔，默认 1
     * @param targetWidth 目标宽度（可选）
     * @param targetHeight 目标高度（可选）
     * @return 启动结果与任务标识信息
     */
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

    /**
     * 在后台线程中执行 Python 视频处理脚本，并持久化处理状态。
     *
     * @param processId 处理任务主键
     * @param video 视频文件记录
     * @param quality 压缩质量
     * @param frameInterval 抽帧间隔
     * @param targetWidth 目标宽度
     * @param targetHeight 目标高度
     */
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

    /**
     * 查询指定视频最近一次处理任务状态。
     *
     * @param videoId 视频文件主键
     * @return 最近一次任务状态；若无记录则返回 NOT_PROCESSED
     */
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

    /**
     * 获取视频处理任务列表。
     *
     * @param status 任务状态过滤条件（可选，忽略大小写）
     * @return 处理任务列表
     */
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

    /**
     * 从文件名中提取摄像头方位标识。
     * <p>
     * 优先匹配预定义中文方位关键词；若未匹配则尝试按下划线分段提取。
     *
     * @param filename 原始文件名
     * @return 摄像头方位或回退后的推断值
     */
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
