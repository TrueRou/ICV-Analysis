package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.RadarCluster;
import fun.turou.icvanalysis.entity.RadarObject;
import fun.turou.icvanalysis.entity.RadarState;
import fun.turou.icvanalysis.mapper.RadarClusterMapper;
import fun.turou.icvanalysis.mapper.RadarObjectMapper;
import fun.turou.icvanalysis.mapper.RadarStateMapper;
import fun.turou.icvanalysis.radar.CanFrameParser;
import fun.turou.icvanalysis.radar.model.*;
import fun.turou.icvanalysis.service.RadarDataProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class RadarDataProcessingServiceImpl implements RadarDataProcessingService {

    private final CanFrameParser canFrameParser;
    private final RadarObjectMapper radarObjectMapper;
    private final RadarClusterMapper radarClusterMapper;
    private final RadarStateMapper radarStateMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    private static final String REDIS_KEY_LATEST_OBJECTS = "radar:latest:objects:";
    private static final String REDIS_KEY_LATEST_CLUSTERS = "radar:latest:clusters:";
    private static final String REDIS_KEY_LATEST_STATE = "radar:latest:state:";
    private static final long CACHE_TTL_SECONDS = 30;

    // Per-session parsing state tracking (thread-safe)
    private final Map<String, Integer> currentMeasCounter = new ConcurrentHashMap<>();
    private final Map<String, ClusterStatusData> currentClusterStatus = new ConcurrentHashMap<>();
    private final Map<String, ObjectStatusData> currentObjectStatus = new ConcurrentHashMap<>();

    @Override
    public void processFrame(CanFrame frame, String sessionId, int sensorId) {
        int baseId = canFrameParser.getBaseId(frame.getCanId(), sensorId);
        LocalDateTime timestamp = Instant.ofEpochMilli(frame.getTimestampMs())
                .atZone(ZoneId.systemDefault()).toLocalDateTime();

        switch (baseId) {
            case CanFrameParser.MSG_RADAR_STATE -> processRadarState(frame, sessionId, timestamp);
            case CanFrameParser.MSG_CLUSTER_STATUS -> processClusterStatus(frame, sessionId);
            case CanFrameParser.MSG_CLUSTER_GENERAL -> processClusterGeneral(frame, sessionId, timestamp);
            case CanFrameParser.MSG_CLUSTER_QUALITY -> processClusterQuality(frame, sessionId);
            case CanFrameParser.MSG_OBJ_STATUS -> processObjectStatus(frame, sessionId);
            case CanFrameParser.MSG_OBJ_GENERAL -> processObjectGeneral(frame, sessionId, timestamp);
            case CanFrameParser.MSG_OBJ_QUALITY -> processObjectQuality(frame, sessionId);
            case CanFrameParser.MSG_OBJ_EXTENDED -> processObjectExtended(frame, sessionId);
            default -> log.trace("Unhandled message type: 0x{}", Integer.toHexString(baseId));
        }
    }

    @Override
    public void processFrameBatch(List<CanFrame> frames, String sessionId, int sensorId) {
        for (CanFrame frame : frames) {
            processFrame(frame, sessionId, sensorId);
        }
    }

    private void processRadarState(CanFrame frame, String sessionId, LocalDateTime timestamp) {
        canFrameParser.parseRadarState(frame).ifPresent(data -> {
            RadarState state = RadarState.builder()
                    .sessionId(sessionId)
                    .timestamp(timestamp)
                    .sensorId(data.getSensorId())
                    .maxDistanceCfg(data.getMaxDistanceCfg())
                    .radarPowerCfg(data.getRadarPowerCfg())
                    .outputTypeCfg(data.getOutputTypeCfg())
                    .sortIndex(data.getSortIndex())
                    .ctrlRelayCfg(data.getCtrlRelayCfg())
                    .sendQualityCfg(data.getSendQualityCfg())
                    .sendExtInfoCfg(data.getSendExtInfoCfg())
                    .motionRxState(data.getMotionRxState())
                    .rcsThreshold(data.getRcsThreshold())
                    .nvmReadStatus(data.getNvmReadStatus())
                    .nvmWriteStatus(data.getNvmWriteStatus())
                    .voltageError(data.getVoltageError())
                    .temporaryError(data.getTemporaryError())
                    .temperatureError(data.getTemperatureError())
                    .interference(data.getInterference())
                    .persistentError(data.getPersistentError())
                    .createdAt(LocalDateTime.now())
                    .build();
            radarStateMapper.insert(state);

            try {
                redisTemplate.opsForValue().set(
                        REDIS_KEY_LATEST_STATE + sessionId, data, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.trace("Redis cache update failed for RadarState: {}", e.getMessage());
            }
        });
    }

    private void processClusterStatus(CanFrame frame, String sessionId) {
        canFrameParser.parseClusterStatus(frame).ifPresent(data -> {
            currentClusterStatus.put(sessionId, data);
            currentMeasCounter.put(sessionId, data.getMeasCounter());
        });
    }

    private void processClusterGeneral(CanFrame frame, String sessionId, LocalDateTime timestamp) {
        canFrameParser.parseClusterGeneral(frame).ifPresent(data -> {
            ClusterStatusData status = currentClusterStatus.get(sessionId);
            Integer measCounter = currentMeasCounter.getOrDefault(sessionId, 0);

            RadarCluster cluster = RadarCluster.builder()
                    .sessionId(sessionId)
                    .timestamp(timestamp)
                    .measCounter(measCounter)
                    .clusterId(data.getClusterId())
                    .nofClustersNear(status != null ? status.getNofClustersNear() : null)
                    .nofClustersFar(status != null ? status.getNofClustersFar() : null)
                    .distLong(data.getDistLong())
                    .distLat(data.getDistLat())
                    .vrelLong(data.getVrelLong())
                    .vrelLat(data.getVrelLat())
                    .rcs(data.getRcs())
                    .dynProp(data.getDynProp())
                    .createdAt(LocalDateTime.now())
                    .build();
            radarClusterMapper.insert(cluster);

            try {
                String cacheKey = REDIS_KEY_LATEST_CLUSTERS + sessionId + ":" + data.getClusterId();
                redisTemplate.opsForValue().set(cacheKey, data, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.trace("Redis cache update failed: {}", e.getMessage());
            }
        });
    }

    private void processClusterQuality(CanFrame frame, String sessionId) {
        // Quality data is linked to cluster by cluster_id within same measurement cycle
        // In a production system, this would update the existing cluster record
        canFrameParser.parseClusterQuality(frame).ifPresent(data ->
                log.trace("Cluster quality data received: cluster_id={}", data.getClusterId()));
    }

    private void processObjectStatus(CanFrame frame, String sessionId) {
        canFrameParser.parseObjectStatus(frame).ifPresent(data -> {
            currentObjectStatus.put(sessionId, data);
            currentMeasCounter.put(sessionId, data.getMeasCounter());
        });
    }

    private void processObjectGeneral(CanFrame frame, String sessionId, LocalDateTime timestamp) {
        canFrameParser.parseObjectGeneral(frame).ifPresent(data -> {
            ObjectStatusData status = currentObjectStatus.get(sessionId);
            Integer measCounter = currentMeasCounter.getOrDefault(sessionId, 0);

            RadarObject object = RadarObject.builder()
                    .sessionId(sessionId)
                    .timestamp(timestamp)
                    .measCounter(measCounter)
                    .objectId(data.getObjectId())
                    .nofObjects(status != null ? status.getNofObjects() : null)
                    .distLong(data.getDistLong())
                    .distLat(data.getDistLat())
                    .vrelLong(data.getVrelLong())
                    .vrelLat(data.getVrelLat())
                    .rcs(data.getRcs())
                    .dynProp(data.getDynProp())
                    .createdAt(LocalDateTime.now())
                    .build();
            radarObjectMapper.insert(object);

            try {
                String cacheKey = REDIS_KEY_LATEST_OBJECTS + sessionId + ":" + data.getObjectId();
                redisTemplate.opsForValue().set(cacheKey, data, CACHE_TTL_SECONDS, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.trace("Redis cache update failed: {}", e.getMessage());
            }
        });
    }

    private void processObjectQuality(CanFrame frame, String sessionId) {
        canFrameParser.parseObjectQuality(frame).ifPresent(data ->
                log.trace("Object quality data received: object_id={}", data.getObjectId()));
    }

    private void processObjectExtended(CanFrame frame, String sessionId) {
        canFrameParser.parseObjectExtended(frame).ifPresent(data ->
                log.trace("Object extended data received: object_id={}", data.getObjectId()));
    }
}
