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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

/**
 * 激光雷达控制器
 */
@Validated
@RestController
@RequestMapping("/lidar/laser")
@RequiredArgsConstructor
@SaCheckLogin
public class LaserLidarController {
    private final ILaserLidarService lidarImportService;

    /**
     * 导入数据
     *
     * @param pcapFile   上传的 PCAP 文件
     * @param maxPackets 可选参数，限制导入的最大数据包数量，默认为 1000
     * @return 导入结果响应
     */
    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @SaCheckPermission("laser:import")
    public CommonResponse<LaserLidarImportResponse> importPcap(
            @RequestParam("pcapFile") MultipartFile pcapFile,
            @RequestParam(value = "maxPackets", required = false) @Min(value = 1, message = "maxPackets 必须大于 0") Integer maxPackets,
            @RequestParam(value = "samplingRatio", defaultValue = "1") @Min(value = 1, message = "samplingRatio 必须大于 0") Integer samplingRatio) {
        return CommonResponse.success(lidarImportService.importFromPcap(pcapFile, maxPackets, samplingRatio));
    }

    /**
     * 查询扫描记录详情
     * @param scanId
     * @return
     */
    @GetMapping("/scans/{scanId}")
    public CommonResponse<LaserLidarScanResponse> getScan(@PathVariable("scanId") @Min(1) Integer scanId) {
        return CommonResponse.success(lidarImportService.getScan(scanId));
    }

    /**
     * 查询扫描记录列表
     * @param captureFile
     * @param startTime
     * @param endTime
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/scans")
    public CommonResponse<PageResponse<LaserLidarScanResponse>> listScans(
            @RequestParam(value = "captureFile", required = false) String captureFile,
            @RequestParam(value = "startTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(value = "endTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(lidarImportService.listScans(captureFile, startTime, endTime, page, size));
    }

    /**
     * 查询扫描记录帧列表
     * @param scanId
     * @param frameIndexStart
     * @param frameIndexEnd
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/frames")
    public CommonResponse<PageResponse<LaserLidarFrameResponse>> listFrames(
            @RequestParam("scanId") @Min(1) Integer scanId,
            @RequestParam(value = "frameIndexStart", required = false) @Min(0) Integer frameIndexStart,
            @RequestParam(value = "frameIndexEnd", required = false) @Min(0) Integer frameIndexEnd,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(lidarImportService.listFrames(scanId, frameIndexStart, frameIndexEnd, page, size));
    }

    /**
     * 查询扫描记录点列表
     * @param scanId
     * @param frameId
     * @param channelIndex
     * @param startTime
     * @param endTime
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/points")
    public CommonResponse<PageResponse<LaserLidarPointResponse>> listPoints(
            @RequestParam(value = "scanId", required = false) @Min(1) Integer scanId,
            @RequestParam(value = "frameId", required = false) @Min(1) Integer frameId,
            @RequestParam(value = "channelIndex", required = false) @Min(0) @Max(31) Integer channelIndex,
            @RequestParam(value = "startTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(value = "endTime", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "100") @Min(1) @Max(5000) Integer size) {
        return CommonResponse.success(
                lidarImportService.listPoints(scanId, frameId, channelIndex, startTime, endTime, page, size));
    }
}
