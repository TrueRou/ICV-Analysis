package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.payload.ExportTaskCreateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExportTaskWorker {
    private static final int DEFAULT_BATCH_SIZE = 1000;

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    @Async
    public void processTask(Integer taskId, ExportTaskCreateRequest request) {
        try {
            updateRunning(taskId);

            ExportSourceConfig sourceConfig = resolveSourceConfig(request);
            Set<String> availableColumns = readAvailableColumns(sourceConfig.sourceTable());
            validateRequest(request, sourceConfig, availableColumns);

            Path exportDirectory = Path.of("build", "exports");
            Files.createDirectories(exportDirectory);

            String timestamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
            String fileName = request.getDataType().toLowerCase(Locale.ROOT) + "-" + taskId + "-" + timestamp + ".csv";
            Path filePath = exportDirectory.resolve(fileName);

            exportCsv(filePath, request, sourceConfig);
            updateCompleted(taskId, fileName, filePath.toAbsolutePath().toString());
        } catch (Exception exception) {
            updateFailed(taskId, exception.getMessage());
        }
    }

    private void exportCsv(Path filePath, ExportTaskCreateRequest request, ExportSourceConfig sourceConfig)
            throws SQLException, IOException {
        List<String> fields = request.getFields();
        String columnSelection = String.join(", ", fields);
        int batchSize = request.getBatchSize() == null || request.getBatchSize() <= 0 ? DEFAULT_BATCH_SIZE : request.getBatchSize();

        String sql = "select " + columnSelection + " from " + sourceConfig.sourceTable()
                + " where " + sourceConfig.timeColumn() + " between ? and ?"
                + " order by " + sourceConfig.timeColumn() + " asc limit ? offset ?";

        try (Connection connection = dataSource.getConnection();
                BufferedWriter writer = Files.newBufferedWriter(filePath)) {
            writer.write(String.join(",", fields));
            writer.newLine();

            int offset = 0;
            while (true) {
                int rowCount;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setTimestamp(1, Timestamp.valueOf(request.getStartTime()));
                    statement.setTimestamp(2, Timestamp.valueOf(request.getEndTime()));
                    statement.setInt(3, batchSize);
                    statement.setInt(4, offset);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        rowCount = writeRows(writer, resultSet);
                    }
                }

                if (rowCount < batchSize) {
                    break;
                }
                offset += batchSize;
            }

            writer.flush();
        }
    }

    private int writeRows(BufferedWriter writer, ResultSet resultSet) throws SQLException, IOException {
        ResultSetMetaData metadata = resultSet.getMetaData();
        int rowCount = 0;
        while (resultSet.next()) {
            List<String> values = new ArrayList<>();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                Object value = resultSet.getObject(index);
                values.add(toCsvValue(value));
            }
            writer.write(String.join(",", values));
            writer.newLine();
            rowCount++;
        }
        return rowCount;
    }

    private Set<String> readAvailableColumns(String tableName) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            Set<String> columns = new HashSet<>();
            try (ResultSet resultSet = metadata.getColumns(connection.getCatalog(), null, tableName, null)) {
                while (resultSet.next()) {
                    columns.add(resultSet.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
                }
            }
            return columns;
        }
    }

    private void validateRequest(ExportTaskCreateRequest request, ExportSourceConfig sourceConfig, Set<String> availableColumns) {
        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("结束时间不能早于开始时间");
        }

        if (!availableColumns.contains(sourceConfig.timeColumn().toLowerCase(Locale.ROOT))) {
            throw ICVAnalysisException.BAD_REQUEST.with("时间列不存在: " + sourceConfig.timeColumn());
        }

        Set<String> requestedFieldSet = new LinkedHashSet<>();
        for (String field : request.getFields()) {
            String normalized = field.toLowerCase(Locale.ROOT);
            if (!availableColumns.contains(normalized)) {
                throw ICVAnalysisException.BAD_REQUEST.with("导出字段不存在: " + field);
            }
            requestedFieldSet.add(field);
        }

        request.setFields(List.copyOf(requestedFieldSet));
    }

    private ExportSourceConfig resolveSourceConfig(ExportTaskCreateRequest request) {
        String dataType = request.getDataType().toLowerCase(Locale.ROOT);
        return switch (dataType) {
            case "gnss" -> new ExportSourceConfig("tbl_gnss_data", "timestamp");
            case "lidar" -> new ExportSourceConfig("tbl_lidar_point", "packet_utc_time");
            case "mmwave" -> {
                if (request.getSourceTable() == null || request.getSourceTable().isBlank()
                        || request.getTimeColumn() == null || request.getTimeColumn().isBlank()) {
                    throw ICVAnalysisException.BAD_REQUEST.with("当前未发现毫米波数据表，请显式提供 sourceTable 和 timeColumn");
                }
                yield new ExportSourceConfig(request.getSourceTable(), request.getTimeColumn());
            }
            default -> throw ICVAnalysisException.BAD_REQUEST.with("不支持的数据类型: " + request.getDataType());
        };
    }

    private void updateRunning(Integer taskId) {
        jdbcTemplate.update(
                "update tbl_export_task set status = 'RUNNING', updated_at = now() where id = ?",
                taskId);
    }

    private void updateCompleted(Integer taskId, String fileName, String filePath) {
        jdbcTemplate.update(
                "update tbl_export_task set status = 'COMPLETED', file_name = ?, file_path = ?, finished_at = now(), updated_at = now() where id = ?",
                fileName,
                filePath,
                taskId);
    }

    private void updateFailed(Integer taskId, String errorMessage) {
        jdbcTemplate.update(
                "update tbl_export_task set status = 'FAILED', error_message = ?, finished_at = now(), updated_at = now() where id = ?",
                abbreviate(errorMessage),
                taskId);
    }

    private String toCsvValue(Object value) {
        if (value == null) {
            return "";
        }

        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    private String abbreviate(String errorMessage) {
        if (errorMessage == null) {
            return "导出失败";
        }
        return errorMessage.length() > 500 ? errorMessage.substring(0, 500) : errorMessage;
    }

    private record ExportSourceConfig(String sourceTable, String timeColumn) {
    }
}