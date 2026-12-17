package com.carsales.core.service.impl;

import com.carsales.core.dto.DashboardStatistics;
import com.carsales.core.dto.SalesQuery;
import com.carsales.core.model.BrandPrice;
import com.carsales.core.model.SalesRecord;
import com.carsales.core.repository.BrandRepository;
import com.carsales.core.repository.SalesRecordRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 用内存中的假数据验证纯 Java 统计逻辑，不需要启动数据库或 Spring。 */
class StatisticsServiceImplTest {
    @Test
    void aggregatesBrandRegionQuarterAndCommissionCorrectly() {
        BrandPrice luxury = brand(1L, "豪华品牌", "100.00", "LUXURY");
        BrandPrice economy = brand(2L, "经济品牌", "100.00", "ECONOMY");
        List<BrandPrice> brands = Arrays.asList(luxury, economy);
        List<SalesRecord> records = Arrays.asList(
                record(1L, "北京", 1, 1L, 10, "100.00"),
                record(2L, "北京", 2, 1L, 5, "100.00"),
                record(3L, "上海", 1, 2L, 20, "100.00")
        );
        StatisticsServiceImpl service = new StatisticsServiceImpl(fakeSales(records), fakeBrands(brands));

        DashboardStatistics dashboard = service.getDashboard("salesAmount", "desc");
        assertEquals(35L, dashboard.getOverview().getTotalQuantity());
        assertEquals(new BigDecimal("3500.00"), dashboard.getOverview().getTotalSalesAmount());
        assertEquals(new BigDecimal("50.00"), dashboard.getOverview().getEstimatedCommission());
        assertEquals(3, dashboard.getOverview().getRecordCount());
        assertEquals(2, dashboard.getOverview().getBrandCount());
        assertEquals(2, dashboard.getOverview().getRegionCount());

        DashboardStatistics.BrandStat first = dashboard.getBrands().get(0);
        assertEquals("经济品牌", first.getBrandName());
        assertEquals(20L, first.getSalesQuantity());
        assertEquals(new BigDecimal("20.00"), first.getEstimatedCommission());
        assertEquals(new BigDecimal("57.14"), first.getSharePercent());
        assertEquals(30L, dashboard.getQuarters().get(0).getSalesQuantity());
        assertEquals(20L, dashboard.getRegions().get(0).getSalesQuantity());
        assertEquals(3, dashboard.getBrandQuarterMatrix().size());
    }

    @Test
    void sortsBrandsByRequestedMetricAndOrder() {
        List<BrandPrice> brands = Arrays.asList(
                brand(1L, "豪华品牌", "100.00", "LUXURY"),
                brand(2L, "经济品牌", "100.00", "ECONOMY")
        );
        List<SalesRecord> records = Arrays.asList(
                record(1L, "北京", 1, 1L, 10, "100.00"),
                record(2L, "上海", 1, 2L, 12, "100.00")
        );
        StatisticsServiceImpl service = new StatisticsServiceImpl(fakeSales(records), fakeBrands(brands));

        assertEquals("经济品牌", service.getDashboard("salesAmount", "desc").getBrands().get(0).getBrandName());
        assertEquals("豪华品牌", service.getDashboard("salesAmount", "asc").getBrands().get(0).getBrandName());
        assertEquals("豪华品牌", service.getDashboard("estimatedCommission", "desc").getBrands().get(0).getBrandName());
        assertEquals("豪华品牌", service.getDashboard("salesQuantity", "asc").getBrands().get(0).getBrandName());
    }

    private BrandPrice brand(Long id, String name, String price, String category) {
        BrandPrice brand = new BrandPrice();
        brand.setId(id);
        brand.setBrandName(name);
        brand.setUnitPrice(new BigDecimal(price));
        brand.setCategoryCode(category);
        return brand;
    }

    private SalesRecord record(Long id, String region, int quarter, Long brandId, int quantity, String price) {
        SalesRecord record = new SalesRecord();
        record.setId(id);
        record.setRecordNo(String.format("%03d", id));
        record.setRegion(region);
        record.setQuarter(quarter);
        record.setBrandId(brandId);
        record.setSalesQuantity(quantity);
        record.setUnitPrice(new BigDecimal(price));
        record.setSalesAmount(record.getUnitPrice().multiply(BigDecimal.valueOf(quantity)));
        return record;
    }

    private BrandRepository fakeBrands(List<BrandPrice> brands) {
        return new BrandRepository() {
            public List<BrandPrice> findAll() { return brands; }
            public BrandPrice findById(Long id) { return null; }
            public BrandPrice findByName(String brandName) { return null; }
            public int insert(BrandPrice brand) { return 0; }
            public int update(BrandPrice brand) { return 0; }
            public int deleteById(Long id) { return 0; }
        };
    }

    private SalesRecordRepository fakeSales(List<SalesRecord> records) {
        return new SalesRecordRepository() {
            public List<SalesRecord> search(SalesQuery query) { return Collections.emptyList(); }
            public long count(SalesQuery query) { return 0; }
            public List<SalesRecord> findAll() { return records; }
            public SalesRecord findById(Long id) { return null; }
            public SalesRecord findByRecordNo(String recordNo) { return null; }
            public int insert(SalesRecord record) { return 0; }
            public int update(SalesRecord record) { return 0; }
            public int deleteById(Long id) { return 0; }
            public long countByBrandId(Long brandId) { return 0; }
            public long countByBusinessKey(SalesRecord record) { return 0; }
            public long findMaxRecordNumber() { return 0; }
        };
    }
}
