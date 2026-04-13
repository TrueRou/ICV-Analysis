package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.entity.DataSession;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.DataSessionCreateRequest;
import fun.turou.icvanalysis.payload.radar.DataSessionResponse;
import fun.turou.icvanalysis.service.DataSessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class DataSessionController {

    private final DataSessionService dataSessionService;

    @PostMapping
    public CommonResponse<DataSession> create(@Valid @RequestBody DataSessionCreateRequest request) {
        return CommonResponse.success(dataSessionService.create(request));
    }

    @GetMapping("/{id}")
    public CommonResponse<DataSessionResponse> getById(@PathVariable String id) {
        return CommonResponse.success(dataSessionService.getById(id));
    }

    @GetMapping
    public CommonResponse<PageResponse<DataSessionResponse>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sensorType) {
        return CommonResponse.success(dataSessionService.list(page, size, sensorType));
    }

    @GetMapping("/all")
    public CommonResponse<List<DataSessionResponse>> listAll() {
        return CommonResponse.success(dataSessionService.listAll());
    }

    @DeleteMapping("/{id}")
    public CommonResponse<Void> delete(@PathVariable String id) {
        dataSessionService.delete(id);
        return CommonResponse.success("Session deleted", null);
    }
}
