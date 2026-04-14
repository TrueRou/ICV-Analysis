package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.entity.MillimeterWaveLidarObject;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.service.IMillimeterWaveLidarService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/lidar/millimeter_wave")
@RequiredArgsConstructor
public class MillimeterWaveLidarController {

    private final IMillimeterWaveLidarService lidarImportExportService;

    @PostMapping("/import")
    public CommonResponse<Map<String, Object>> importFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("sessionName") String sessionName,
            @RequestParam(value = "sensorType", defaultValue = "ARS408") String sensorType,
            @RequestParam(value = "sensorId", defaultValue = "0") int sensorId) {
        return CommonResponse.success(
                lidarImportExportService.importLidarFile(file, sessionName, sensorType, sensorId));
    }

    @GetMapping("/export/objects")
    public CommonResponse<List<MillimeterWaveLidarObject>> exportObjectsJson(@RequestParam String sessionId) {
        return CommonResponse.success(lidarImportExportService.exportObjectsToJson(sessionId));
    }
}
