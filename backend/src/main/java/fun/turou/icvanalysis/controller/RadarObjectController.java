package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.PageResponse;
import fun.turou.icvanalysis.payload.radar.RadarDataQueryRequest;
import fun.turou.icvanalysis.payload.radar.RadarObjectResponse;
import fun.turou.icvanalysis.service.RadarObjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/radar/objects")
@RequiredArgsConstructor
public class RadarObjectController {

    private final RadarObjectService radarObjectService;

    @GetMapping
    public CommonResponse<PageResponse<RadarObjectResponse>> query(@Valid RadarDataQueryRequest request) {
        return CommonResponse.success(radarObjectService.query(request));
    }

    @GetMapping("/count")
    public CommonResponse<Long> count(@RequestParam String sessionId) {
        return CommonResponse.success(radarObjectService.countBySessionId(sessionId));
    }
}
