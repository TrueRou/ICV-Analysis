package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.ExportTask;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.payload.ExportTaskCreateRequest;
import fun.turou.icvanalysis.payload.common.ExportTaskResponse;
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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ExportTaskService {
    private final JdbcTemplate jdbcTemplate;
    private final AuthorizationService authorizationService;
    private final ExportTaskWorker exportTaskWorker;

    public ExportTaskResponse createTask(User currentUser, ExportTaskCreateRequest request) {
        String permissionCode = resolvePermissionCode(request.getDataType());
        authorizationService.requirePermission(currentUser.getId(), "report:export");
        authorizationService.requirePermission(currentUser.getId(), permissionCode);

        String sourceTable = request.getSourceTable();
        String timeColumn = request.getTimeColumn();
        if (sourceTable == null || sourceTable.isBlank()) {
            sourceTable = switch (request.getDataType().toLowerCase(Locale.ROOT)) {
                case "gnss" -> "tbl_gnss_data";
                case "lidar" -> "tbl_lidar_point";
                default -> sourceTable;
            };
        }
        if (timeColumn == null || timeColumn.isBlank()) {
            timeColumn = switch (request.getDataType().toLowerCase(Locale.ROOT)) {
                case "gnss" -> "timestamp";
                case "lidar" -> "packet_utc_time";
                default -> timeColumn;
            };
        }

        request.setSourceTable(sourceTable);
        request.setTimeColumn(timeColumn);

        Integer taskId = insertTask(currentUser.getId(), request);
        exportTaskWorker.processTask(taskId, request);
        return getTask(taskId, currentUser);
    }

    public ExportTaskResponse getTask(Integer taskId, User currentUser) {
        ExportTask task = findTask(taskId);
        if (!task.getUserId().equals(currentUser.getId())
                && !authorizationService.hasPermission(currentUser.getId(), "user:manage")) {
            throw ICVAnalysisException.FORBIDDEN.with("没有权限查看该导出任务");
        }
        return toResponse(task);
    }

    public Path getDownloadPath(Integer taskId, User currentUser) {
        ExportTask task = findTask(taskId);
        if (!task.getUserId().equals(currentUser.getId())
                && !authorizationService.hasPermission(currentUser.getId(), "user:manage")) {
            throw ICVAnalysisException.FORBIDDEN.with("没有权限下载该导出文件");
        }
        if (!"COMPLETED".equals(task.getStatus()) || task.getFilePath() == null || task.getFilePath().isBlank()) {
            throw ICVAnalysisException.BAD_REQUEST.with("导出任务尚未完成");
        }

        Path path = Path.of(task.getFilePath());
        if (!Files.exists(path)) {
            throw ICVAnalysisException.NOT_FOUND.with("导出文件不存在");
        }
        return path;
    }

    private Integer insertTask(Integer userId, ExportTaskCreateRequest request) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        String sql = "insert into tbl_export_task (user_id, data_type, task_name, status, source_table, time_column, requested_fields, start_time, end_time, created_at, updated_at) values (?, ?, ?, 'PENDING', ?, ?, ?, ?, ?, now(), now())";
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            statement.setInt(1, userId);
            statement.setString(2, request.getDataType().toLowerCase(Locale.ROOT));
            statement.setString(3, request.getTaskName());
            statement.setString(4, request.getSourceTable());
            statement.setString(5, request.getTimeColumn());
            statement.setString(6, String.join(",", request.getFields()));
            statement.setTimestamp(7, Timestamp.valueOf(request.getStartTime()));
            statement.setTimestamp(8, Timestamp.valueOf(request.getEndTime()));
            return statement;
        }, keyHolder);

        Number key = keyHolder.getKey();
        if (key == null) {
            throw ICVAnalysisException.INTERNAL_SERVER_ERROR.with("创建导出任务失败");
        }
        return key.intValue();
    }

    private ExportTask findTask(Integer taskId) {
        ExportTask task = jdbcTemplate.query(
                "select id, user_id, data_type, task_name, status, source_table, time_column, requested_fields, start_time, end_time, file_name, file_path, error_message, created_at, updated_at, finished_at from tbl_export_task where id = ? limit 1",
                rs -> rs.next() ? ExportTask.create()
                        .setId(rs.getInt("id"))
                        .setUserId(rs.getInt("user_id"))
                        .setDataType(rs.getString("data_type"))
                        .setTaskName(rs.getString("task_name"))
                        .setStatus(rs.getString("status"))
                        .setSourceTable(rs.getString("source_table"))
                        .setTimeColumn(rs.getString("time_column"))
                        .setRequestedFields(rs.getString("requested_fields"))
                        .setStartTime(toLocalDateTime(rs.getTimestamp("start_time")))
                        .setEndTime(toLocalDateTime(rs.getTimestamp("end_time")))
                        .setFileName(rs.getString("file_name"))
                        .setFilePath(rs.getString("file_path"))
                        .setErrorMessage(rs.getString("error_message"))
                        .setCreatedAt(toLocalDateTime(rs.getTimestamp("created_at")))
                        .setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")))
                        .setFinishedAt(toLocalDateTime(rs.getTimestamp("finished_at")))
                        : null,
                taskId);
        if (task == null) {
            throw ICVAnalysisException.NOT_FOUND.with("导出任务不存在");
        }
        return task;
    }

    private ExportTaskResponse toResponse(ExportTask task) {
        ExportTaskResponse response = new ExportTaskResponse();
        response.setId(task.getId());
        response.setUserId(task.getUserId());
        response.setTaskName(task.getTaskName());
        response.setDataType(task.getDataType());
        response.setStatus(task.getStatus());
        response.setFields(parseFields(task.getRequestedFields()));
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

    private List<String> parseFields(String requestedFields) {
        if (requestedFields == null || requestedFields.isBlank()) {
            return List.of();
        }
        return Arrays.stream(requestedFields.split(","))
                .map(String::trim)
                .filter(field -> !field.isBlank())
                .toList();
    }

    private String resolvePermissionCode(String dataType) {
        return switch (dataType.toLowerCase(Locale.ROOT)) {
            case "gnss" -> "report:export:gnss";
            case "lidar" -> "report:export:lidar";
            case "mmwave" -> "report:export:mmwave";
            default -> throw ICVAnalysisException.BAD_REQUEST.with("不支持的数据类型: " + dataType);
        };
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}