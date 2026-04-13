package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.payload.common.LidarImportResponse;
import org.springframework.web.multipart.MultipartFile;

public interface ILidarImportService {
    LidarImportResponse importFromPcap(MultipartFile pcapFile, Integer maxPackets);
}
