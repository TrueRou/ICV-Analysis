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

/**
 * 机械激光雷达数据控制器。
 *
 * <p>提供导入 PCAP、查询扫描、帧与点数据的 HTTP 接口。</p>
 */
@Validated
@RestController
@RequestMapping("/lidar/laser")
@RequiredArgsConstructor
@SaCheckLogin
public class LaserLidarController {
    private final ILaserLidarService lidarService;

    /**
     * 导入激光雷达 PCAP 文件。
     *
     * @param pcapFile 上传的 PCAP 文件
     * @param downsampleRatio 下采样比例（>= 1）
     * @return 导入结果
     */
    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @SaCheckPermission("laser:import")
    public CommonResponse<LaserLidarImportResponse> importPcap(
            @RequestParam("pcapFile") MultipartFile pcapFile,
            @RequestParam(value = "downsampleRatio", defaultValue = "1")
            @Min(value = 1, message = "downsampleRatio 必须 >= 1") Integer downsampleRatio) {
        return CommonResponse.success(lidarService.importFromPcap(pcapFile, downsampleRatio));
    }

    /**
     * 按扫描 ID 查询单条扫描记录。
     *
     * @param scanId 扫描 ID
     * @return 扫描信息
     */
    @GetMapping("/scans/{scanId}")
    public CommonResponse<LaserLidarScanResponse> getScan(
            @PathVariable("scanId") @Min(1) Integer scanId) {
        return CommonResponse.success(lidarService.getScan(scanId));
    }

    /**
     * 分页查询扫描记录。
     *
     * @param captureFile 抓包文件名（可选）
     * @param startTime 开始时间（可选）
     * @param endTime 结束时间（可选）
     * @param page 页码（从 1 开始）
     * @param size 每页条数
     * @return 扫描分页结果
     */
    @GetMapping("/scans")
    public CommonResponse<PageResponse<LaserLidarScanResponse>> listScans(
            @RequestParam(value = "captureFile", required = false) String captureFile,
            @RequestParam(value = "startTime", required = false) Double startTime,
            @RequestParam(value = "endTime", required = false) Double endTime,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(lidarService.listScans(captureFile, startTime, endTime, page, size));
    }

    /**
     * 分页查询指定扫描下的帧数据。
     *
     * @param scanId 扫描 ID
     * @param frameIndexStart 起始帧序号（可选）
     * @param frameIndexEnd 结束帧序号（可选）
     * @param page 页码（从 1 开始）
     * @param size 每页条数
     * @return 帧分页结果
     */
    @GetMapping("/frames")
    public CommonResponse<PageResponse<LaserLidarFrameResponse>> listFrames(
            @RequestParam("scanId") @Min(1) Integer scanId,
            @RequestParam(value = "frameIndexStart", required = false) @Min(0) Integer frameIndexStart,
            @RequestParam(value = "frameIndexEnd", required = false) @Min(0) Integer frameIndexEnd,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(lidarService.listFrames(scanId, frameIndexStart, frameIndexEnd, page, size));
    }

    /**
     * 分页查询点云点数据。
     *
     * @param scanId 扫描 ID（可选）
     * @param frameId 帧 ID（可选）
     * @param startTime 开始时间（可选）
     * @param endTime 结束时间（可选）
     * @param page 页码（从 1 开始）
     * @param size 每页条数
     * @return 点数据分页结果
     */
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
