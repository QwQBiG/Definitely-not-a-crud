package com.carsales.boot;

import com.carsales.boot.console.ConsoleMenu;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Arrays;

/**
 * 项目启动入口。Spring Boot 启动后会扫描本包及子包里的 Controller、配置类，
 * 并为 com.carsales.core.repository 下的数据访问接口创建 MyBatis 实现。
 */
@SpringBootApplication
@MapperScan("com.carsales.core.repository")
public class CarSalesApplication {
    public static void main(String[] args) {
        // 带 --console 参数时启动终端模式：不开放 Web 端口，从 Spring 容器取出菜单并循环读取键盘输入。
        if (Arrays.asList(args).contains("--console")) {
            SpringApplication application = new SpringApplication(CarSalesApplication.class);
            // 终端模式不需要 Tomcat，避免占用 8080，也避免和正在运行的网页后端冲突。
            application.setWebApplicationType(WebApplicationType.NONE);
            try (ConfigurableApplicationContext context = application.run(args)) {
                context.getBean(ConsoleMenu.class).start();
            }
            return;
        }
        // 默认仍是原来的 Web 模式，Vue 页面通过 HTTP 调用后端。
        SpringApplication.run(CarSalesApplication.class, args);
    }
}
