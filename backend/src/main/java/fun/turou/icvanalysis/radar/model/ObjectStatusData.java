package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObjectStatusData {
    private int nofObjects;
    private int measCounter;
    private int interfaceVersion;
}
