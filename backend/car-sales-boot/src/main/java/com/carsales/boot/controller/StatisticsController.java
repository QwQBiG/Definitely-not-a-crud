package com.carsales.boot.controller;

import com.carsales.core.dto.DashboardStatistics;
import com.carsales.core.service.StatisticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 统计分析接口，两种角色登录后都可以查看。 */
@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {
    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/dashboard")
    public DashboardStatistics dashboard(
            @RequestParam(defaultValue = "salesAmount") String sortBy,
            @RequestParam(defaultValue = "desc") String order) {
        return statisticsService.getDashboard(sortBy, order);
    }
}

