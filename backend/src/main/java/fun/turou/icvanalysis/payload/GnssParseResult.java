package fun.turou.icvanalysis.payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * GNSS文件解析结果
 *
 * @author hby
 * @since 2026-04-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GnssParseResult {

    /**
     * 文件名
     */
    private String filename;

    /**
     * 解析总行数
     */
    private int totalLines;

    /**
     * 成功解析行数
     */
    private int successCount;

    /**
     * 解析失败行数
     */
    private int failedCount;

    /**
     * 重复数据行数（已跳过）
     */
    private int duplicateCount;

    /**
     * 成功保存到数据库的数量
     */
    private int savedCount;

    /**
     * 解析失败的行号及原因
     */
    @Builder.Default
    private List<ParseError> errors = new ArrayList<>();

    /**
     * 解析错误信息
     */
    @Data
    @AllArgsConstructor
    public static class ParseError {
        private int lineNumber;
        private String lineContent;
        private String errorMessage;
    }

    /**
     * 获取解析成功率
     */
    public double getSuccessRate() {
        if (totalLines == 0) {
            return 0.0;
        }
        return (double) successCount / totalLines * 100;
    }

}
