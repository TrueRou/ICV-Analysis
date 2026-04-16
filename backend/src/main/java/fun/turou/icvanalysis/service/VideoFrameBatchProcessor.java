package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.VideoFrameRecord;
import fun.turou.icvanalysis.mapper.VideoFrameRecordMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 视频帧批量处理器
 * 使用生产者-消费者模式，批量写入数据库以提高性能
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VideoFrameBatchProcessor {

    private final VideoFrameRecordMapper videoFrameRepository;
    private final ImageStorageService imageStorageService;

    @Value("${video.frame.batch.size:100}")
    private int batchSize;

    @Value("${video.frame.batch.timeoutMs:1000}")
    private long batchTimeoutMs;

    @Value("${video.frame.batch.queueSize:1000}")
    private int queueSize;

    @Value("${video.frame.batch.consumerThreads:4}")
    private int consumerThreads;

    // 帧数据队列
    private BlockingQueue<FrameData> frameQueue;
    // 消费者线程池
    private ExecutorService consumerExecutor;
    // 运行状态
    private volatile boolean running = false;

    // 统计信息
    private final AtomicInteger totalProcessed = new AtomicInteger(0);
    private final AtomicInteger totalBatches = new AtomicInteger(0);
    private final AtomicLong totalQueueTime = new AtomicLong(0);

    /**
     * 帧数据内部类
     */
    public record FrameData(
            String cameraId,
            Long frameNumber,
            Double timestamp,
            LocalDateTime datetime,
            String imageFormat,
            Integer width,
            Integer height,
            byte[] imageBytes,
            String sourceTopic,
            long enqueueTime
    ) {}

    @PostConstruct
    public void init() {
        frameQueue = new LinkedBlockingQueue<>(queueSize);
        consumerExecutor = Executors.newFixedThreadPool(consumerThreads);
        running = true;

        // 启动消费者线程
        for (int i = 0; i < consumerThreads; i++) {
            consumerExecutor.submit(new BatchConsumer(i));
        }

        log.info("视频帧批量处理器已启动: batchSize={}, timeoutMs={}, queueSize={}, threads={}",
                batchSize, batchTimeoutMs, queueSize, consumerThreads);
    }

    @PreDestroy
    public void shutdown() {
        log.info("正在关闭视频帧批量处理器...");
        running = false;

        // 等待队列中的数据处理完成
        while (!frameQueue.isEmpty()) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        consumerExecutor.shutdown();
        try {
            if (!consumerExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                consumerExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            consumerExecutor.shutdownNow();
        }

        log.info("视频帧批量处理器已关闭. 总计处理: {} 帧, {} 批次, 平均队列等待: {} ms",
                totalProcessed.get(), totalBatches.get(),
                totalBatches.get() > 0 ? totalQueueTime.get() / totalBatches.get() : 0);
    }

    /**
     * 提交帧数据到队列
     */
    public boolean submit(FrameData frameData) {
        if (!running) {
            log.warn("处理器已关闭，无法提交帧数据");
            return false;
        }

        try {
            // 使用 offer 避免阻塞，队列满时丢弃最旧数据
            if (!frameQueue.offer(frameData, 100, TimeUnit.MILLISECONDS)) {
                log.warn("帧队列已满，丢弃帧: camera={}, frame={}",
                        frameData.cameraId(), frameData.frameNumber());
                return false;
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /**
     * 批量消费者线程
     */
    private class BatchConsumer implements Runnable {
        private final int consumerId;
        private final List<FrameData> buffer = new ArrayList<>(batchSize);
        private long lastFlushTime = System.currentTimeMillis();

        public BatchConsumer(int id) {
            this.consumerId = id;
        }

        @Override
        public void run() {
            log.info("批量消费者 {} 已启动", consumerId);

            while (running || !frameQueue.isEmpty()) {
                try {
                    // 尝试从队列获取数据
                    FrameData frame = frameQueue.poll(100, TimeUnit.MILLISECONDS);

                    if (frame != null) {
                        buffer.add(frame);
                    }

                    // 检查是否需要刷新缓冲区
                    long now = System.currentTimeMillis();
                    boolean shouldFlush = buffer.size() >= batchSize ||
                            (!buffer.isEmpty() && now - lastFlushTime > batchTimeoutMs);

                    if (shouldFlush) {
                        flushBuffer();
                        lastFlushTime = now;
                    }

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("消费者 {} 处理异常: {}", consumerId, e.getMessage(), e);
                }
            }

            // 最后刷新剩余数据
            if (!buffer.isEmpty()) {
                flushBuffer();
            }

            log.info("批量消费者 {} 已停止", consumerId);
        }

        /**
         * 刷新缓冲区，批量写入
         */
        private void flushBuffer() {
            if (buffer.isEmpty()) return;

            List<FrameData> batch = new ArrayList<>(buffer);
            buffer.clear();

            try {
                long startTime = System.currentTimeMillis();
                processBatch(batch);
                long duration = System.currentTimeMillis() - startTime;

                totalProcessed.addAndGet(batch.size());
                totalBatches.incrementAndGet();

                if (duration > 500) {
                    log.warn("批次处理较慢: {} 帧, {} ms", batch.size(), duration);
                }

            } catch (Exception e) {
                log.error("批量处理失败: {}", e.getMessage(), e);
            }
        }

        /**
         * 处理一批数据
         */
        private void processBatch(List<FrameData> batch) {
            List<VideoFrameRecord> records = new ArrayList<>(batch.size());
            LocalDateTime now = LocalDateTime.now();

            for (FrameData frame : batch) {
                try {
                    // 保存图片到文件系统
                    String imagePath = imageStorageService.storeImage(
                            frame.cameraId(),
                            frame.imageBytes(),
                            frame.imageFormat()
                    );

                    // 创建记录
                    VideoFrameRecord record = VideoFrameRecord.create()
                            .setCameraId(frame.cameraId())
                            .setFrameNumber(frame.frameNumber())
                            .setTimestamp(frame.timestamp() != null ? (long)(frame.timestamp() * 1000) : System.currentTimeMillis())
                            .setDatetime(frame.datetime() != null ? frame.datetime() : now)
                            .setImageFormat(frame.imageFormat())
                            .setWidth(frame.width())
                            .setHeight(frame.height())
                            .setImagePath(imagePath)
                            .setSourceTopic(frame.sourceTopic())
                            .setImageSize((long) frame.imageBytes().length)
                            .setCreatedAt(now);

                    records.add(record);

                    // 统计队列等待时间
                    totalQueueTime.addAndGet(System.currentTimeMillis() - frame.enqueueTime());

                } catch (Exception e) {
                    log.error("处理帧失败: camera={}, frame={}, error={}",
                            frame.cameraId(), frame.frameNumber(), e.getMessage());
                }
            }

            // 批量插入数据库
            if (!records.isEmpty()) {
                batchInsert(records);
            }
        }

        /**
         * 批量插入数据库 - 使用真正的批量 SQL 插入
         */
        private void batchInsert(List<VideoFrameRecord> records) {
            if (records.isEmpty()) return;

            try {
                // 使用 MyBatis-Flex 的 insertBatch 方法，真正的批量插入
                // 默认每 1000 条分一批，可通过参数调整
                int batchCount = videoFrameRepository.insertBatch(records);

                totalBatches.incrementAndGet();
                log.debug("批量插入完成: {} 条记录, 分 {} 批执行", records.size(), batchCount);
            } catch (Exception e) {
                log.error("批量插入失败: {}, 尝试逐条插入...", e.getMessage());
                // 批量失败时回退到逐条插入，避免全部丢失
                int successCount = 0;
                for (VideoFrameRecord record : records) {
                    try {
                        videoFrameRepository.insert(record);
                        successCount++;
                    } catch (Exception ex) {
                        log.error("单条插入失败: camera={}, frame={}, error={}",
                                record.getCameraId(), record.getFrameNumber(), ex.getMessage());
                    }
                }
                log.warn("逐条插入完成: {}/{} 条成功", successCount, records.size());
            }
        }
    }

    /**
     * 获取统计信息
     */
    public String getStats() {
        return String.format(
                "Queue: %d/%d, Processed: %d, Batches: %d, AvgQueueTime: %d ms",
                frameQueue.size(), queueSize,
                totalProcessed.get(), totalBatches.get(),
                totalBatches.get() > 0 ? totalQueueTime.get() / totalBatches.get() : 0
        );
    }
}
