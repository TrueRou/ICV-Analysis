package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.RadarObject;

import java.util.List;

public interface DataExportService {

    /**
     * Export radar objects as JSON format.
     * @param sessionId the session ID
     * @return list of radar objects
     */
    List<RadarObject> exportObjectsToJson(String sessionId);
}
