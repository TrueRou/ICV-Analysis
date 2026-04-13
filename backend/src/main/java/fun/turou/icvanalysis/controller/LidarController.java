package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.LaserLidarImportResponse;
import fun.turou.icvanalysis.service.ILaserLidarService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * LiDAR 数据控制器
 */
@Validated
@RestController
@RequestMapping("/lidar")
@RequiredArgsConstructor
public class LidarController {
    private final ILaserLidarService lidarImportService;

    /**
     * 从 PCAP 文件导入 LiDAR 数据
     *
     * @param pcapFile   上传的 PCAP 文件
     * @param maxPackets 可选参数，限制导入的最大数据包数量，默认为 1000
     * @return 导入结果响应
     */
    @PostMapping(value = "/laser/import", consumes = "multipart/form-data")
    public CommonResponse<LaserLidarImportResponse> importPcap(
            @RequestParam("pcapFile") MultipartFile pcapFile,
            @RequestParam(value = "maxPackets", required = false) @Min(value = 1, message = "maxPackets 必须大于 0") Integer maxPackets) {
        return CommonResponse.success(lidarImportService.importFromPcap(pcapFile, maxPackets));
    }
}
