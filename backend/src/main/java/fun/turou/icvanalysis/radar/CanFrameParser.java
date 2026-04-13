package fun.turou.icvanalysis.radar;

import fun.turou.icvanalysis.radar.model.*;
import fun.turou.icvanalysis.radar.parser.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Main CAN frame dispatcher.
 * <p>
 * Routes incoming CAN frames to the appropriate parser based on message ID.
 * Supports sensor ID offset (message_id = base_id + sensor_id * 0x10).
 */
@Slf4j
@Component
public class CanFrameParser {

    // Base message IDs (sensor ID = 0)
    public static final int MSG_RADAR_CFG        = 0x200;
    public static final int MSG_RADAR_STATE       = 0x201;
    public static final int MSG_FILTER_CFG        = 0x202;
    public static final int MSG_FILTER_STATE_HDR  = 0x203;
    public static final int MSG_FILTER_STATE_CFG  = 0x204;
    public static final int MSG_SPEED_INFO        = 0x300;
    public static final int MSG_YAW_RATE_INFO     = 0x301;
    public static final int MSG_COLL_DET_CFG      = 0x400;
    public static final int MSG_COLL_DET_REG_CFG  = 0x401;
    public static final int MSG_COLL_DET_REG_STATE= 0x402;
    public static final int MSG_COLL_DET_STATE    = 0x408;
    public static final int MSG_CLUSTER_STATUS    = 0x600;
    public static final int MSG_OBJ_STATUS        = 0x60A;
    public static final int MSG_OBJ_GENERAL       = 0x60B;
    public static final int MSG_OBJ_QUALITY       = 0x60C;
    public static final int MSG_OBJ_EXTENDED      = 0x60D;
    public static final int MSG_OBJ_WARNING       = 0x60E;
    public static final int MSG_VERSION_ID        = 0x700;
    public static final int MSG_CLUSTER_GENERAL   = 0x701;
    public static final int MSG_CLUSTER_QUALITY   = 0x702;
    public static final int MSG_RELAY_CTRL        = 0x008;

    private final RadarStateParser radarStateParser = new RadarStateParser();
    private final ClusterStatusParser clusterStatusParser = new ClusterStatusParser();
    private final ClusterGeneralParser clusterGeneralParser = new ClusterGeneralParser();
    private final ClusterQualityParser clusterQualityParser = new ClusterQualityParser();
    private final ObjectStatusParser objectStatusParser = new ObjectStatusParser();
    private final ObjectGeneralParser objectGeneralParser = new ObjectGeneralParser();
    private final ObjectQualityParser objectQualityParser = new ObjectQualityParser();
    private final ObjectExtendedParser objectExtendedParser = new ObjectExtendedParser();

    /**
     * Determine the sensor ID from a CAN message ID.
     * Formula: sensor_id = (can_id - base_id) / 0x10
     */
    public int detectSensorId(int canId) {
        // Try known base message ranges
        if (canId >= 0x200 && canId < 0x280) {
            return (canId - 0x200) / 0x10;
        }
        if (canId >= 0x300 && canId < 0x380) {
            return (canId - 0x300) / 0x10;
        }
        if (canId >= 0x400 && canId < 0x490) {
            return (canId - 0x400) / 0x10;
        }
        if (canId >= 0x600 && canId < 0x680) {
            return (canId - 0x600) / 0x10;
        }
        if (canId >= 0x60A && canId < 0x68F) {
            return (canId - 0x60A) / 0x10;
        }
        if (canId >= 0x700 && canId < 0x780) {
            return (canId - 0x700) / 0x10;
        }
        if (canId == 0x008) {
            return 0; // Relay control uses fixed ID
        }
        return 0;
    }

    /**
     * Get the base message ID by removing sensor ID offset.
     */
    public int getBaseId(int canId, int sensorId) {
        if (canId == 0x008) {
            return MSG_RELAY_CTRL;
        }
        return canId - sensorId * 0x10;
    }

    public Optional<RadarStateData> parseRadarState(CanFrame frame) {
        try {
            return Optional.of(radarStateParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse RadarState: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ClusterStatusData> parseClusterStatus(CanFrame frame) {
        try {
            return Optional.of(clusterStatusParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ClusterStatus: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ClusterGeneralData> parseClusterGeneral(CanFrame frame) {
        try {
            return Optional.of(clusterGeneralParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ClusterGeneral: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ClusterQualityData> parseClusterQuality(CanFrame frame) {
        try {
            return Optional.of(clusterQualityParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ClusterQuality: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ObjectStatusData> parseObjectStatus(CanFrame frame) {
        try {
            return Optional.of(objectStatusParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ObjectStatus: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ObjectGeneralData> parseObjectGeneral(CanFrame frame) {
        try {
            return Optional.of(objectGeneralParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ObjectGeneral: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ObjectQualityData> parseObjectQuality(CanFrame frame) {
        try {
            return Optional.of(objectQualityParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ObjectQuality: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<ObjectExtendedData> parseObjectExtended(CanFrame frame) {
        try {
            return Optional.of(objectExtendedParser.parse(frame.getData()));
        } catch (Exception e) {
            log.warn("Failed to parse ObjectExtended: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Determine the message type name from a CAN ID and sensor ID.
     */
    public String getMessageTypeName(int canId, int sensorId) {
        int baseId = getBaseId(canId, sensorId);
        return switch (baseId) {
            case MSG_RADAR_CFG -> "RadarCfg";
            case MSG_RADAR_STATE -> "RadarState";
            case MSG_FILTER_CFG -> "FilterCfg";
            case MSG_FILTER_STATE_HDR -> "FilterState_Header";
            case MSG_FILTER_STATE_CFG -> "FilterState_Cfg";
            case MSG_SPEED_INFO -> "SpeedInformation";
            case MSG_YAW_RATE_INFO -> "YawRateInformation";
            case MSG_COLL_DET_CFG -> "CollDetCfg";
            case MSG_COLL_DET_REG_CFG -> "CollDetRegionCfg";
            case MSG_COLL_DET_REG_STATE -> "CollDetRegionState";
            case MSG_COLL_DET_STATE -> "CollDetState";
            case MSG_CLUSTER_STATUS -> "Cluster_0_Status";
            case MSG_OBJ_STATUS -> "Obj_0_Status";
            case MSG_OBJ_GENERAL -> "Obj_1_General";
            case MSG_OBJ_QUALITY -> "Obj_2_Quality";
            case MSG_OBJ_EXTENDED -> "Obj_3_Extended";
            case MSG_OBJ_WARNING -> "Obj_4_Warning";
            case MSG_VERSION_ID -> "VersionID";
            case MSG_CLUSTER_GENERAL -> "Cluster_1_General";
            case MSG_CLUSTER_QUALITY -> "Cluster_2_Quality";
            case MSG_RELAY_CTRL -> "CollDetRelayCtrl";
            default -> "Unknown(0x" + Integer.toHexString(baseId) + ")";
        };
    }
}
