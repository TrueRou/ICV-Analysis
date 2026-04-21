package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LaserLidarScanResponse {
    private Integer id;
    private String captureFile;
    private Integer importedFrames;
    private Integer importedPoints;
    private Integer downsampleRatio;
    private LocalDateTime createdAt;
}
