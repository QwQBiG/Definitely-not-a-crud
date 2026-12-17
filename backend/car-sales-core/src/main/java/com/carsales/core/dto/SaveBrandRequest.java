package com.carsales.core.dto;

import java.math.BigDecimal;

/** 新增或修改品牌时提交的数据。 */
public class SaveBrandRequest {
    private String brandName;
    private BigDecimal unitPrice;
    private String categoryCode;

    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
}

