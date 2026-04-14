package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface IMillimeterWaveLidarService {

    Map<String, Object> importLidarFile(MultipartFile file, String sessionName,
                                        String sensorType, int sensorId);

    List<MillimeterWaveLidarObject> exportObjectsToJson(String sessionId);
}
