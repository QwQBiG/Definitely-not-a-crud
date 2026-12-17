package com.carsales.core.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 数据驾驶舱一次返回的全部统计数据。
 * 所有数字都由 StatisticsServiceImpl 根据数据库里的销售记录实时计算，不写死在前端。
 */
public class DashboardStatistics {
    private Overview overview;
    private List<BrandStat> brands;
    private List<RegionStat> regions;
    private List<QuarterStat> quarters;
    /** 品牌 × 季度的交叉汇总，用来画堆叠柱状图。 */
    private List<BrandQuarterStat> brandQuarterMatrix;

    public Overview getOverview() { return overview; }
    public void setOverview(Overview overview) { this.overview = overview; }
    public List<BrandStat> getBrands() { return brands; }
    public void setBrands(List<BrandStat> brands) { this.brands = brands; }
    public List<RegionStat> getRegions() { return regions; }
    public void setRegions(List<RegionStat> regions) { this.regions = regions; }
    public List<QuarterStat> getQuarters() { return quarters; }
    public void setQuarters(List<QuarterStat> quarters) { this.quarters = quarters; }
    public List<BrandQuarterStat> getBrandQuarterMatrix() { return brandQuarterMatrix; }
    public void setBrandQuarterMatrix(List<BrandQuarterStat> brandQuarterMatrix) { this.brandQuarterMatrix = brandQuarterMatrix; }

    /** 顶部关键指标。金额类字段都保留两位小数。 */
    public static class Overview {
        private long totalQuantity;
        private BigDecimal totalSalesAmount;
        private BigDecimal estimatedCommission;
        private int recordCount;
        private int brandCount;
        private int regionCount;

        public long getTotalQuantity() { return totalQuantity; }
        public void setTotalQuantity(long totalQuantity) { this.totalQuantity = totalQuantity; }
        public BigDecimal getTotalSalesAmount() { return totalSalesAmount; }
        public void setTotalSalesAmount(BigDecimal totalSalesAmount) { this.totalSalesAmount = totalSalesAmount; }
        public BigDecimal getEstimatedCommission() { return estimatedCommission; }
        public void setEstimatedCommission(BigDecimal estimatedCommission) { this.estimatedCommission = estimatedCommission; }
        public int getRecordCount() { return recordCount; }
        public void setRecordCount(int recordCount) { this.recordCount = recordCount; }
        public int getBrandCount() { return brandCount; }
        public void setBrandCount(int brandCount) { this.brandCount = brandCount; }
        public int getRegionCount() { return regionCount; }
        public void setRegionCount(int regionCount) { this.regionCount = regionCount; }
    }

    /** 单个品牌的年度汇总。 */
    public static class BrandStat {
        private Long brandId;
        private String brandName;
        private String categoryName;
        private long salesQuantity;
        private BigDecimal salesAmount;
        private BigDecimal sharePercent;
        private BigDecimal estimatedCommission;
        private int warrantyYears;
        private BigDecimal commissionRatePercent;
        private int recordCount;

        public Long getBrandId() { return brandId; }
        public void setBrandId(Long brandId) { this.brandId = brandId; }
        public String getBrandName() { return brandName; }
        public void setBrandName(String brandName) { this.brandName = brandName; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public long getSalesQuantity() { return salesQuantity; }
        public void setSalesQuantity(long salesQuantity) { this.salesQuantity = salesQuantity; }
        public BigDecimal getSalesAmount() { return salesAmount; }
        public void setSalesAmount(BigDecimal salesAmount) { this.salesAmount = salesAmount; }
        public BigDecimal getSharePercent() { return sharePercent; }
        public void setSharePercent(BigDecimal sharePercent) { this.sharePercent = sharePercent; }
        public BigDecimal getEstimatedCommission() { return estimatedCommission; }
        public void setEstimatedCommission(BigDecimal estimatedCommission) { this.estimatedCommission = estimatedCommission; }
        public int getWarrantyYears() { return warrantyYears; }
        public void setWarrantyYears(int warrantyYears) { this.warrantyYears = warrantyYears; }
        public BigDecimal getCommissionRatePercent() { return commissionRatePercent; }
        public void setCommissionRatePercent(BigDecimal commissionRatePercent) { this.commissionRatePercent = commissionRatePercent; }
        public int getRecordCount() { return recordCount; }
        public void setRecordCount(int recordCount) { this.recordCount = recordCount; }
    }

    /** 单个地区的年度汇总。 */
    public static class RegionStat {
        private String region;
        private long salesQuantity;
        private BigDecimal salesAmount;
        private BigDecimal sharePercent;
        private int recordCount;

        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }
        public long getSalesQuantity() { return salesQuantity; }
        public void setSalesQuantity(long salesQuantity) { this.salesQuantity = salesQuantity; }
        public BigDecimal getSalesAmount() { return salesAmount; }
        public void setSalesAmount(BigDecimal salesAmount) { this.salesAmount = salesAmount; }
        public BigDecimal getSharePercent() { return sharePercent; }
        public void setSharePercent(BigDecimal sharePercent) { this.sharePercent = sharePercent; }
        public int getRecordCount() { return recordCount; }
        public void setRecordCount(int recordCount) { this.recordCount = recordCount; }
    }

    /** 单个季度的汇总。 */
    public static class QuarterStat {
        private int quarter;
        private String quarterLabel;
        private long salesQuantity;
        private BigDecimal salesAmount;
        private BigDecimal sharePercent;
        private int recordCount;

        public int getQuarter() { return quarter; }
        public void setQuarter(int quarter) { this.quarter = quarter; }
        public String getQuarterLabel() { return quarterLabel; }
        public void setQuarterLabel(String quarterLabel) { this.quarterLabel = quarterLabel; }
        public long getSalesQuantity() { return salesQuantity; }
        public void setSalesQuantity(long salesQuantity) { this.salesQuantity = salesQuantity; }
        public BigDecimal getSalesAmount() { return salesAmount; }
        public void setSalesAmount(BigDecimal salesAmount) { this.salesAmount = salesAmount; }
        public BigDecimal getSharePercent() { return sharePercent; }
        public void setSharePercent(BigDecimal sharePercent) { this.sharePercent = sharePercent; }
        public int getRecordCount() { return recordCount; }
        public void setRecordCount(int recordCount) { this.recordCount = recordCount; }
    }

    /** 某个品牌在某个季度的销售量与销售额。 */
    public static class BrandQuarterStat {
        private Long brandId;
        private String brandName;
        private int quarter;
        private long salesQuantity;
        private BigDecimal salesAmount;

        public Long getBrandId() { return brandId; }
        public void setBrandId(Long brandId) { this.brandId = brandId; }
        public String getBrandName() { return brandName; }
        public void setBrandName(String brandName) { this.brandName = brandName; }
        public int getQuarter() { return quarter; }
        public void setQuarter(int quarter) { this.quarter = quarter; }
        public long getSalesQuantity() { return salesQuantity; }
        public void setSalesQuantity(long salesQuantity) { this.salesQuantity = salesQuantity; }
        public BigDecimal getSalesAmount() { return salesAmount; }
        public void setSalesAmount(BigDecimal salesAmount) { this.salesAmount = salesAmount; }
    }
}

