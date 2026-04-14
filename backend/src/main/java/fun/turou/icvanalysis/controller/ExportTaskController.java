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

@RestController
@RequestMapping("/exports")
@RequiredArgsConstructor
public class ExportTaskController {
    private final IUserService userService;
    private final ExportTaskService exportTaskService;

    @PostMapping("/tasks")
    public CommonResponse<ExportTaskResponse> createTask(
            @RequestBody @Valid ExportTaskCreateRequest request,
            HttpServletRequest httpReq,
            HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(exportTaskService.createTask(currentUser, request));
    }

    @GetMapping("/tasks/{taskId}")
    public CommonResponse<ExportTaskResponse> getTask(
            @PathVariable Integer taskId,
            HttpServletRequest httpReq,
            HttpServletResponse httpResp) {
        User currentUser = userService.auth(httpReq, httpResp, false);
        return CommonResponse.success(exportTaskService.getTask(taskId, currentUser));
    }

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