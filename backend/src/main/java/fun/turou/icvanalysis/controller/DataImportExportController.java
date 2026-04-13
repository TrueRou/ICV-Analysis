package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.service.DataExportService;
import fun.turou.icvanalysis.service.DataImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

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

    @GetMapping("/export/objects/excel")
    public void exportObjectsExcel(
            @RequestParam String sessionId,
            jakarta.servlet.http.HttpServletResponse response) {
        dataExportService.exportObjectsToExcel(sessionId, response);
    }

    @GetMapping("/export/objects/csv")
    public void exportObjectsCsv(
            @RequestParam String sessionId,
            jakarta.servlet.http.HttpServletResponse response) {
        dataExportService.exportObjectsToCsv(sessionId, response);
    }

    @GetMapping("/export/clusters/excel")
    public void exportClustersExcel(
            @RequestParam String sessionId,
            jakarta.servlet.http.HttpServletResponse response) {
        dataExportService.exportClustersToExcel(sessionId, response);
    }

    @GetMapping("/export/clusters/csv")
    public void exportClustersCsv(
            @RequestParam String sessionId,
            jakarta.servlet.http.HttpServletResponse response) {
        dataExportService.exportClustersToCsv(sessionId, response);
    }
}
