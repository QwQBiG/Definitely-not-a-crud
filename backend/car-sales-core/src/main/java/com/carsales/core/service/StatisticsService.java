package com.carsales.core.service;

import com.carsales.core.dto.DashboardStatistics;

/** 销售统计分析的业务接口。 */
public interface StatisticsService {
    /**
     * 计算驾驶舱的全部统计数据。
     * sortBy 可选 salesAmount、salesQuantity、estimatedCommission；order 可选 asc、desc。
     */
    DashboardStatistics getDashboard(String sortBy, String order);
}

