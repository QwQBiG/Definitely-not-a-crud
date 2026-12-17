package com.carsales.core.dto;

import java.util.List;

/** 分页查询的统一返回格式：当前页数据、总条数、页码和每页条数。 */
public class PageResult<T> {
    private final List<T> items;
    private final long total;
    private final int page;
    private final int pageSize;

    public PageResult(List<T> items, long total, int page, int pageSize) {
        this.items = items;
        this.total = total;
        this.page = page;
        this.pageSize = pageSize;
    }

    public List<T> getItems() { return items; }
    public long getTotal() { return total; }
    public int getPage() { return page; }
    public int getPageSize() { return pageSize; }
    /** 总页数 = 总条数 ÷ 每页条数，向上取整；没有数据时返回 0 页。 */
    public int getTotalPages() {
        if (total == 0) {
            return 0;
        }
        return (int) ((total + pageSize - 1) / pageSize);
    }
}
