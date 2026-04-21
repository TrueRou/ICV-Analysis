package fun.turou.icvanalysis.payload.common;

import lombok.Data;

@Data
public class LaserLidarFrameResponse {
    private Integer id;
    private Integer scanId;
    private Integer frameIndex;
    private Integer pointCount;
    private Double timestampStart;
    private Double timestampEnd;
}
