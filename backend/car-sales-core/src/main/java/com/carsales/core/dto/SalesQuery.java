package com.carsales.core.dto;

/**
 * 销售记录的多关键字查询条件，同时包含分页和排序参数。
 * 这些条件都可以不填；不填表示不限制这个字段。
 */
public class SalesQuery {
    /** 地区精确匹配。 */
    private String region;
    /** 品牌主键。 */
    private Long brandId;
    /** 季度 1～4。 */
    private Integer quarter;
    /** 销售量下限。 */
    private Integer minQuantity;
    /** 销售量上限。 */
    private Integer maxQuantity;
    /** 排序字段：recordNo、salesQuantity、unitPrice、salesAmount、quarter、region、brandName。 */
    private String sortBy = "recordNo";
    /** 排序方向：asc 升序，desc 降序。 */
    private String sortOrder = "asc";
    /** 当前第几页，从 1 开始。 */
    private int page = 1;
    /** 每页最多多少条。 */
    private int pageSize = 10;

    /** MyBatis 会用这个值做 LIMIT 的偏移量：第 1 页跳过 0 条，第 2 页跳过 pageSize 条。 */
    public int getOffset() {
        return (page - 1) * pageSize;
    }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Integer getQuarter() { return quarter; }
    public void setQuarter(Integer quarter) { this.quarter = quarter; }
    public Integer getMinQuantity() { return minQuantity; }
    public void setMinQuantity(Integer minQuantity) { this.minQuantity = minQuantity; }
    public Integer getMaxQuantity() { return maxQuantity; }
    public void setMaxQuantity(Integer maxQuantity) { this.maxQuantity = maxQuantity; }
    public String getSortBy() { return sortBy; }
    public void setSortBy(String sortBy) { this.sortBy = sortBy; }
    public String getSortOrder() { return sortOrder; }
    public void setSortOrder(String sortOrder) { this.sortOrder = sortOrder; }
    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }
    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
}

