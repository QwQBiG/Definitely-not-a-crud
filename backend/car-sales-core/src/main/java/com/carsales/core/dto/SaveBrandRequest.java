package com.carsales.core.dto;

import java.math.BigDecimal;

/** 新增或修改品牌时提交的数据。 */
public class SaveBrandRequest {
    // 品牌名称，不能与其它品牌重复。
    private String brandName;
    // 当前销售指导价，单位人民币元。
    private BigDecimal unitPrice;
    // 车型类别代码，决定了质保年限和提成比例。
    private String categoryCode;

    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
}
