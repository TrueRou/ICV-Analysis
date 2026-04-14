package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.service.IMillimeterWaveLidarService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 毫米波雷达控制器
 */
@RestController
@RequestMapping("/lidar/millimeter_wave")
@RequiredArgsConstructor
public class MillimeterWaveLidarController {

    private final IMillimeterWaveLidarService lidarImportExportService;

    /**
     * 导入数据
     *
     * @param file         上传的.bin/.log文件
     * @param sessionName  会话名称，用于标识一次数据导入
     * @param sensorType   传感器类型，如ARS408
     * @param sensorId     传感器ID，如0
     */
    @PostMapping("/import")
    public CommonResponse<Map<String, Object>> importFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("sessionName") String sessionName,
            @RequestParam(value = "sensorType", defaultValue = "ARS408") String sensorType,
            @RequestParam(value = "sensorId", defaultValue = "0") int sensorId) {
        return CommonResponse.success(
                lidarImportExportService.importLidarFile(file, sessionName, sensorType, sensorId));
    }

    /**
     * 导出数据
     *
     * @param sessionId     会话ID，用于标识一次数据导入
     */
    @GetMapping("/export/objects")
    public CommonResponse<List<MillimeterWaveLidarObject>> exportObjectsJson(@RequestParam String sessionId) {
        return CommonResponse.success(lidarImportExportService.exportObjectsToJson(sessionId));
    }
}
