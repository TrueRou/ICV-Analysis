package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.entity.RadarObject;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.service.DataExportService;
import fun.turou.icvanalysis.service.DataImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/data")
@RequiredArgsConstructor
public class DataImportExportController {

    private final DataImportService dataImportService;
    private final DataExportService dataExportService;

    @PostMapping("/import")
    public CommonResponse<Map<String, Object>> importFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("sessionName") String sessionName,
            @RequestParam(value = "sensorType", defaultValue = "ARS408") String sensorType,
            @RequestParam(value = "sensorId", defaultValue = "0") int sensorId) {
        return CommonResponse.success(
                dataImportService.importRadarFile(file, sessionName, sensorType, sensorId));
    }

    @GetMapping("/export/objects/json")
    public CommonResponse<List<RadarObject>> exportObjectsJson(@RequestParam String sessionId) {
        return CommonResponse.success(dataExportService.exportObjectsToJson(sessionId));
    }
}
