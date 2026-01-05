package com.medical.backend.dto;

import lombok.Data;
import java.util.List;

@Data
public class CursorResponse<T> {
    private List<T> list;
    private long total;
    private Long nextCursor;
    private boolean hasMore;

    public CursorResponse() {
    }

    public CursorResponse(List<T> list, long total, Long nextCursor, boolean hasMore) {
        this.list = list;
        this.total = total;
        this.nextCursor = nextCursor;
        this.hasMore = hasMore;
    }

    /**
     * 创建游标响应
     *
     * @param list       数据列表
     * @param total      总数（-1表示不统计）
     * @param nextCursor 下一页游标
     * @param hasMore    是否有更多
     */
    public static <T> CursorResponse<T> create(List<T> list, long total, Long nextCursor, boolean hasMore) {
        return new CursorResponse<T>(list, total, nextCursor, hasMore);
    }
}
