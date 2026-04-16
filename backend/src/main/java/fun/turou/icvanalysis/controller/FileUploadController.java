package fun.turou.icvanalysis.controller;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.mapper.VideoFileRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class FileUploadController {

    private final VideoFileRecordMapper fileRecordMapper;

    @Value("${storage.filesystem.videos:./uploads/videos}")
    private String uploadPath;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description) {

        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(createErrorResponse("请选择要上传的文件"));
            }

            String contentType = file.getContentType();
            if (contentType == null || !contentType.startsWith("video/")) {
                return ResponseEntity.badRequest().body(createErrorResponse("只能上传视频文件"));
            }

            String originalFilename = file.getOriginalFilename();
            String fileExtension = getFileExtension(originalFilename);
            String newFilename = UUID.randomUUID().toString() + fileExtension;

            String datePath = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            Path targetDir = Paths.get(uploadPath, datePath);

            if (!Files.exists(targetDir)) {
                Files.createDirectories(targetDir);
            }

            Path targetPath = targetDir.resolve(newFilename);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            VideoFileRecord record = VideoFileRecord.create()
                    .setOriginalName(originalFilename)
                    .setStoredName(newFilename)
                    .setFilePath(targetPath.toString().replace("\\", "/"))
                    .setFileSize(file.getSize())
                    .setFileType(contentType)
                    .setDescription(description)
                    .setUploadTime(LocalDateTime.now());

            fileRecordMapper.insert(record);

            log.info("文件上传成功: id={}, name={}, size={}MB", record.getId(), originalFilename, file.getSize() / 1024 / 1024);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "上传成功");
            response.put("data", Map.of(
                    "id", record.getId(),
                    "fileName", originalFilename,
                    "fileSize", file.getSize(),
                    "uploadTime", record.getUploadTime()
            ));

            return ResponseEntity.ok(response);

        } catch (IOException e) {
            log.error("文件上传失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("文件保存失败: " + e.getMessage()));
        } catch (Exception e) {
            log.error("上传处理异常", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("上传失败: " + e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getFileList(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        try {
            QueryWrapper query = QueryWrapper.create().orderBy("upload_time", false);
            List<VideoFileRecord> files = fileRecordMapper.selectListByQuery(query);

            List<Map<String, Object>> fileList = files.stream().map(this::convertToMap).toList();

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "data", fileList,
                    "total", files.size()
            ));
        } catch (Exception e) {
            log.error("获取文件列表失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("获取列表失败: " + e.getMessage()));
        }
    }

    @GetMapping("/stats")
    public ResponseEntity<?> getFileStats() {
        try {
            long totalFiles = fileRecordMapper.selectCountByQuery(QueryWrapper.create());
            // Simple stats implementation for now
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "data", Map.of("totalFiles", totalFiles)
            ));
        } catch (Exception e) {
            log.error("获取统计信息失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("获取统计失败: " + e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getFileInfo(@PathVariable Long id) {
        try {
            VideoFileRecord record = fileRecordMapper.selectOneById(id);
            if (record == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(createErrorResponse("文件不存在"));
            }
            return ResponseEntity.ok(Map.of("success", true, "data", convertToMap(record)));
        } catch (Exception e) {
            log.error("获取文件信息失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("获取信息失败: " + e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteFile(@PathVariable Long id) {
        try {
            VideoFileRecord record = fileRecordMapper.selectOneById(id);
            if (record == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(createErrorResponse("文件不存在"));
            }
            try {
                Files.deleteIfExists(Paths.get(record.getFilePath()));
            } catch (IOException e) {
                log.warn("删除物理文件失败: {}", record.getFilePath());
            }
            fileRecordMapper.deleteById(id);
            return ResponseEntity.ok(Map.of("success", true, "message", "删除成功"));
        } catch (Exception e) {
            log.error("删除文件失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("删除失败: " + e.getMessage()));
        }
    }

    private Map<String, Object> createErrorResponse(String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", message);
        return response;
    }

    private String getFileExtension(String filename) {
        if (filename == null || filename.lastIndexOf(".") == -1) {
            return "";
        }
        return filename.substring(filename.lastIndexOf("."));
    }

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
