package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.util.List;

/**
 * 通用分页响应。
 */
@Data
public class PageResponse<T> {
    private Integer page;
    private Integer size;
    private Long total;
    private List<T> items;
}
