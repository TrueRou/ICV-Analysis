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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 导出任务异步执行器。
 *
 * <p>负责根据导出请求读取数据、写出 CSV 文件并更新任务状态。</p>
 */
@Service
@RequiredArgsConstructor
public class ExportTaskWorker {
    private static final int DEFAULT_BATCH_SIZE = 1000;

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    /**
     * 异步执行导出任务。
     *
     * @param taskId 导出任务 ID
     * @param request 导出任务请求
     */
    @Async
    public void processTask(Integer taskId, ExportTaskCreateRequest request) {
        try {
            updateRunning(taskId);

            ExportContext context = resolveContext(request);
            Set<String> availableColumns = readAvailableColumns(context.sourceConfig().sourceTable());
            validateRequest(request, context, availableColumns);

            Path exportDirectory = Path.of("build", "exports");
            Files.createDirectories(exportDirectory);

            String timestamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
            String datasetPart = context.dataset().replace('.', '-');
            String fileName = datasetPart + "-" + context.mode() + "-" + taskId + "-" + timestamp + ".csv";
            Path filePath = exportDirectory.resolve(fileName);

            exportCsv(filePath, request, context);
            updateCompleted(taskId, fileName, filePath.toAbsolutePath().toString());
        } catch (Exception exception) {
            updateFailed(taskId, exception.getMessage());
        }
    }

