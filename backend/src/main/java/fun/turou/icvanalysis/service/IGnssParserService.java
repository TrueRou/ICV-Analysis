package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.GnssData;
import fun.turou.icvanalysis.payload.GnssParseResult;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * GNSS文件解析服务接口
 * <p>
 * 负责解析$GPCHC协议格式的GNSS数据文件，将原始文本行转换为结构化的{@link GnssData}对象。
 * 支持从上传文件和本地文件路径两种来源读取，并提供带统计信息和简易两种解析模式。
 *
 * @author hby
 * @since 2026-04-14
 */
public interface IGnssParserService {

    /**
     * 解析统计信息
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class ParseStatistics {
        private List<GnssData> dataList = new ArrayList<>();
        private int totalLines = 0;
        private int successCount = 0;
        private int failedCount = 0;
        private List<GnssParseResult.ParseError> errors = new ArrayList<>();
    }

    /**
     * 解析GNSS数据文件（带统计信息）
     * <p>
     * 逐行解析文件内容，返回包含解析成功/失败计数及错误明细的统计结果。
     *
     * @param file 上传的GNSS数据文件
     * @return 解析统计信息，包含数据列表、成功/失败计数及逐行错误详情
     * @throws IOException 文件读取失败时抛出
     */
    ParseStatistics parseFileWithStatistics(MultipartFile file) throws IOException;

    /**
     * 解析GNSS数据文件（从文件路径，带统计信息）
     *
     * @param filePath 文件路径
     * @return 解析统计信息
     * @throws IOException 文件读取失败时抛出
     */
    ParseStatistics parseFileWithStatistics(Path filePath) throws IOException;

    /**
     * 解析GNSS数据文件
     *
     * @param file 上传的GNSS数据文件
     * @return 解析后的GNSS数据列表
     * @throws IOException 文件读取失败时抛出
     */
    List<GnssData> parseFile(MultipartFile file) throws IOException;

    /**
     * 解析GNSS数据文件（从文件路径）
     *
     * @param filePath 文件路径
     * @return 解析后的GNSS数据列表
     * @throws IOException 文件读取失败时抛出
     */
    List<GnssData> parseFile(Path filePath) throws IOException;

    /**
     * 解析单行GNSS数据
     * <p>
     * 将$GPCHC协议格式的单行文本解析为{@link GnssData}对象。
     * 数据行需包含至少24个逗号分隔字段（时间戳、报文头、GPS周、GPS时间、姿态角、
     * 陀螺仪、加速度、经纬度、高度、速度、卫星数、状态等）。
     *
     * @param line 原始数据行
     * @return 解析后的GnssData对象，行为空或格式无效时返回{@code null}
     */
    GnssData parseLine(String line);
}
