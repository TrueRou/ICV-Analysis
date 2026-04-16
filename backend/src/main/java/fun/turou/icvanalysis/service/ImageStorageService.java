package fun.turou.icvanalysis.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
public class ImageStorageService {

    @Value("${storage.type:filesystem}")
    private String storageType;

    @Value("${storage.filesystem.path:./uploads/images}")
    private String filesystemPath;

    @Value("${storage.minio.endpoint:}")
    private String minioEndpoint;

    @Value("${storage.minio.bucket:video-frames}")
    private String minioBucket;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    public String storeImage(String cameraId, byte[] imageBytes, String format) {
        if ("minio".equalsIgnoreCase(storageType)) {
            return storeToMinIO(cameraId, imageBytes, format);
        } else {
            return storeToFilesystem(cameraId, imageBytes, format);
        }
    }

    private String storeToFilesystem(String cameraId, byte[] imageBytes, String format) {
        try {
            String datePath = LocalDate.now().format(DATE_FORMATTER);
            String filename = UUID.randomUUID().toString() + "." + format.toLowerCase();
            
            Path directory = Paths.get(filesystemPath, cameraId, datePath);
            Path filePath = directory.resolve(filename);
            
            Files.createDirectories(directory);
            Files.write(filePath, imageBytes);
            
            String relativePath = Paths.get(cameraId, datePath, filename).toString().replace("\\", "/");
            log.debug("图片已保存到文件系统: {}", filePath);
            
            return relativePath;
            
        } catch (IOException e) {
            log.error("保存图片到文件系统失败: {}", e.getMessage(), e);
            throw new RuntimeException("保存图片失败", e);
        }
    }

    private String storeToMinIO(String cameraId, byte[] imageBytes, String format) {
        log.warn("MinIO 存储尚未实现，使用文件系统存储");
        return storeToFilesystem(cameraId, imageBytes, format);
    }

    public Path getImagePath(String relativePath) {
        return Paths.get(filesystemPath, relativePath);
    }

    public boolean deleteImage(String relativePath) {
        if ("minio".equalsIgnoreCase(storageType)) {
            return false;
        } else {
            try {
                Path path = getImagePath(relativePath);
                return Files.deleteIfExists(path);
            } catch (IOException e) {
                log.error("删除图片失败: {}", e.getMessage(), e);
                return false;
            }
        }
    }
}
