package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.payload.ExportTaskCreateRequest;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.ExportTaskResponse;
import fun.turou.icvanalysis.service.ExportTaskService;
import fun.turou.icvanalysis.service.IUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 数据导出任务控制器
 * <p>提供创建导出任务、查询任务状态、下载导出文件等接口</p>
 */
@RestController
@RequestMapping("/exports")
@RequiredArgsConstructor
public class ExportTaskController {
    private final IUserService userService;
    private final ExportTaskService exportTaskService;

    /**
     * 创建数据导出任务
     * <p>异步执行导出，返回任务信息供后续轮询状态</p>
     */
    @PostMapping("/tasks")
    public CommonResponse<ExportTaskResponse> createTask(
            @RequestBody @Valid ExportTaskCreateRequest request,
            HttpServletRequest httpReq,
            HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(exportTaskService.createTask(currentUser, request));
    }

    /**
     * 查询导出任务详情
     *
     * @param taskId 导出任务 ID
     */
    @GetMapping("/tasks/{taskId}")
    public CommonResponse<ExportTaskResponse> getTask(
            @PathVariable Integer taskId,
            HttpServletRequest httpReq,
            HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(exportTaskService.getTask(taskId, currentUser));
    }

    /**
     * 下载导出任务生成的 CSV 文件
     * <p>任务状态为 COMPLETED 时才可下载</p>
     *
     * @param taskId 导出任务 ID
     */
    @GetMapping("/tasks/{taskId}/download")
    public ResponseEntity<Resource> downloadTaskFile(
            @PathVariable Integer taskId,
            HttpServletRequest httpReq,
            HttpServletResponse httpResp) throws IOException {
        User currentUser = userService.auth(httpReq, httpResp, false);
        Path path = exportTaskService.getDownloadPath(taskId, currentUser);
        Resource resource = new FileSystemResource(path);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + path.getFileName() + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .contentLength(Files.size(path))
                .body(resource);
    }
}