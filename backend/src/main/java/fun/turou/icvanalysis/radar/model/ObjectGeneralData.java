package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObjectGeneralData {
    private int objectId;
    private double distLong;
    private double distLat;
    private double vrelLong;
    private double vrelLat;
    private double rcs;
    private int dynProp;
}
