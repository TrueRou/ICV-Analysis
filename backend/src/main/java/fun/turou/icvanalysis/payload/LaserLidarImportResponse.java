package fun.turou.icvanalysis.payload;

import lombok.Data;

@Data
public class LaserLidarImportResponse {
    private Integer scanId;
    private String captureFile;
    private Integer importedFrames;
    private Integer importedPoints;
    private Integer downsampleRatio;
}
