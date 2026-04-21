package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import fun.turou.icvanalysis.payload.LaserLidarImportResponse;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarPointResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.ILaserLidarService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/lidar/laser")
@RequiredArgsConstructor
@SaCheckLogin
public class LaserLidarController {
    private final ILaserLidarService lidarService;

    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @SaCheckPermission("laser:import")
    public CommonResponse<LaserLidarImportResponse> importPcap(
            @RequestParam("pcapFile") MultipartFile pcapFile,
            @RequestParam(value = "downsampleRatio", defaultValue = "1")
            @Min(value = 1, message = "downsampleRatio 必须 >= 1") Integer downsampleRatio) {
        return CommonResponse.success(lidarService.importFromPcap(pcapFile, downsampleRatio));
    }

    @GetMapping("/scans/{scanId}")
    public CommonResponse<LaserLidarScanResponse> getScan(
            @PathVariable("scanId") @Min(1) Integer scanId) {
        return CommonResponse.success(lidarService.getScan(scanId));
    }

    @GetMapping("/scans")
    public CommonResponse<PageResponse<LaserLidarScanResponse>> listScans(
            @RequestParam(value = "captureFile", required = false) String captureFile,
            @RequestParam(value = "startTime", required = false) Double startTime,
            @RequestParam(value = "endTime", required = false) Double endTime,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(lidarService.listScans(captureFile, startTime, endTime, page, size));
    }

    @GetMapping("/frames")
    public CommonResponse<PageResponse<LaserLidarFrameResponse>> listFrames(
            @RequestParam("scanId") @Min(1) Integer scanId,
            @RequestParam(value = "frameIndexStart", required = false) @Min(0) Integer frameIndexStart,
            @RequestParam(value = "frameIndexEnd", required = false) @Min(0) Integer frameIndexEnd,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(lidarService.listFrames(scanId, frameIndexStart, frameIndexEnd, page, size));
    }

    @GetMapping("/points")
    public CommonResponse<PageResponse<LaserLidarPointResponse>> listPoints(
            @RequestParam(value = "scanId", required = false) @Min(1) Integer scanId,
            @RequestParam(value = "frameId", required = false) @Min(1) Integer frameId,
            @RequestParam(value = "startTime", required = false) Double startTime,
            @RequestParam(value = "endTime", required = false) Double endTime,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "100") @Min(1) @Max(5000) Integer size) {
        return CommonResponse.success(lidarService.listPoints(scanId, frameId, startTime, endTime, page, size));
    }
}
