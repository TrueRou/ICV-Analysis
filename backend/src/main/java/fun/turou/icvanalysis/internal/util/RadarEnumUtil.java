package fun.turou.icvanalysis.internal.util;

/**
 * Utility for mapping radar protocol enum values to human-readable descriptions.
 */
public final class RadarEnumUtil {

    private RadarEnumUtil() {
    }

    public static String dynPropDesc(Integer dynProp) {
        if (dynProp == null) return null;
        return switch (dynProp) {
            case 0 -> "moving";
            case 1 -> "stationary";
            case 2 -> "oncoming";
            case 3 -> "possibly_stationary";
            case 4 -> "unknown";
            case 5 -> "crossing_stationary";
            case 6 -> "crossing";
            case 7 -> "stopped";
            default -> "unknown(" + dynProp + ")";
        };
    }

    public static String probOfExistDesc(Integer prob) {
        if (prob == null) return null;
        return switch (prob) {
            case 0 -> "0%";
            case 1 -> "25%";
            case 2 -> "50%";
            case 3 -> "75%";
            case 4 -> "90%";
            case 5 -> "99%";
            case 6 -> "99.9%";
            case 7 -> "100%";
            default -> "unknown(" + prob + ")";
        };
    }

    public static String ambigStateDesc(Integer state) {
        if (state == null) return null;
        return switch (state) {
            case 0 -> "invalid";
            case 1 -> "ambiguous";
            case 2 -> "staggered_ramp";
            case 3 -> "unambiguous";
            case 4 -> "stationary_candidates";
            default -> "unknown(" + state + ")";
        };
    }

    public static String objectClassDesc(Integer objClass) {
        if (objClass == null) return null;
        return switch (objClass) {
            case 0 -> "point";
            case 1 -> "car";
            case 2 -> "truck";
            case 3 -> "pedestrian";
            case 4 -> "motorcycle";
            case 5 -> "bicycle";
            case 6 -> "wide";
            case 7 -> "reserved";
            default -> "unknown(" + objClass + ")";
        };
    }

    public static String outputTypeDesc(Integer type) {
        if (type == null) return null;
        return switch (type) {
            case 0 -> "none";
            case 1 -> "objects";
            case 2 -> "clusters";
            default -> "unknown(" + type + ")";
        };
    }

    public static String motionRxStateDesc(Integer state) {
        if (state == null) return null;
        return switch (state) {
            case 0 -> "input_ok";
            case 1 -> "speed_missing";
            case 2 -> "yaw_rate_missing";
            case 3 -> "speed_and_yaw_rate_missing";
            default -> "unknown(" + state + ")";
        };
    }
}
