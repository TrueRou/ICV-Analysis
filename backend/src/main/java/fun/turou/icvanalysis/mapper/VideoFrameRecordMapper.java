package fun.turou.icvanalysis.mapper;

import com.mybatisflex.core.BaseMapper;
import fun.turou.icvanalysis.entity.VideoFrameRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface VideoFrameRecordMapper extends BaseMapper<VideoFrameRecord> {

    /**
     * 查询所有有帧数据的日期（去重，按日期升序）。
     * 仅包含 datetime 不为 NULL 的帧。
     */
    @Select("SELECT DISTINCT DATE(datetime) AS date_str " +
            "FROM tbl_video_frame_record " +
            "WHERE datetime IS NOT NULL " +
            "ORDER BY date_str")
    List<String> selectDistinctDates();

    /**
     * 查询指定日期内，各 cameraId 的帧数统计（仅统计正前摄像头）。
     * 返回 cameraId 和对应的帧数量，按帧数降序。
     */
    @Select("SELECT camera_id, COUNT(*) AS frame_count " +
            "FROM tbl_video_frame_record " +
            "WHERE DATE(datetime) = #{date} AND camera_id LIKE '%正前%' " +
            "GROUP BY camera_id " +
            "ORDER BY frame_count DESC")
    List<Map<String, Object>> selectCameraFrameCountByDate(@Param("date") String date);

    /**
     * 查询指定日期内的最小和最大 datetime。
     */
    @Select("SELECT MIN(datetime) AS min_dt, MAX(datetime) AS max_dt " +
            "FROM tbl_video_frame_record " +
            "WHERE DATE(datetime) = #{date} AND datetime IS NOT NULL")
    Map<String, Object> selectTimeRangeByDate(@Param("date") String date);

    /**
     * 查询指定 cameraId 在指定时间范围内的帧数。
     */
    @Select("SELECT COUNT(*) AS frame_count " +
            "FROM tbl_video_frame_record " +
            "WHERE camera_id = #{cameraId} AND datetime BETWEEN #{startTime} AND #{endTime}")
    int countFramesByCameraIdAndTimeRange(
            @Param("cameraId") String cameraId,
            @Param("startTime") String startTime,
            @Param("endTime") String endTime);
}
