package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.common.LaserLidarImportResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ILaserLidarService {
    LaserLidarImportResponse importFromPcap(MultipartFile pcapFile, Integer maxPackets);
}
