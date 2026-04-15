package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 毫米波雷达帧（目标对象）响应。
 */
@Data
public class MillimeterWaveLidarFrameResponse {
    private Integer id;
    private Integer scanId;
    private LocalDateTime timestamp;
    private Integer measCounter;
    private Integer nofObjects;
    private Integer interfaceVersion;
    private Integer objectId;
    private Double distLong;
    private Double distLat;
    private Double vrelLong;
    private Double vrelLat;
    private Double rcs;
    private Integer dynProp;
    private Integer distLongRms;
    private Integer distLatRms;
    private Integer vrelLongRms;
    private Integer vrelLatRms;
    private Integer arelLongRms;
    private Integer arelLatRms;
    private Integer orientationRms;
    private Integer probOfExist;
    private Integer measState;
    private Double arelLong;
    private Double arelLat;
    private Double orientationAngle;
    private Double objectLength;
    private Double objectWidth;
    private Integer objectClass;
    private Integer collisionWarning;
    private LocalDateTime createdAt;
}
