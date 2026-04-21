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
/**
 * 图片存储服务。
 * <p>
 * 当前支持文件系统存储，并预留 MinIO 扩展入口。
 */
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

    /**
     * 存储图片内容并返回可持久化的相对路径。
     *
     * @param cameraId 摄像头标识
     * @param imageBytes 图片字节数组
     * @param format 图片格式（如 jpg、png）
     * @return 存储后的相对路径
     */
    public String storeImage(String cameraId, byte[] imageBytes, String format) {
        if ("minio".equalsIgnoreCase(storageType)) {
            return storeToMinIO(cameraId, imageBytes, format);
        } else {
            return storeToFilesystem(cameraId, imageBytes, format);
        }
    }

    /**
     * 将图片写入本地文件系统。
     *
     * @param cameraId 摄像头标识
     * @param imageBytes 图片字节数组
     * @param format 图片格式
     * @return 图片相对路径
     */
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

    /**
     * MinIO 存储占位实现。
     *
     * @param cameraId 摄像头标识
     * @param imageBytes 图片字节数组
     * @param format 图片格式
     * @return 当前回退为文件系统存储后的相对路径
     */
    private String storeToMinIO(String cameraId, byte[] imageBytes, String format) {
        log.warn("MinIO 存储尚未实现，使用文件系统存储");
        return storeToFilesystem(cameraId, imageBytes, format);
    }

    /**
     * 将业务相对路径解析为本地绝对路径对象。
     *
     * @param relativePath 图片相对路径
     * @return 本地路径对象
     */
    public Path getImagePath(String relativePath) {
        return Paths.get(filesystemPath, relativePath);
    }

    /**
     * 将 main 变体路径转换为指定变体路径。
     * 例如: camera_id/main/2026/04/21/uuid.jpg → camera_id/thumbnail/2026/04/21/uuid.jpg
     */
    public Path getVariantImagePath(String relativePath, String variant) {
        String variantPath = relativePath.replaceFirst("/main/", "/" + variant + "/");
        return Paths.get(filesystemPath, variantPath);
    }

    /**
     * 删除指定图片。
     *
     * @param relativePath 图片相对路径
     * @return 删除成功返回 {@code true}，否则返回 {@code false}
     */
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
