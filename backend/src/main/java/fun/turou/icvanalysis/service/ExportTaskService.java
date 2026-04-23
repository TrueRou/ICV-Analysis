package fun.turou.icvanalysis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.turou.icvanalysis.entity.ExportTask;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.payload.ExportTaskCreateRequest;
import fun.turou.icvanalysis.payload.common.ExportTaskResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 数据导出任务服务
 * <p>负责导出任务的创建、查询、文件下载路径获取等业务逻辑</p>
 */
@Service
@RequiredArgsConstructor
public class ExportTaskService {
    private final JdbcTemplate jdbcTemplate;
    private final ExportTaskWorker exportTaskWorker;
    private final ObjectMapper objectMapper;

    /**
     * 创建导出任务
      * <p>插入任务记录，并异步触发数据导出</p>
     */
    public ExportTaskResponse createTask(Integer userId, ExportTaskCreateRequest request) {

        String dataset = normalizeDataset(request);
        String mode = normalizeMode(request.getMode());
        String sourceTable = request.getSourceTable();
        String timeColumn = request.getTimeColumn();
        if (sourceTable == null || sourceTable.isBlank()) {
            sourceTable = switch (dataset) {
                case "gnss.data" -> "tbl_gnss_data";
                case "lidar.scan" -> "tbl_laser_lidar_scan";
                case "lidar.frame" -> "tbl_laser_lidar_frame";
                case "lidar.point" -> "tbl_laser_lidar_point";
                case "mmwave.scan" -> "tbl_mm_wave_scan";
                case "mmwave.object" -> "tbl_mm_wave_object";
                default -> sourceTable;
            };
        }
        if (timeColumn == null || timeColumn.isBlank()) {
            timeColumn = switch (dataset) {
                case "gnss.data" -> "timestamp";
                case "lidar.scan" -> "created_at";
                case "lidar.frame" -> "pcap_timestamp";
                case "lidar.point" -> "real_timestamp_us";
                case "mmwave.scan" -> "created_at";
                case "mmwave.object" -> "timestamp";
                default -> timeColumn;
            };
        }

        request.setDataset(dataset);
        request.setMode(mode);
        request.setSourceTable(sourceTable);
        request.setTimeColumn(timeColumn);

        Integer taskId = insertTask(userId, request);
        exportTaskWorker.processTask(taskId, request);
        return getTask(taskId);
    }

    /**
     * 查询导出任务详情
      * <p>按任务 ID 查询导出任务详情</p>
     */
    public ExportTaskResponse getTask(Integer taskId) {
        ExportTask task = findTask(taskId);
        return toResponse(task);
    }

    /**
     * 分页查询导出任务列表
     */
    public PageResponse<ExportTaskResponse> listTasks(Integer page, Integer size, String status, String taskName) {
        int safePage = page == null || page < 1 ? 1 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 200);
        int offset = (safePage - 1) * safeSize;

