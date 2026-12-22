package com.carsales.core.service.impl;

import com.carsales.core.domain.Vehicle;
import com.carsales.core.domain.VehicleFactory;
import com.carsales.core.dto.DashboardStatistics;
import com.carsales.core.model.BrandPrice;
import com.carsales.core.model.SalesRecord;
import com.carsales.core.repository.BrandRepository;
import com.carsales.core.repository.SalesRecordRepository;
import com.carsales.core.service.StatisticsService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 销售统计业务实现。
 * 把数据库查出的销售记录逐条累加到品牌、地区、季度、品牌×季度四个统计表里，
 * 再用汽车子类的多态方法计算各品牌的预计提成。
 */
public class StatisticsServiceImpl implements StatisticsService {
    private final SalesRecordRepository salesRecordRepository;
    private final BrandRepository brandRepository;

    public StatisticsServiceImpl(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository) {
        this.salesRecordRepository = salesRecordRepository;
        this.brandRepository = brandRepository;
    }

    @Override
    public DashboardStatistics getDashboard(String sortBy, String order) {
        List<BrandPrice> brands = brandRepository.findAll();
        List<SalesRecord> records = salesRecordRepository.findAll();

        // 1. 先把品牌统计对象准备好，顺便通过工厂得到对应的车型子类。
        Map<Long, DashboardStatistics.BrandStat> brandMap = new LinkedHashMap<>();
        Map<Long, Vehicle> vehicleMap = new HashMap<>();
        for (BrandPrice brand : brands) {
            Vehicle vehicle = VehicleFactory.create(brand.getCategoryCode(), brand.getBrandName(), brand.getUnitPrice());
            vehicleMap.put(brand.getId(), vehicle);
            DashboardStatistics.BrandStat stat = new DashboardStatistics.BrandStat();
            stat.setBrandId(brand.getId());
            stat.setBrandName(brand.getBrandName());
            stat.setCategoryName(vehicle.getCategoryName());
            stat.setWarrantyYears(vehicle.getWarrantyYears());
            stat.setCommissionRatePercent(vehicle.getCommissionRate().multiply(new BigDecimal("100"))
                    .setScale(2, RoundingMode.HALF_UP));
            stat.setSalesQuantity(0);
            stat.setSalesAmount(BigDecimal.ZERO);
            stat.setEstimatedCommission(BigDecimal.ZERO);
            stat.setSharePercent(BigDecimal.ZERO);
            stat.setRecordCount(0);
            brandMap.put(brand.getId(), stat);
        }

        Map<String, DashboardStatistics.RegionStat> regionMap = new LinkedHashMap<>();
        DashboardStatistics.QuarterStat[] quarterStats = new DashboardStatistics.QuarterStat[5];
        for (int q = 1; q <= 4; q++) {
            DashboardStatistics.QuarterStat stat = new DashboardStatistics.QuarterStat();
            stat.setQuarter(q);
            stat.setQuarterLabel(q + "季度");
            stat.setSalesQuantity(0);
            stat.setSalesAmount(BigDecimal.ZERO);
            stat.setSharePercent(BigDecimal.ZERO);
            stat.setRecordCount(0);
            quarterStats[q] = stat;
        }
        Map<String, DashboardStatistics.BrandQuarterStat> matrixMap = new LinkedHashMap<>();

        long totalQuantity = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        Set<Long> activeBrandIds = new HashSet<>();

        // 2. 只需要遍历一次销售记录，把所有统计结果同时累加起来。
        for (SalesRecord record : records) {
            long quantity = record.getSalesQuantity();
            BigDecimal amount = record.getSalesAmount();
            totalQuantity = totalQuantity + quantity;
            totalAmount = totalAmount.add(amount);

            DashboardStatistics.BrandStat brandStat = brandMap.get(record.getBrandId());
            if (brandStat != null) {
                brandStat.setSalesQuantity(brandStat.getSalesQuantity() + quantity);
                brandStat.setSalesAmount(brandStat.getSalesAmount().add(amount));
                brandStat.setRecordCount(brandStat.getRecordCount() + 1);
                activeBrandIds.add(record.getBrandId());
            }

            String region = record.getRegion();
            DashboardStatistics.RegionStat regionStat = regionMap.get(region);
            if (regionStat == null) {
                regionStat = new DashboardStatistics.RegionStat();
                regionStat.setRegion(region);
                regionStat.setSalesQuantity(0);
                regionStat.setSalesAmount(BigDecimal.ZERO);
                regionStat.setRecordCount(0);
                regionMap.put(region, regionStat);
            }
            regionStat.setSalesQuantity(regionStat.getSalesQuantity() + quantity);
            regionStat.setSalesAmount(regionStat.getSalesAmount().add(amount));
            regionStat.setRecordCount(regionStat.getRecordCount() + 1);

            int quarter = record.getQuarter();
            if (quarter >= 1 && quarter <= 4) {
                DashboardStatistics.QuarterStat quarterStat = quarterStats[quarter];
                quarterStat.setSalesQuantity(quarterStat.getSalesQuantity() + quantity);
                quarterStat.setSalesAmount(quarterStat.getSalesAmount().add(amount));
                quarterStat.setRecordCount(quarterStat.getRecordCount() + 1);
            }

            String matrixKey = record.getBrandId() + "-" + quarter;
            DashboardStatistics.BrandQuarterStat matrixStat = matrixMap.get(matrixKey);
            if (matrixStat == null) {
                matrixStat = new DashboardStatistics.BrandQuarterStat();
                matrixStat.setBrandId(record.getBrandId());
                matrixStat.setBrandName(brandStat == null ? record.getBrandName() : brandStat.getBrandName());
                matrixStat.setQuarter(quarter);
                matrixStat.setSalesQuantity(0);
                matrixStat.setSalesAmount(BigDecimal.ZERO);
                matrixMap.put(matrixKey, matrixStat);
            }
            matrixStat.setSalesQuantity(matrixStat.getSalesQuantity() + quantity);
            matrixStat.setSalesAmount(matrixStat.getSalesAmount().add(amount));
        }

        // 3. 计算占比和提成。vehicle 的运行时类型不同，calculateCommission 的结果也不同。
        BigDecimal totalCommission = BigDecimal.ZERO;
        List<DashboardStatistics.BrandStat> brandStats = new ArrayList<>(brandMap.values());
        for (DashboardStatistics.BrandStat stat : brandStats) {
            stat.setSharePercent(percent(stat.getSalesAmount(), totalAmount));
            Vehicle vehicle = vehicleMap.get(stat.getBrandId());
            BigDecimal commission = vehicle.calculateCommission(stat.getSalesAmount());
            stat.setEstimatedCommission(commission);
            totalCommission = totalCommission.add(commission);
        }
        sortBrands(brandStats, sortBy, "asc".equalsIgnoreCase(order));

        List<DashboardStatistics.RegionStat> regionStats = new ArrayList<>(regionMap.values());
        for (DashboardStatistics.RegionStat stat : regionStats) {
            stat.setSharePercent(percent(stat.getSalesAmount(), totalAmount));
        }
        Collections.sort(regionStats, new Comparator<DashboardStatistics.RegionStat>() {
            @Override
            /** 销售额大的地区排前面；销售额相同再按地区名升序，保证排序结果稳定。 */
            public int compare(DashboardStatistics.RegionStat left, DashboardStatistics.RegionStat right) {
                // 地区按销售额从高到低排列，金额相同时按名称排列。
                int result = right.getSalesAmount().compareTo(left.getSalesAmount());
                return result != 0 ? result : left.getRegion().compareTo(right.getRegion());
            }
        });

        List<DashboardStatistics.QuarterStat> quarters = new ArrayList<>();
        for (int q = 1; q <= 4; q++) {
            DashboardStatistics.QuarterStat stat = quarterStats[q];
            stat.setSharePercent(percent(stat.getSalesAmount(), totalAmount));
            quarters.add(stat);
        }

        DashboardStatistics.Overview overview = new DashboardStatistics.Overview();
        overview.setTotalQuantity(totalQuantity);
        overview.setTotalSalesAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        overview.setEstimatedCommission(totalCommission.setScale(2, RoundingMode.HALF_UP));
        overview.setRecordCount(records.size());
        overview.setBrandCount(activeBrandIds.size());
        overview.setRegionCount(regionMap.size());

        DashboardStatistics dashboard = new DashboardStatistics();
        dashboard.setOverview(overview);
        dashboard.setBrands(brandStats);
        dashboard.setRegions(regionStats);
        dashboard.setQuarters(quarters);
        dashboard.setBrandQuarterMatrix(new ArrayList<>(matrixMap.values()));
        return dashboard;
    }

