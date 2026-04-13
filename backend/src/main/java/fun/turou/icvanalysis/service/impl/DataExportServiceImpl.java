package fun.turou.icvanalysis.service.impl;

import fun.turou.icvanalysis.entity.RadarCluster;
import fun.turou.icvanalysis.entity.RadarObject;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.RadarClusterMapper;
import fun.turou.icvanalysis.mapper.RadarObjectMapper;
import fun.turou.icvanalysis.service.DataExportService;
import com.mybatisflex.core.query.QueryWrapper;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static fun.turou.icvanalysis.entity.table.RadarClusterTableDef.RADAR_CLUSTER;
import static fun.turou.icvanalysis.entity.table.RadarObjectTableDef.RADAR_OBJECT;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataExportServiceImpl implements DataExportService {

    private final RadarObjectMapper radarObjectMapper;
    private final RadarClusterMapper radarClusterMapper;

    @Override
    public void exportObjectsToExcel(String sessionId, HttpServletResponse response) {
        List<RadarObject> objects = queryObjects(sessionId);
        setExcelHeaders(response, "radar_objects_" + sessionId + ".xlsx");

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Objects");

            // Header row
            String[] headers = {"ID", "Timestamp", "MeasCounter", "ObjectID", "DistLong(m)",
                    "DistLat(m)", "VrelLong(m/s)", "VrelLat(m/s)", "RCS(dBm2)", "DynProp",
                    "ProbOfExist", "ArelLong(m/s2)", "ArelLat(m/s2)", "OrientationAngle(deg)",
                    "Length(m)", "Width(m)", "ObjectClass"};
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }

            // Data rows
            int rowNum = 1;
            for (RadarObject obj : objects) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(obj.getId());
                row.createCell(1).setCellValue(obj.getTimestamp() != null ? obj.getTimestamp().toString() : "");
                row.createCell(2).setCellValue(obj.getMeasCounter() != null ? obj.getMeasCounter() : 0);
                row.createCell(3).setCellValue(obj.getObjectId() != null ? obj.getObjectId() : 0);
                setCellDouble(row, 4, obj.getDistLong());
                setCellDouble(row, 5, obj.getDistLat());
                setCellDouble(row, 6, obj.getVrelLong());
                setCellDouble(row, 7, obj.getVrelLat());
                setCellDouble(row, 8, obj.getRcs());
                row.createCell(9).setCellValue(obj.getDynProp() != null ? obj.getDynProp() : 0);
                row.createCell(10).setCellValue(obj.getProbOfExist() != null ? obj.getProbOfExist() : 0);
                setCellDouble(row, 11, obj.getArelLong());
                setCellDouble(row, 12, obj.getArelLat());
                setCellDouble(row, 13, obj.getOrientationAngle());
                setCellDouble(row, 14, obj.getObjectLength());
                setCellDouble(row, 15, obj.getObjectWidth());
                row.createCell(16).setCellValue(obj.getObjectClass() != null ? obj.getObjectClass() : 0);
            }

            workbook.write(response.getOutputStream());
        } catch (IOException e) {
            throw new ICVAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to export Excel: " + e.getMessage());
        }
    }

    @Override
    public void exportObjectsToCsv(String sessionId, HttpServletResponse response) {
        List<RadarObject> objects = queryObjects(sessionId);
        setCsvHeaders(response, "radar_objects_" + sessionId + ".csv");

        try {
            var outputStream = response.getOutputStream();
            // BOM must be written before CSVWriter wraps the stream
            outputStream.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

            try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(
                    outputStream, StandardCharsets.UTF_8))) {

                writer.writeNext(new String[]{"ID", "Timestamp", "MeasCounter", "ObjectID",
                        "DistLong(m)", "DistLat(m)", "VrelLong(m/s)", "VrelLat(m/s)", "RCS(dBm2)",
                        "DynProp", "ProbOfExist", "ArelLong(m/s2)", "ArelLat(m/s2)",
                        "OrientationAngle(deg)", "Length(m)", "Width(m)", "ObjectClass"});

                for (RadarObject obj : objects) {
                    writer.writeNext(new String[]{
                            obj.getId(),
                            obj.getTimestamp() != null ? obj.getTimestamp().toString() : "",
                            str(obj.getMeasCounter()), str(obj.getObjectId()),
                            dStr(obj.getDistLong()), dStr(obj.getDistLat()),
                            dStr(obj.getVrelLong()), dStr(obj.getVrelLat()),
                            dStr(obj.getRcs()), str(obj.getDynProp()),
                            str(obj.getProbOfExist()),
                            dStr(obj.getArelLong()), dStr(obj.getArelLat()),
                            dStr(obj.getOrientationAngle()),
                            dStr(obj.getObjectLength()), dStr(obj.getObjectWidth()),
                            str(obj.getObjectClass())
                    });
                }
            }
        } catch (IOException e) {
            throw new ICVAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to export CSV: " + e.getMessage());
        }
    }

    @Override
    public void exportClustersToExcel(String sessionId, HttpServletResponse response) {
        List<RadarCluster> clusters = queryClusters(sessionId);
        setExcelHeaders(response, "radar_clusters_" + sessionId + ".xlsx");

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Clusters");

            String[] headers = {"ID", "Timestamp", "MeasCounter", "ClusterID", "DistLong(m)",
                    "DistLat(m)", "VrelLong(m/s)", "VrelLat(m/s)", "RCS(dBm2)", "DynProp",
                    "Pdh0", "AmbigState", "InvalidState"};
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }

            int rowNum = 1;
            for (RadarCluster c : clusters) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(c.getId());
                row.createCell(1).setCellValue(c.getTimestamp() != null ? c.getTimestamp().toString() : "");
                row.createCell(2).setCellValue(c.getMeasCounter() != null ? c.getMeasCounter() : 0);
                row.createCell(3).setCellValue(c.getClusterId() != null ? c.getClusterId() : 0);
                setCellDouble(row, 4, c.getDistLong());
                setCellDouble(row, 5, c.getDistLat());
                setCellDouble(row, 6, c.getVrelLong());
                setCellDouble(row, 7, c.getVrelLat());
                setCellDouble(row, 8, c.getRcs());
                row.createCell(9).setCellValue(c.getDynProp() != null ? c.getDynProp() : 0);
                row.createCell(10).setCellValue(c.getPdh0() != null ? c.getPdh0() : 0);
                row.createCell(11).setCellValue(c.getAmbigState() != null ? c.getAmbigState() : 0);
                row.createCell(12).setCellValue(c.getInvalidState() != null ? c.getInvalidState() : 0);
            }

            workbook.write(response.getOutputStream());
        } catch (IOException e) {
            throw new ICVAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to export Excel: " + e.getMessage());
        }
    }

    @Override
    public void exportClustersToCsv(String sessionId, HttpServletResponse response) {
        List<RadarCluster> clusters = queryClusters(sessionId);
        setCsvHeaders(response, "radar_clusters_" + sessionId + ".csv");

        try {
            var outputStream = response.getOutputStream();
            outputStream.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

            try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(
                    outputStream, StandardCharsets.UTF_8))) {

                writer.writeNext(new String[]{"ID", "Timestamp", "MeasCounter", "ClusterID",
                        "DistLong(m)", "DistLat(m)", "VrelLong(m/s)", "VrelLat(m/s)", "RCS(dBm2)",
                        "DynProp", "Pdh0", "AmbigState", "InvalidState"});

                for (RadarCluster c : clusters) {
                    writer.writeNext(new String[]{
                            c.getId(),
                            c.getTimestamp() != null ? c.getTimestamp().toString() : "",
                            str(c.getMeasCounter()), str(c.getClusterId()),
                            dStr(c.getDistLong()), dStr(c.getDistLat()),
                            dStr(c.getVrelLong()), dStr(c.getVrelLat()),
                            dStr(c.getRcs()), str(c.getDynProp()),
                            str(c.getPdh0()), str(c.getAmbigState()), str(c.getInvalidState())
                    });
                }
            }
        } catch (IOException e) {
            throw new ICVAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to export CSV: " + e.getMessage());
        }
    }

    private List<RadarObject> queryObjects(String sessionId) {
        return radarObjectMapper.selectListByQuery(QueryWrapper.create()
                .where(RADAR_OBJECT.SESSION_ID.eq(sessionId))
                .orderBy(RADAR_OBJECT.TIMESTAMP.asc()));
    }

    private List<RadarCluster> queryClusters(String sessionId) {
        return radarClusterMapper.selectListByQuery(QueryWrapper.create()
                .where(RADAR_CLUSTER.SESSION_ID.eq(sessionId))
                .orderBy(RADAR_CLUSTER.TIMESTAMP.asc()));
    }

    private void setExcelHeaders(HttpServletResponse response, String filename) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
    }

    private void setCsvHeaders(HttpServletResponse response, String filename) {
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
    }

    private void setCellDouble(Row row, int col, Double value) {
        if (value != null) {
            row.createCell(col).setCellValue(value);
        } else {
            row.createCell(col).setCellValue("");
        }
    }

    private String str(Integer val) {
        return val != null ? val.toString() : "";
    }

    private String dStr(Double val) {
        return val != null ? String.format("%.4f", val) : "";
    }
}