        StringBuilder whereSql = new StringBuilder(" where 1 = 1 ");
        List<Object> whereArgs = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            whereSql.append(" and status = ?");
            whereArgs.add(status.trim().toUpperCase(Locale.ROOT));
        }
        if (taskName != null && !taskName.isBlank()) {
            whereSql.append(" and task_name like ?");
            whereArgs.add("%" + taskName.trim() + "%");
        }

        String countSql = "select count(*) from tbl_export_task" + whereSql;
        Long total = jdbcTemplate.query(
            countSql,
            rs -> rs.next() ? rs.getLong(1) : 0L,
            whereArgs.toArray());

        String querySql = "select id, user_id, data_type, dataset, export_mode, task_name, status, source_table, time_column, requested_fields, filters_json, start_time, end_time, file_name, file_path, error_message, created_at, updated_at, finished_at "
                + "from tbl_export_task"
                + whereSql
                + " order by created_at desc, id desc limit ? offset ?";

        List<Object> queryArgs = new ArrayList<>(whereArgs);
        queryArgs.add(safeSize);
        queryArgs.add(offset);

        List<ExportTaskResponse> items = jdbcTemplate.query(querySql, rs -> {
            List<ExportTaskResponse> rows = new ArrayList<>();
            while (rs.next()) {
                rows.add(toResponse(fromResultSet(rs)));
            }
            return rows;
        }, queryArgs.toArray());

        PageResponse<ExportTaskResponse> response = new PageResponse<>();
        response.setPage(safePage);
        response.setSize(safeSize);
        response.setTotal(total == null ? 0L : total);
        response.setItems(items);
        return response;
    }

    /**
     * 获取导出文件的下载路径
      * <p>校验任务状态，确保文件存在后返回路径</p>
     */
    public Path getDownloadPath(Integer taskId) {
        ExportTask task = findTask(taskId);
        if (!"COMPLETED".equals(task.getStatus()) || task.getFilePath() == null || task.getFilePath().isBlank()) {
            throw ICVAnalysisException.BAD_REQUEST.with("导出任务尚未完成");
        }

        Path path = Path.of(task.getFilePath());
        if (!Files.exists(path)) {
            throw ICVAnalysisException.NOT_FOUND.with("导出文件不存在");
        }
        return path;
    }

    /** 插入导出任务记录到数据库，返回自增主键 */
    private Integer insertTask(Integer userId, ExportTaskCreateRequest request) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        String sql = "insert into tbl_export_task (user_id, data_type, dataset, export_mode, task_name, status, source_table, time_column, requested_fields, filters_json, start_time, end_time, created_at, updated_at) values (?, ?, ?, ?, ?, 'PENDING', ?, ?, ?, ?, ?, ?, now(), now())";
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            statement.setInt(1, userId);
            statement.setString(2, request.getDataType().toLowerCase(Locale.ROOT));
            statement.setString(3, request.getDataset());
            statement.setString(4, request.getMode());
            statement.setString(5, request.getTaskName());
            statement.setString(6, request.getSourceTable());
            statement.setString(7, request.getTimeColumn());
            statement.setString(8, String.join(",", request.getFields()));
            statement.setString(9, toJson(request.getFilters()));
            statement.setTimestamp(10, request.getStartTime() == null ? null : Timestamp.valueOf(request.getStartTime()));
            statement.setTimestamp(11, request.getEndTime() == null ? null : Timestamp.valueOf(request.getEndTime()));
            return statement;
        }, keyHolder);

        Number key = keyHolder.getKey();
        if (key == null) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("创建导出任务失败");
        }
        return key.intValue();
    }

    /** 根据任务 ID 查询导出任务，不存在则抛出 NOT_FOUND 异常 */
    private ExportTask findTask(Integer taskId) {
        ExportTask task = jdbcTemplate.query(
            "select id, user_id, data_type, dataset, export_mode, task_name, status, source_table, time_column, requested_fields, filters_json, start_time, end_time, file_name, file_path, error_message, created_at, updated_at, finished_at from tbl_export_task where id = ? limit 1",
            rs -> rs.next() ? fromResultSet(rs) : null,
                taskId);
        if (task == null) {
            throw ICVAnalysisException.NOT_FOUND.with("导出任务不存在");
        }
        return task;
    }

        private ExportTask fromResultSet(java.sql.ResultSet rs) throws java.sql.SQLException {
        return ExportTask.create()
            .setId(rs.getInt("id"))
            .setUserId(rs.getInt("user_id"))
            .setDataType(rs.getString("data_type"))
            .setDataset(rs.getString("dataset"))
            .setExportMode(rs.getString("export_mode"))
            .setTaskName(rs.getString("task_name"))
            .setStatus(rs.getString("status"))
            .setSourceTable(rs.getString("source_table"))
            .setTimeColumn(rs.getString("time_column"))
            .setRequestedFields(rs.getString("requested_fields"))
            .setFiltersJson(rs.getString("filters_json"))
            .setStartTime(toLocalDateTime(rs.getTimestamp("start_time")))
            .setEndTime(toLocalDateTime(rs.getTimestamp("end_time")))
            .setFileName(rs.getString("file_name"))
            .setFilePath(rs.getString("file_path"))
            .setErrorMessage(rs.getString("error_message"))
            .setCreatedAt(toLocalDateTime(rs.getTimestamp("created_at")))
            .setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")))
                .setFinishedAt(toLocalDateTime(rs.getTimestamp("finished_at")));
        }

    /** 将导出任务实体转换为响应 DTO */
    private ExportTaskResponse toResponse(ExportTask task) {
        ExportTaskResponse response = new ExportTaskResponse();
        response.setId(task.getId());
        response.setUserId(task.getUserId());
        response.setTaskName(task.getTaskName());
        response.setDataType(task.getDataType());
        response.setDataset(task.getDataset());
        response.setMode(task.getExportMode());
        response.setStatus(task.getStatus());
        response.setFields(parseFields(task.getRequestedFields()));
        response.setFilters(parseFilters(task.getFiltersJson()));
        response.setSourceTable(task.getSourceTable());
        response.setTimeColumn(task.getTimeColumn());
        response.setStartTime(task.getStartTime());
        response.setEndTime(task.getEndTime());
        response.setFileName(task.getFileName());
        response.setDownloadUrl(task.getFileName() == null ? null : "/exports/tasks/" + task.getId() + "/download");
        response.setErrorMessage(task.getErrorMessage());
        response.setCreatedAt(task.getCreatedAt());
        response.setUpdatedAt(task.getUpdatedAt());
        response.setFinishedAt(task.getFinishedAt());
        return response;
    }

    /** 将逗号分隔的字段字符串解析为列表 */
    private List<String> parseFields(String requestedFields) {
        if (requestedFields == null || requestedFields.isBlank()) {
            return List.of();
        }
        return Arrays.stream(requestedFields.split(","))
                .map(String::trim)
                .filter(field -> !field.isBlank())
                .toList();
    }

    /** Timestamp 转 LocalDateTime 的工具方法，null 安全 */
    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private String normalizeDataset(ExportTaskCreateRequest request) {
        String dataset = request.getDataset();
        if (dataset != null && !dataset.isBlank()) {
            return dataset.toLowerCase(Locale.ROOT);
        }

        return switch (request.getDataType().toLowerCase(Locale.ROOT)) {
            case "gnss" -> "gnss.data";
            case "lidar" -> "lidar.scan";
            case "mmwave" -> "mmwave.object";
            default -> throw ICVAnalysisException.BAD_REQUEST.with("不支持的数据类型: " + request.getDataType());
        };
    }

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

    private String toJson(Map<String, Object> filters) {
        Map<String, Object> safeFilters = filters == null ? Map.of() : filters;
        try {
            return objectMapper.writeValueAsString(safeFilters);
        } catch (JsonProcessingException exception) {
            throw ICVAnalysisException.BAD_REQUEST.with("筛选条件格式错误");
        }
    }

    private Map<String, Object> parseFilters(String filtersJson) {
        if (filtersJson == null || filtersJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(filtersJson, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (JsonProcessingException exception) {
            return Map.of();
        }
    }
}