    /** 计算 part 占 total 的百分比，保留两位小数；total 为 0 时直接返回 0。 */
    private BigDecimal percent(BigDecimal part, BigDecimal total) {
        if (total.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return part.multiply(new BigDecimal("100")).divide(total, 2, RoundingMode.HALF_UP);
    }

    /** 按页面选择的指标排序品牌，默认按销售额；指标相同时按品牌编号保持顺序稳定。 */
    private void sortBrands(List<DashboardStatistics.BrandStat> list, String sortBy, final boolean ascending) {
        final String metric;
        if ("salesQuantity".equals(sortBy)) {
            metric = "salesQuantity";
        } else if ("estimatedCommission".equals(sortBy)) {
            metric = "estimatedCommission";
        } else {
            metric = "salesAmount";
        }
        Collections.sort(list, new Comparator<DashboardStatistics.BrandStat>() {
            @Override
            /** 根据当前指标比较两个品牌：销量用 long 比较，金额和提成用 BigDecimal.compareTo；相同按品牌 id，再按升降序决定返回值正负。 */
            public int compare(DashboardStatistics.BrandStat left, DashboardStatistics.BrandStat right) {
                int result;
                if ("salesQuantity".equals(metric)) {
                    result = Long.compare(left.getSalesQuantity(), right.getSalesQuantity());
                } else if ("estimatedCommission".equals(metric)) {
                    result = left.getEstimatedCommission().compareTo(right.getEstimatedCommission());
                } else {
                    result = left.getSalesAmount().compareTo(right.getSalesAmount());
                }
                if (result == 0) {
                    result = left.getBrandId().compareTo(right.getBrandId());
                }
                return ascending ? result : -result;
            }
        });
    }
}
