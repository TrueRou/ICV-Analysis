package fun.turou.icvanalysis.service;

import jakarta.servlet.http.HttpServletResponse;

public interface DataExportService {

    void exportObjectsToExcel(String sessionId, HttpServletResponse response);

    void exportObjectsToCsv(String sessionId, HttpServletResponse response);

    void exportClustersToExcel(String sessionId, HttpServletResponse response);

    void exportClustersToCsv(String sessionId, HttpServletResponse response);
}
