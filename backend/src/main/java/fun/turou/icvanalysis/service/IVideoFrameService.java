package fun.turou.icvanalysis.service;

import org.springframework.messaging.MessageHandler;

/**
 * 视频帧服务接口
 * <p>
 * 负责消费视频帧消息并提供处理器运行统计。
 */
public interface IVideoFrameService extends MessageHandler {

    /**
     * 处理视频帧消息 - 异步批量处理
     *
     * @param payload 消息载荷（JSON）
     * @param sourceTopic MQTT 源主题
     */
    void processFrameMessage(String payload, String sourceTopic);

    /**
     * 获取处理器统计信息
     *
     * @return 处理器状态摘要字符串
     */
    String getProcessorStats();
}