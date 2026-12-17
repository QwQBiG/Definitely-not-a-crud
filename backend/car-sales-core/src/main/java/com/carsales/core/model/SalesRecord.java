package com.carsales.core.model;

import java.math.BigDecimal;

/**
 * 数据库 sales_record 表的一行，也是一条“某地区某季度某品牌的汇总销售记录”。
 * 其中 unitPrice 是成交时的单价快照，salesAmount 是销售额 = 销售量 × 单价。
 */
public class SalesRecord {
    /** 数据库自增主键。 */
    private Long id;
    /** 业务编号，例如 001，不允许重复。 */
    private String recordNo;
    /** 销售地区，例如 北京、上海。 */
    private String region;
    /** 第几季度，只能是 1、2、3、4。 */
    private Integer quarter;
    /** 品牌主键，对应 brand_price.id。 */
    private Long brandId;
    /** 品牌名称，查询时从品牌表关联得到，方便页面直接显示。 */
    private String brandName;
    /** 车型类别代码，同样来自品牌表关联，用于统计提成。 */
    private String categoryCode;
    /** 该季度销售量，单位是辆，必须是正整数。 */
    private Integer salesQuantity;
    /** 本条记录的成交单价快照，之后调整品牌价格不会改动它。 */
    private BigDecimal unitPrice;
    /** 销售额，由业务层用“销售量 × 单价”计算后保存，金额用 BigDecimal 保证精确。 */
    private BigDecimal salesAmount;

    /** 返回中文季度名称，例如 “1季度”。 */
    public String getQuarterLabel() {
        return quarter == null ? "" : quarter + "季度";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Integer getQuarter() { return quarter; }
    public void setQuarter(Integer quarter) { this.quarter = quarter; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public Integer getSalesQuantity() { return salesQuantity; }
    public void setSalesQuantity(Integer salesQuantity) { this.salesQuantity = salesQuantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getSalesAmount() { return salesAmount; }
    public void setSalesAmount(BigDecimal salesAmount) { this.salesAmount = salesAmount; }
}
