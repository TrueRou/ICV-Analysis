package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import fun.turou.icvanalysis.payload.MillimeterWaveLidarImportResponse;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.MillimeterWaveLidarFrameResponse;
import fun.turou.icvanalysis.payload.common.MillimeterWaveLidarScanResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.IMillimeterWaveLidarService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;

/**
 * 毫米波雷达控制器
 */
@RestController
@RequestMapping("/lidar/mw")
@RequiredArgsConstructor
@SaCheckLogin
public class MillimeterWaveLidarController {

    private final IMillimeterWaveLidarService millimeterWaveLidarService;

    /**
     * 导入数据
     *
     * @param file         上传的.bin/.log/.txt文件
     * @param sensorId     传感器ID，如0
     */
    @PostMapping("/import")
    @SaCheckPermission("mmwave:import")
    public CommonResponse<MillimeterWaveLidarImportResponse> importFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sensorId", defaultValue = "0") int sensorId,
            @RequestParam(value = "samplingRatio", defaultValue = "1") int samplingRatio) {
        return CommonResponse.success(millimeterWaveLidarService.importData(file, sensorId, samplingRatio));
    }

    /**
     * 分页查询扫描记录
     */
    @GetMapping("/scans")
    public CommonResponse<PageResponse<MillimeterWaveLidarScanResponse>> listScans(
            @RequestParam(required = false) String fileName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        return CommonResponse.success(millimeterWaveLidarService.listScans(fileName, startTime, endTime, page, size));
    }

    /**
     * 分页查询帧（目标对象）数据
     *
     * @param scanId 扫描记录ID
     */
    @GetMapping("/frames")
    public CommonResponse<PageResponse<MillimeterWaveLidarFrameResponse>> listFrames(
            @RequestParam Integer scanId,
            @RequestParam(required = false) Integer measCounterStart,
            @RequestParam(required = false) Integer measCounterEnd,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        return CommonResponse.success(millimeterWaveLidarService.listFrames(scanId, measCounterStart, measCounterEnd, page, size));
    }
}
