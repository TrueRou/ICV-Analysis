package fun.turou.icvanalysis.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
import fun.turou.icvanalysis.mapper.VideoFrameRecordMapper;
import fun.turou.icvanalysis.payload.VideoFrameMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 视频帧服务
 * 使用批量处理器异步处理帧数据
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VideoFrameService {

    private final VideoFrameBatchProcessor batchProcessor;
    private final ObjectMapper objectMapper;

    /**
     * 处理视频帧消息 - 异步批量处理
     */
    public void processFrameMessage(String payload, String sourceTopic) {
        try {
            VideoFrameMessage message = objectMapper.readValue(payload, VideoFrameMessage.class);
            log.debug("收到视频帧消息: camera={}, frame={}, topic={}",
                    message.getCameraId(), message.getFrameNumber(), sourceTopic);

            byte[] imageBytes = message.getImageBytes();
            if (imageBytes == null || imageBytes.length == 0) {
                log.error("图片数据为空: camera={}, frame={}",
                        message.getCameraId(), message.getFrameNumber());
                return;
            }

            // 创建帧数据并提交到批量处理器
            VideoFrameBatchProcessor.FrameData frameData = new VideoFrameBatchProcessor.FrameData(
                    message.getCameraId(),
                    message.getFrameNumber(),
                    message.getTimestamp(),
                    message.getDatetime(),
                    message.getImageFormat(),
                    message.getWidth(),
                    message.getHeight(),
                    imageBytes,
                    sourceTopic,
                    System.currentTimeMillis()
            );

            boolean submitted = batchProcessor.submit(frameData);
            if (!submitted) {
                log.warn("帧数据提交失败，队列已满: camera={}, frame={}",
                        message.getCameraId(), message.getFrameNumber());
            } else {
                log.debug("帧数据已提交到批量处理器: camera={}, frame={}",
                        message.getCameraId(), message.getFrameNumber());
            }

        } catch (Exception e) {
            log.error("处理视频帧消息失败: {}", e.getMessage(), e);
            throw new RuntimeException("处理视频帧失败", e);
        }
    }

    /**
     * 获取处理器统计信息
     */
    public String getProcessorStats() {
        return batchProcessor.getStats();
    }
}
