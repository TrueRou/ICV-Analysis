package fun.turou.icvanalysis.payload.common;

import lombok.Data;

@Data
public class LaserLidarPointResponse {
    private Integer id;
    private Integer scanId;
    private Integer frameId;
    private Double timestamp;
    private Double x;
    private Double y;
    private Double z;
    private Integer intensity;
}
