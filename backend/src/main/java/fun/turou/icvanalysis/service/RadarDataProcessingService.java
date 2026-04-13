package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.radar.model.CanFrame;

/**
 * Service for processing incoming radar CAN frames in real-time.
 * Handles MQTT-received data and manual frame injection.
 */
public interface RadarDataProcessingService {

    /**
     * Process a single CAN frame: parse, store, and cache.
     */
    void processFrame(CanFrame frame, String sessionId, int sensorId);

    /**
     * Process a batch of CAN frames (e.g., from file import).
     */
    void processFrameBatch(java.util.List<CanFrame> frames, String sessionId, int sensorId);
}
