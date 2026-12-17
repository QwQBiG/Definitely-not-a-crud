package com.carsales.boot.config;

import com.carsales.boot.security.BCryptPasswordEncryptor;
import com.carsales.core.gateway.PasswordEncryptor;
import com.carsales.core.repository.BrandRepository;
import com.carsales.core.repository.ImportLogRepository;
import com.carsales.core.repository.SalesRecordRepository;
import com.carsales.core.repository.UserRepository;
import com.carsales.core.service.AuthService;
import com.carsales.core.service.BrandService;
import com.carsales.core.service.ImportService;
import com.carsales.core.service.SalesService;
import com.carsales.core.service.StatisticsService;
import com.carsales.core.service.UserService;
import com.carsales.core.service.impl.AuthServiceImpl;
import com.carsales.core.service.impl.BrandServiceImpl;
import com.carsales.core.service.impl.ImportServiceImpl;
import com.carsales.core.service.impl.SalesServiceImpl;
import com.carsales.core.service.impl.StatisticsServiceImpl;
import com.carsales.core.service.impl.UserServiceImpl;
import com.carsales.excel.SalesWorkbookReader;
import com.carsales.excel.SalesWorkbookWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 把纯 Java 业务类装配成 Spring 容器里的对象。
 * 业务实现类本身没有 @Service 等注解，依赖关系全部在这里用普通 new 和构造方法参数连起来。
 */
@Configuration
public class CoreBeanConfig {
    @Bean
    public PasswordEncryptor passwordEncryptor() {
        return new BCryptPasswordEncryptor();
    }

    @Bean
    public AuthService authService(UserRepository userRepository, com.carsales.core.gateway.TokenStore tokenStore,
                                   PasswordEncryptor passwordEncryptor) {
        return new AuthServiceImpl(userRepository, tokenStore, passwordEncryptor);
    }

    @Bean
    public UserService userService(UserRepository userRepository, PasswordEncryptor passwordEncryptor) {
        return new UserServiceImpl(userRepository, passwordEncryptor);
    }

    @Bean
    public BrandService brandService(BrandRepository brandRepository, SalesRecordRepository salesRecordRepository) {
        return new BrandServiceImpl(brandRepository, salesRecordRepository);
    }

    @Bean
    public SalesService salesService(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository) {
        return new SalesServiceImpl(salesRecordRepository, brandRepository);
    }

    @Bean
    public StatisticsService statisticsService(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository) {
        return new StatisticsServiceImpl(salesRecordRepository, brandRepository);
    }

    @Bean
    public ImportService importService(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository,
                                       ImportLogRepository importLogRepository) {
        return new ImportServiceImpl(salesRecordRepository, brandRepository, importLogRepository);
    }

    @Bean
    public SalesWorkbookReader salesWorkbookReader() {
        return new SalesWorkbookReader();
    }

    @Bean
    public SalesWorkbookWriter salesWorkbookWriter() {
        return new SalesWorkbookWriter();
    }
}

