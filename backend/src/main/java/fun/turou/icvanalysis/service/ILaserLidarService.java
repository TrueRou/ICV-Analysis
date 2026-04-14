package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.LaserLidarImportResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarPointResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

public interface ILaserLidarService {
    LaserLidarImportResponse importFromPcap(MultipartFile pcapFile, Integer maxPackets);

    PageResponse<LaserLidarScanResponse> listScans(String captureFile, LocalDateTime startTime, LocalDateTime endTime,
        Integer page, Integer size);

    LaserLidarScanResponse getScan(Integer scanId);

    PageResponse<LaserLidarFrameResponse> listFrames(Integer scanId, Integer frameIndexStart, Integer frameIndexEnd,
        Integer page, Integer size);

    PageResponse<LaserLidarPointResponse> listPoints(Integer scanId, Integer frameId, Integer channelIndex,
        LocalDateTime startTime, LocalDateTime endTime, Integer page, Integer size);
}
