package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObjectQualityData {
    private int objectId;
    private int distLongRms;
    private int distLatRms;
    private int vrelLongRms;
    private int vrelLatRms;
    private int arelLongRms;
    private int arelLatRms;
    private int orientationRms;
    private int probOfExist;
    private int measState;
}
