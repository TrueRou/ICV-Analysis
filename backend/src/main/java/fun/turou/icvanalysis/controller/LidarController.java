package fun.turou.icvanalysis.controller;

import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.LidarImportResponse;
import fun.turou.icvanalysis.service.ILidarImportService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/lidar")
@RequiredArgsConstructor
public class LidarController {
    private final ILidarImportService lidarImportService;

    @PostMapping(value = "/import", consumes = "multipart/form-data")
    public CommonResponse<LidarImportResponse> importPcap(
            @RequestParam("pcapFile") MultipartFile pcapFile,
            @RequestParam(value = "maxPackets", required = false) @Min(value = 1, message = "maxPackets 必须大于 0") Integer maxPackets) {
        return CommonResponse.success(lidarImportService.importFromPcap(pcapFile, maxPackets));
    }
}
