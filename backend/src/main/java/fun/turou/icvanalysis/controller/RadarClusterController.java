package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.RadarClusterResponse;
import fun.turou.icvanalysis.payload.radar.RadarDataQueryRequest;
import fun.turou.icvanalysis.service.RadarClusterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/radar/clusters")
@RequiredArgsConstructor
public class RadarClusterController {

    private final RadarClusterService radarClusterService;

    @GetMapping
    public CommonResponse<PageResponse<RadarClusterResponse>> query(@Valid RadarDataQueryRequest request) {
        return CommonResponse.success(radarClusterService.query(request));
    }

    @GetMapping("/count")
    public CommonResponse<Long> count(@RequestParam String sessionId) {
        return CommonResponse.success(radarClusterService.countBySessionId(sessionId));
    }
}
