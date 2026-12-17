package com.carsales.core.model;

import java.math.BigDecimal;

/**
 * 数据库 brand_price 表的一行：一个汽车品牌的当前销售指导价和车型类别。
 * unitPrice 是“现在”的价格；已经发生的历史销售记录会在自己的 unitPrice 里保存当时的成交价。
 */
public class BrandPrice {
    /** 主键。 */
    private Long id;
    /** 品牌名称，例如“红旗”，不允许重复。 */
    private String brandName;
    /** 当前销售单价，单位是人民币元，必须大于 0。 */
    private BigDecimal unitPrice;
    /** 车型类别代码：LUXURY 豪华型、FAMILY 家用型、ECONOMY 经济型。 */
    private String categoryCode;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
}

