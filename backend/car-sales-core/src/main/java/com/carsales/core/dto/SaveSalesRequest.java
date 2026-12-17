package com.carsales.core.dto;

/** 新增或修改销售记录时提交的数据，成交单价和销售额由后端根据规则计算，不信任前端传值。 */
public class SaveSalesRequest {
    /** 记录编号，可以为空，为空时由系统自动生成下一个三位编号。 */
    private String recordNo;
    private String region;
    private Integer quarter;
    private Long brandId;
    private Integer salesQuantity;

    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Integer getQuarter() { return quarter; }
    public void setQuarter(Integer quarter) { this.quarter = quarter; }
    public Long getBrandId() { return brandId; }
    public void setBrandId(Long brandId) { this.brandId = brandId; }
    public Integer getSalesQuantity() { return salesQuantity; }
    public void setSalesQuantity(Integer salesQuantity) { this.salesQuantity = salesQuantity; }
}

