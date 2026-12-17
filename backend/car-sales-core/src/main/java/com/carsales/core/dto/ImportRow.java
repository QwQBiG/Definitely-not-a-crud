package com.carsales.core.dto;

import java.math.BigDecimal;

/**
 * Excel 中的一行销售数据，以及这一行的校验状态。
 * 解析器先填原始值，业务层再检查品牌是否存在、数量是否合理等。
 */
public class ImportRow {
    /** 这一行在 Excel 里的行号（从 1 开始，表头是第 1 行）。 */
    private int rowNumber;
    /** 单元格 A：业务记录编号。 */
    private String recordNo;
    /** 单元格 B：销售地区。 */
    private String region;
    /** 单元格 C：解析后的季度数字。 */
    private Integer quarter;
    /** 单元格 D：品牌名称，用来匹配价格表。 */
    private String brandName;
    /** 单元格 E：销售量。 */
    private Integer salesQuantity;
    /** 从“销售单价”表匹配到的单价。 */
    private BigDecimal unitPrice;
    /** 校验通过后由后端计算的销售额。 */
    private BigDecimal salesAmount;
    /** true 表示这一行通过校验，可以导入。 */
    private boolean valid;
    /** 校验结果说明：通过时是“校验通过”，失败时写清原因。 */
    private String message;

    public int getRowNumber() { return rowNumber; }
    public void setRowNumber(int rowNumber) { this.rowNumber = rowNumber; }
    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Integer getQuarter() { return quarter; }
    public void setQuarter(Integer quarter) { this.quarter = quarter; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public Integer getSalesQuantity() { return salesQuantity; }
    public void setSalesQuantity(Integer salesQuantity) { this.salesQuantity = salesQuantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getSalesAmount() { return salesAmount; }
    public void setSalesAmount(BigDecimal salesAmount) { this.salesAmount = salesAmount; }
    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
