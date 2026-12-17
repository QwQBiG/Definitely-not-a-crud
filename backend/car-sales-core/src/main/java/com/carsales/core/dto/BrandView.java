package com.carsales.core.dto;

import java.math.BigDecimal;

/** 返回给页面的品牌信息，除了数据库字段，还带上由车型子类决定的中文类别、质保和提成比例。 */
public class BrandView {
    // 品牌主键。
    private Long id;
    // 品牌名称。
    private String brandName;
    // 当前指导价。
    private BigDecimal unitPrice;
    // 类别代码，例如 LUXURY。
    private String categoryCode;
    // 由 Vehicle 子类给出的中文类别名。
    private String categoryName;
    // 整车质保年限。
    private int warrantyYears;
    // 已经换算成百分数的提成比例，例如 2.00 表示 2%。
    private BigDecimal commissionRatePercent;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public int getWarrantyYears() { return warrantyYears; }
    public void setWarrantyYears(int warrantyYears) { this.warrantyYears = warrantyYears; }
    public BigDecimal getCommissionRatePercent() { return commissionRatePercent; }
    public void setCommissionRatePercent(BigDecimal commissionRatePercent) { this.commissionRatePercent = commissionRatePercent; }
}
