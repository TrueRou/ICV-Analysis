package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObjectExtendedData {
    private int objectId;
    private double arelLong;
    private double arelLat;
    private double orientationAngle;
    private double objectLength;
    private double objectWidth;
    private int objectClass;
}
