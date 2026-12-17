package com.carsales.core.dto;

import java.util.List;

/** 分页查询的统一返回格式：当前页数据、总条数、页码和每页条数。 */
public class PageResult<T> {
    // 当前页真正要显示的数据列表。
    private final List<T> items;
    // 满足筛选条件的总记录数，不是当前页条数。
    private final long total;
    // 当前页码，从 1 开始。
    private final int page;
    // 每页最多返回多少条记录。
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
