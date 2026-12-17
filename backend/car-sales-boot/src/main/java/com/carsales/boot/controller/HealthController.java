package com.carsales.boot.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 健康检查接口：不需要登录，用来确认后端进程已经启动。 */
@RestController
@RequestMapping("/api/health")
public class HealthController {
    @GetMapping
    /** 返回服务状态、服务名和当前时间，供启动检查或部署健康检查使用。 */
    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "UP");
        result.put("service", "car-sales-boot");
        result.put("time", LocalDateTime.now().toString());
        return result;
    }
}
