package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface IMillimeterWaveLidarService {

    // 导入雷达文件
    Map<String, Object> importLidarFile(MultipartFile file, String sessionName,
                                        String sensorType, int sensorId);
    // 导出雷达数据
    List<MillimeterWaveLidarObject> exportObjectsToJson(String sessionId);
}
