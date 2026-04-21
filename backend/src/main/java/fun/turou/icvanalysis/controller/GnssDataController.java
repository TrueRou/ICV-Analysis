package fun.turou.icvanalysis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckLogin;
import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.payload.GnssParseResult;
import fun.turou.icvanalysis.payload.common.CommonResponse;
import fun.turou.icvanalysis.payload.common.PageResponse;
import fun.turou.icvanalysis.service.IGnssDataService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GNSS数据控制器
 *
 * @author hby
 * @since 2026-04-14
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/gnss")
@SaCheckLogin
@Validated
public class GnssDataController {

    private final IGnssDataService gnssDataService;

    /**
     * 上传并解析GNSS数据文件
     *
     * @param file GNSS数据文件
     * @return 解析结果（包含统计信息）
     */
    @PostMapping("/upload")
    @SaCheckPermission("gnss:import")
    public CommonResponse<GnssParseResult> uploadGnssFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return CommonResponse.error(ICVAnalysisException.BAD_REQUEST.with("文件不能为空"));
        }

        try {
            GnssParseResult result = gnssDataService.parseAndSave(file);
            log.info("文件解析完成: {}, 总行数={}, 成功={}, 失败={}, 重复={}, 保存={}",
                result.getFilename(),
                result.getTotalLines(),
                result.getSuccessCount(),
                result.getFailedCount(),
                result.getDuplicateCount(),
                result.getSavedCount());
            return CommonResponse.success(result);
        } catch (ICVAnalysisException e) {
            log.error("解析GNSS文件失败", e);
            return CommonResponse.error(e);
        } catch (IOException e) {
            log.error("解析GNSS文件失败", e);
            return CommonResponse.error(ICVAnalysisException.INTERNAL_SERVER_ERROR.with("文件解析失败: " + e.getMessage()));
        }
    }

    /**
     * 获取所有GNSS数据
     *
     * @return GNSS数据列表
     */
    @GetMapping("/data")
    public CommonResponse<List<GnssData>> listAll() {
        List<GnssData> dataList = gnssDataService.listAll();
        return CommonResponse.success(dataList);
    }

    @GetMapping("/data/paged")
    public CommonResponse<PageResponse<GnssData>> listPaged(
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(1000) Integer size) {
        return CommonResponse.success(gnssDataService.listPaged(startTime, endTime, page, size));
    }

    @GetMapping("/data/count")
    public CommonResponse<Long> count() {
        return CommonResponse.success(gnssDataService.count());
    }

    /**
     * 根据ID获取GNSS数据
     *
     * @param id 数据ID
     * @return GNSS数据
     */
    @GetMapping("/data/{id}")
    public CommonResponse<GnssData> getById(@PathVariable Integer id) {
        GnssData data = gnssDataService.getById(id);
        if (data == null) {
            return CommonResponse.error(ICVAnalysisException.NOT_FOUND.with("数据不存在"));
        }
        return CommonResponse.success(data);
    }

    /**
     * 根据时间范围查询GNSS数据
     *
      * @param startTime 开始时间 (推荐 ISO 8601，如 2026-04-15T10:30:00)
      * @param endTime 结束时间 (推荐 ISO 8601，如 2026-04-15T11:30:00)
     * @return GNSS数据列表
     */
    @GetMapping("/data/range")
    public CommonResponse<List<GnssData>> listByTimeRange(
            @RequestParam String startTime,
            @RequestParam String endTime) {
        List<GnssData> dataList = gnssDataService.listByTimeRange(startTime, endTime);
        return CommonResponse.success(dataList);
    }

    /**
     * 删除所有GNSS数据
     *
     * @return 删除结果
     */
    @DeleteMapping("/data")
    @SaCheckPermission("gnss:delete")
    public CommonResponse<Map<String, Object>> deleteAll() {
        int count = gnssDataService.deleteAll();

        Map<String, Object> result = new HashMap<>();
        result.put("deletedCount", count);

        return CommonResponse.success(result);
    }

    /**
     * 获取按分钟降采样的GNSS时间戳列表
     *
     * @return ISO 8601 时间戳字符串列表
     */
    @GetMapping("/data/timestamps")
    public CommonResponse<List<String>> listTimestamps() {
        List<String> formatted = gnssDataService.listDistinctTimestampsByMinute().stream()
                .map(t -> t.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .toList();
        return CommonResponse.success(formatted);
    }

}
