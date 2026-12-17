package com.carsales.boot;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 项目启动入口。Spring Boot 启动后会扫描本包及子包里的 Controller、配置类，
 * 并为 com.carsales.core.repository 下的数据访问接口创建 MyBatis 实现。
 */
@SpringBootApplication
@MapperScan("com.carsales.core.repository")
public class CarSalesApplication {
    public static void main(String[] args) {
        SpringApplication.run(CarSalesApplication.class, args);
    }
}

