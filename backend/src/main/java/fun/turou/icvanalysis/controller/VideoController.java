package fun.turou.icvanalysis.controller;

import com.mybatisflex.core.query.QueryWrapper;
import fun.turou.icvanalysis.entity.VideoFileRecord;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
import fun.turou.icvanalysis.mapper.VideoFileRecordMapper;
import fun.turou.icvanalysis.mapper.VideoFrameRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 视频文件控制器
 *
 * <p>提供已上传视频文件列表的查询接口，以及基于时间段的帧数据查询接口。</p>
 */
@Slf4j
@RestController
@RequestMapping("/video")
@RequiredArgsConstructor
public class VideoController {

    private final VideoFileRecordMapper videoFileMapper;
    private final VideoFrameRecordMapper videoFrameMapper;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /**
     * 获取已上传的视频文件列表。
     */
    @GetMapping("/files")
    public ResponseEntity<?> getFileList() {
        try {
            QueryWrapper query = QueryWrapper.create().orderBy("upload_time", false);
            List<VideoFileRecord> files = videoFileMapper.selectListByQuery(query);
            List<Map<String, Object>> fileList = files.stream().map(this::convertToMap).toList();
            return ResponseEntity.ok(Map.of("success", true, "data", fileList, "total", files.size()));
        } catch (Exception e) {
            log.error("获取文件列表失败", e);
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    /**
     * 获取有帧数据的日期列表（用于时间段回放的日期选择器）。
     * 返回格式：["2026-04-23", "2026-04-24", ...]
     */
    @GetMapping("/dates")
    public ResponseEntity<?> getAvailableDates() {
        try {
            List<String> dates = videoFrameMapper.selectDistinctDates();
            return ResponseEntity.ok(Map.of("success", true, "data", dates));
        } catch (Exception e) {
            log.error("获取可用日期列表失败", e);
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    /**
     * 获取指定日期的时间段切片列表（每段2分钟）。
     * 返回格式：[{startTime, endTime, label, frameCount, cameraId}, ...]
     *
     * @param date 日期字符串，格式 yyyy-MM-dd
     */
    @GetMapping("/time-slots")
    public ResponseEntity<?> getTimeSlots(@RequestParam String date) {
        try {
            // 1. 查询该日期下各正前摄像头的帧数统计
            List<Map<String, Object>> cameraStats = videoFrameMapper.selectCameraFrameCountByDate(date);
            if (cameraStats == null || cameraStats.isEmpty()) {
                return ResponseEntity.ok(Map.of("success", true, "data", List.of()));
            }

            // 取帧数最多的正前摄像头作为主摄像头
            @SuppressWarnings("unchecked")
            String mainCameraId = (String) cameraStats.getFirst().get("camera_id");
            if (mainCameraId == null || mainCameraId.isBlank()) {
                return ResponseEntity.ok(Map.of("success", true, "data", List.of()));
            }

            // 2. 查询该摄像头在指定日期的所有帧，按 datetime 排序
            String startOfDay = date + "T00:00:00";
            String endOfDay = date + "T23:59:59";
            List<VideoFrameRecord> frames = videoFrameMapper.selectListByQuery(
                    QueryWrapper.create()
                            .eq("camera_id", mainCameraId)
                            .between("datetime", startOfDay, endOfDay)
                            .orderBy("datetime", true)
            );

            if (frames.isEmpty()) {
                return ResponseEntity.ok(Map.of("success", true, "data", List.of()));
            }

            // 3. 按2分钟切片分组
            List<Map<String, Object>> timeSlots = new ArrayList<>();
            LocalDateTime slotStart = null;
            LocalDateTime slotEnd = null;
            int slotFrameCount = 0;

            for (VideoFrameRecord frame : frames) {
                LocalDateTime frameDt = frame.getDatetime();
                if (frameDt == null) continue;

                // 计算当前帧所属的2分钟切片起始时间（floor 到偶数分钟）
                int minute = frameDt.getMinute();
                int slotMinute = (minute / 2) * 2;
                LocalDateTime currentSlotStart = frameDt.withMinute(slotMinute).withSecond(0).withNano(0);
                LocalDateTime currentSlotEnd = currentSlotStart.plus(2, ChronoUnit.MINUTES);

                if (slotStart == null || !currentSlotStart.equals(slotStart)) {
                    // 保存上一个切片
                    if (slotStart != null && slotFrameCount > 0) {
                        timeSlots.add(buildTimeSlot(slotStart, slotEnd, slotFrameCount, mainCameraId));
                    }
                    // 开始新切片
                    slotStart = currentSlotStart;
                    slotEnd = currentSlotEnd;
                    slotFrameCount = 1;
                } else {
                    slotFrameCount++;
                }
            }

            // 保存最后一个切片
            if (slotStart != null && slotFrameCount > 0) {
                timeSlots.add(buildTimeSlot(slotStart, slotEnd, slotFrameCount, mainCameraId));
            }

            return ResponseEntity.ok(Map.of("success", true, "data", timeSlots));
        } catch (Exception e) {
            log.error("获取时间段切片失败: date={}", date, e);
            return ResponseEntity.internalServerError().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    /**
     * 构建时间段切片的返回对象。
     */
    private Map<String, Object> buildTimeSlot(LocalDateTime startTime, LocalDateTime endTime,
                                               int frameCount, String cameraId) {
        Map<String, Object> slot = new HashMap<>();
        slot.put("startTime", startTime.format(ISO_FORMATTER));
        slot.put("endTime", endTime.format(ISO_FORMATTER));
        slot.put("label", startTime.format(TIME_FORMATTER) + " - " + endTime.format(TIME_FORMATTER));
        slot.put("frameCount", frameCount);
        slot.put("cameraId", cameraId);
        return slot;
    }

    /**
     * 将视频文件记录转换为前端使用的键值结构。
     *
     * @param record 视频文件记录
     * @return 映射后的文件信息
     */
    private Map<String, Object> convertToMap(VideoFileRecord record) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", record.getId());
        map.put("fileName", record.getOriginalName());
        map.put("storedName", record.getStoredName());
        map.put("fileSize", record.getFileSize());
        map.put("fileType", record.getFileType());
        map.put("description", record.getDescription());
        map.put("uploadTime", record.getUploadTime().toString());
        map.put("duration", record.getDuration());
        map.put("resolution", record.getResolution());
        return map;
    }
}
