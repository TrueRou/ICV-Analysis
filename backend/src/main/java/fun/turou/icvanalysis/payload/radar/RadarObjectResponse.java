package fun.turou.icvanalysis.payload.radar;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RadarObjectResponse {
    private String id;
    private String sessionId;
    private LocalDateTime timestamp;
    private Integer measCounter;
    private Integer objectId;
    private Integer nofObjects;
    private Double distLong;
    private Double distLat;
    private Double vrelLong;
    private Double vrelLat;
    private Double rcs;
    private Integer dynProp;
    private String dynPropDesc;
    private Integer probOfExist;
    private String probOfExistDesc;
    private Integer measState;
    private Double arelLong;
    private Double arelLat;
    private Double orientationAngle;
    private Double objectLength;
    private Double objectWidth;
    private Integer objectClass;
    private String objectClassDesc;
    private Integer collisionWarning;
}
