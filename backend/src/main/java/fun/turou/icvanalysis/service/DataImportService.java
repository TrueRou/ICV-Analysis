package fun.turou.icvanalysis.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface DataImportService {

    /**
     * Import radar data from a binary/log file.
     * Supports .bin and .log formats from ARS408/ARS404/SRR308 data loggers.
     *
     * @param file       uploaded file
     * @param sessionName session name
     * @param sensorType  sensor type (ARS408/ARS404/SRR308)
     * @param sensorId    sensor ID (0-7)
     * @return import statistics
     */
    Map<String, Object> importRadarFile(MultipartFile file, String sessionName,
                                        String sensorType, int sensorId);
}
