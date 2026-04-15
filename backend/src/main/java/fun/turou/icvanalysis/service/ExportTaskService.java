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

/**
 * 数据导出任务服务
 * <p>负责导出任务的创建、查询、文件下载路径获取等业务逻辑</p>
 */
@Service
@RequiredArgsConstructor
public class ExportTaskService {
    private final JdbcTemplate jdbcTemplate;
    private final AuthorizationService authorizationService;
    private final ExportTaskWorker exportTaskWorker;

    /**
     * 创建导出任务
     * <p>校验权限后插入任务记录，并异步触发数据导出</p>
     */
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

    /**
     * 查询导出任务详情
     * <p>仅任务创建者或拥有 user:manage 权限的用户可查看</p>
     */
    public ExportTaskResponse getTask(Integer taskId, User currentUser) {
        ExportTask task = findTask(taskId);
        if (!task.getUserId().equals(currentUser.getId())
                && !authorizationService.hasPermission(currentUser.getId(), "user:manage")) {
            throw ICVAnalysisException.FORBIDDEN.with("没有权限查看该导出任务");
        }
        return toResponse(task);
    }

    /**
     * 获取导出文件的下载路径
     * <p>校验权限和任务状态，确保文件存在后返回路径</p>
     */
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

    /** 插入导出任务记录到数据库，返回自增主键 */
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

    /** 根据任务 ID 查询导出任务，不存在则抛出 NOT_FOUND 异常 */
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

    /** 将导出任务实体转换为响应 DTO */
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

    /** 根据数据类型解析对应的导出权限编码 */
    private String resolvePermissionCode(String dataType) {
        return switch (dataType.toLowerCase(Locale.ROOT)) {
            case "gnss" -> "report:export:gnss";
            case "lidar" -> "report:export:lidar";
            case "mmwave" -> "report:export:mmwave";
            default -> throw ICVAnalysisException.BAD_REQUEST.with("不支持的数据类型: " + dataType);
        };
    }

    /** Timestamp 转 LocalDateTime 的工具方法，null 安全 */
    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}