    /**
     * 执行 CSV 导出，按批次分页写入文件。
     *
     * @param filePath 导出文件路径
     * @param request 导出请求
     * @param context 导出上下文
     * @throws SQLException 数据库异常
     * @throws IOException IO 异常
     */
    private void exportCsv(Path filePath, ExportTaskCreateRequest request, ExportContext context)
            throws SQLException, IOException {
        List<String> fields = request.getFields();
        String columnSelection = String.join(", ", fields);
        int batchSize = request.getBatchSize() == null || request.getBatchSize() <= 0 ? DEFAULT_BATCH_SIZE : request.getBatchSize();
        List<Object> whereParams = new ArrayList<>();
        String whereClause = buildWhereClause(context, request, whereParams);

        String sql = "select " + columnSelection + " from " + context.sourceConfig().sourceTable()
                + whereClause
                + " order by " + context.sourceConfig().timeColumn() + " asc limit ? offset ?";

        try (Connection connection = dataSource.getConnection();
                BufferedWriter writer = Files.newBufferedWriter(filePath)) {
            writer.write(String.join(",", fields));
            writer.newLine();

            int offset = 0;
            while (true) {
                int rowCount;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    int parameterIndex = 1;
                    for (Object param : whereParams) {
                        if (param instanceof LocalDateTime localDateTime) {
                            statement.setTimestamp(parameterIndex++, Timestamp.valueOf(localDateTime));
                        } else if (param instanceof Integer integerValue) {
                            statement.setInt(parameterIndex++, integerValue);
                        } else if (param instanceof Long longValue) {
                            statement.setLong(parameterIndex++, longValue);
                        } else {
                            statement.setObject(parameterIndex++, param);
                        }
                    }
                    statement.setInt(parameterIndex++, batchSize);
                    statement.setInt(parameterIndex, offset);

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

    /**
     * 将结果集逐行写入 CSV。
     *
     * @param writer 文件写入器
     * @param resultSet 查询结果集
     * @return 本批次写入行数
     * @throws SQLException 数据库异常
     * @throws IOException IO 异常
     */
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

    /**
     * 读取指定表的可用字段集合。
     *
     * @param tableName 表名
     * @return 可用字段名（小写）集合
     * @throws SQLException 数据库异常
     */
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

    /**
     * 校验导出请求参数及字段合法性。
     *
     * @param request 导出请求
     * @param context 导出上下文
     * @param availableColumns 表中可用字段
     */
    private void validateRequest(ExportTaskCreateRequest request, ExportContext context, Set<String> availableColumns) {
        if (request.getStartTime() != null && request.getEndTime() != null && request.getEndTime().isBefore(request.getStartTime())) {
            throw ICVAnalysisException.VALIDATION_ERROR.with("结束时间不能早于开始时间");
        }

        if (!availableColumns.contains(context.sourceConfig().timeColumn().toLowerCase(Locale.ROOT))) {
            throw ICVAnalysisException.BAD_REQUEST.with("时间列不存在: " + context.sourceConfig().timeColumn());
        }

        Set<String> filterWhitelist = context.filterColumns();
        for (String key : requestFilters(request).keySet()) {
            String normalizedKey = key.toLowerCase(Locale.ROOT);
            if (!filterWhitelist.contains(normalizedKey) && !"starttime".equals(normalizedKey) && !"endtime".equals(normalizedKey)) {
                throw ICVAnalysisException.BAD_REQUEST.with("筛选字段不支持: " + key);
            }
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

    /**
     * 解析导出上下文（数据集、模式、数据源配置与筛选白名单）。
     *
     * @param request 导出请求
     * @return 导出上下文
     */
    private ExportContext resolveContext(ExportTaskCreateRequest request) {
        String dataset = normalizeDataset(request);
        String mode = normalizeMode(request.getMode());

        ExportSourceConfig sourceConfig = switch (dataset) {
            case "gnss.data" -> new ExportSourceConfig("tbl_gnss_data", "timestamp");
            case "lidar.scan" -> new ExportSourceConfig("tbl_laser_lidar_scan", "created_at");
            case "lidar.frame" -> new ExportSourceConfig("tbl_laser_lidar_frame", "timestamp_start");
            case "lidar.point" -> new ExportSourceConfig("tbl_laser_lidar_point", "timestamp");
            case "mmwave.scan" -> new ExportSourceConfig("tbl_mm_wave_scan", "created_at");
            case "mmwave.object" -> new ExportSourceConfig("tbl_mm_wave_object", "timestamp");
            default -> throw ICVAnalysisException.BAD_REQUEST.with("不支持的数据集: " + dataset);
        };

        return new ExportContext(dataset, mode, sourceConfig, allowedFilterColumns(dataset));
    }

    /**
     * 构建 SQL where 条件。
     *
     * @param context 导出上下文
     * @param request 导出请求
     * @param params 参数列表（输出）
     * @return where 子句（可能为空字符串）
     */
    private String buildWhereClause(ExportContext context, ExportTaskCreateRequest request, List<Object> params) {
        List<String> conditions = new ArrayList<>();
        appendTimeRangeCondition(context, request, conditions, params);
        appendFilterConditions(context, requestFilters(request), conditions, params);
        if (conditions.isEmpty()) {
            return "";
        }
        return " where " + String.join(" and ", conditions);
    }

    /**
     * 追加时间范围筛选条件。
     */
    private void appendTimeRangeCondition(ExportContext context, ExportTaskCreateRequest request, List<String> conditions, List<Object> params) {
        if (request.getStartTime() == null && request.getEndTime() == null) {
            return;
        }

        String timeColumn = context.sourceConfig().timeColumn();

        if (request.getStartTime() != null) {
            conditions.add(timeColumn + " >= ?");
            params.add(request.getStartTime());
        }
        if (request.getEndTime() != null) {
            conditions.add(timeColumn + " <= ?");
            params.add(request.getEndTime());
        }
    }

    /**
     * 追加业务筛选条件。
     */
    private void appendFilterConditions(ExportContext context, Map<String, Object> filters, List<String> conditions, List<Object> params) {
        for (Map.Entry<String, Object> entry : filters.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }

            String normalizedKey = key.toLowerCase(Locale.ROOT);
            if ("starttime".equals(normalizedKey) || "endtime".equals(normalizedKey)) {
                continue;
            }

            if (!context.filterColumns().contains(normalizedKey)) {
                continue;
            }

            String textValue = value.toString().trim();
            if (textValue.isBlank()) {
                continue;
            }

            switch (context.dataset()) {
                case "gnss.data" -> appendGnssFilter(normalizedKey, textValue, conditions, params);
                case "lidar.scan" -> appendLidarScanFilter(normalizedKey, textValue, conditions, params);
                case "lidar.frame" -> appendLidarFrameFilter(normalizedKey, textValue, conditions, params);
                case "lidar.point" -> appendLidarPointFilter(normalizedKey, textValue, conditions, params);
                case "mmwave.scan" -> appendMmWaveScanFilter(normalizedKey, textValue, conditions, params);
                case "mmwave.object" -> appendMmWaveObjectFilter(normalizedKey, textValue, conditions, params);
                default -> {
                }
            }
        }
    }

    /**
     * 追加 GNSS 数据筛选条件。
     */
    private void appendGnssFilter(String key, String value, List<String> conditions, List<Object> params) {
        if ("header".equals(key)) {
            conditions.add("header like ?");
            params.add("%" + value + "%");
            return;
        }

        switch (key) {
            case "status", "nsv1", "nsv2", "gps_week" -> {
                conditions.add(key + " = ?");
                params.add(Integer.parseInt(value));
            }
            default -> {
            }
        }
    }

    /**
     * 追加激光雷达扫描筛选条件。
     */
    private void appendLidarScanFilter(String key, String value, List<String> conditions, List<Object> params) {
        if ("capture_file".equals(key)) {
            conditions.add("capture_file like ?");
            params.add("%" + value + "%");
        }
    }

    /**
     * 追加激光雷达帧筛选条件。
     */
    private void appendLidarFrameFilter(String key, String value, List<String> conditions, List<Object> params) {
        switch (key) {
            case "scan_id", "frame_index", "frame_index_start", "frame_index_end" -> {
                String column = switch (key) {
                    case "frame_index_start", "frame_index_end" -> "frame_index";
                    default -> key;
                };
                String operator = "frame_index_end".equals(key) ? " <= ?" : ("frame_index_start".equals(key) ? " >= ?" : " = ?");
                conditions.add(column + operator);
                params.add(Integer.parseInt(value));
            }
            default -> {
            }
        }
    }

    /**
     * 追加激光雷达点筛选条件。
     */
    private void appendLidarPointFilter(String key, String value, List<String> conditions, List<Object> params) {
        switch (key) {
            case "scan_id", "frame_id" -> {
                conditions.add(key + " = ?");
                params.add(Integer.parseInt(value));
            }
            default -> {
            }
        }
    }

    /**
     * 追加毫米波扫描筛选条件。
     */
    private void appendMmWaveScanFilter(String key, String value, List<String> conditions, List<Object> params) {
        if ("file_name".equals(key)) {
            conditions.add("file_name like ?");
            params.add("%" + value + "%");
            return;
        }
        if ("sensor_id".equals(key)) {
            conditions.add("sensor_id = ?");
            params.add(Integer.parseInt(value));
        }
    }

    /**
     * 追加毫米波目标筛选条件。
     */
    private void appendMmWaveObjectFilter(String key, String value, List<String> conditions, List<Object> params) {
        switch (key) {
            case "scan_id", "meas_counter", "meas_counter_start", "meas_counter_end", "object_id" -> {
                String column = switch (key) {
                    case "meas_counter_start", "meas_counter_end" -> "meas_counter";
                    default -> key;
                };
                String operator = "meas_counter_end".equals(key) ? " <= ?" : ("meas_counter_start".equals(key) ? " >= ?" : " = ?");
                conditions.add(column + operator);
                params.add(Integer.parseInt(value));
            }
            default -> {
            }
        }
    }

    /**
     * 归一化数据集名称。
     *
     * @param request 导出请求
     * @return 标准化数据集名称
     */
    private String normalizeDataset(ExportTaskCreateRequest request) {
        if (request.getDataset() != null && !request.getDataset().isBlank()) {
            return request.getDataset().toLowerCase(Locale.ROOT);
        }

        return switch (request.getDataType().toLowerCase(Locale.ROOT)) {
            case "gnss" -> "gnss.data";
            case "lidar" -> "lidar.scan";
            case "mmwave" -> "mmwave.object";
            default -> throw ICVAnalysisException.BAD_REQUEST.with("不支持的数据类型: " + request.getDataType());
        };
    }

    /**
     * 归一化导出模式。
     *
     * @param mode 原始模式
     * @return 标准化模式（summary/detail）
     */
    private String normalizeMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return "summary";
        }
        String normalized = mode.toLowerCase(Locale.ROOT);
        if (!"summary".equals(normalized) && !"detail".equals(normalized)) {
            throw ICVAnalysisException.BAD_REQUEST.with("导出模式仅支持 summary/detail");
        }
        return normalized;
    }

    /**
     * 获取指定数据集允许的筛选字段白名单。
     *
     * @param dataset 数据集名称
     * @return 字段白名单
     */
    private Set<String> allowedFilterColumns(String dataset) {
        return switch (dataset) {
            case "gnss.data" -> Set.of("header", "status", "nsv1", "nsv2", "gps_week");
            case "lidar.scan" -> Set.of("capture_file");
            case "lidar.frame" -> Set.of("scan_id", "frame_index", "frame_index_start", "frame_index_end");
            case "lidar.point" -> Set.of("scan_id", "frame_id");
            case "mmwave.scan" -> Set.of("file_name", "sensor_id");
            case "mmwave.object" -> Set.of("scan_id", "meas_counter", "meas_counter_start", "meas_counter_end", "object_id");
            default -> Set.of();
        };
    }

    /**
     * 读取并规范化请求筛选条件键名。
     *
     * @param request 导出请求
     * @return 规范化后的筛选条件
     */
    private Map<String, Object> requestFilters(ExportTaskCreateRequest request) {
        if (request.getFilters() == null) {
            return Map.of();
        }
        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : request.getFilters().entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            normalized.put(toSnakeCase(entry.getKey()), entry.getValue());
        }
        return normalized;
    }

    /**
     * 将键名转换为 snake_case。
     *
     * @param key 原始键名
     * @return snake_case 键名
     */
    private String toSnakeCase(String key) {
        if (key == null || key.isBlank()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (char current : key.toCharArray()) {
            if (Character.isUpperCase(current)) {
                builder.append('_').append(Character.toLowerCase(current));
            } else {
                builder.append(Character.toLowerCase(current));
            }
        }
        return builder.toString();
    }

    /**
     * 将任务状态更新为运行中。
     *
     * @param taskId 任务 ID
     */
    private void updateRunning(Integer taskId) {
        jdbcTemplate.update(
                "update tbl_export_task set status = 'RUNNING', updated_at = now() where id = ?",
                taskId);
    }

    /**
     * 将任务状态更新为已完成。
     *
     * @param taskId 任务 ID
     * @param fileName 文件名
     * @param filePath 文件绝对路径
     */
    private void updateCompleted(Integer taskId, String fileName, String filePath) {
        jdbcTemplate.update(
                "update tbl_export_task set status = 'COMPLETED', file_name = ?, file_path = ?, finished_at = now(), updated_at = now() where id = ?",
                fileName,
                filePath,
                taskId);
    }

    /**
     * 将任务状态更新为失败。
     *
     * @param taskId 任务 ID
     * @param errorMessage 错误信息
     */
    private void updateFailed(Integer taskId, String errorMessage) {
        jdbcTemplate.update(
                "update tbl_export_task set status = 'FAILED', error_message = ?, finished_at = now(), updated_at = now() where id = ?",
                abbreviate(errorMessage),
                taskId);
    }

    /**
     * 将任意值转换为 CSV 安全值。
     *
     * @param value 原始值
     * @return CSV 字段值
     */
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

    /**
     * 截断错误信息，避免落库内容过长。
     *
     * @param errorMessage 原始错误信息
     * @return 截断后的错误信息
     */
    private String abbreviate(String errorMessage) {
        if (errorMessage == null) {
            return "导出失败";
        }
        return errorMessage.length() > 500 ? errorMessage.substring(0, 500) : errorMessage;
    }

    private record ExportContext(String dataset, String mode, ExportSourceConfig sourceConfig, Set<String> filterColumns) {
    }

    private record ExportSourceConfig(String sourceTable, String timeColumn) {
    }
}