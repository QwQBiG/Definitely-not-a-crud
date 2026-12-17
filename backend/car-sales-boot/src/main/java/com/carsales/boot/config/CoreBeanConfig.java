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
    /** 提供 BCrypt 密码加密器，核心模块只通过 PasswordEncryptor 接口使用它。 */
    public PasswordEncryptor passwordEncryptor() {
        return new BCryptPasswordEncryptor();
    }

    @Bean
    /** 把用户仓库、令牌存储、密码加密器通过构造方法交给登录业务对象。 */
    public AuthService authService(UserRepository userRepository, com.carsales.core.gateway.TokenStore tokenStore,
                                   PasswordEncryptor passwordEncryptor) {
        return new AuthServiceImpl(userRepository, tokenStore, passwordEncryptor);
    }

    @Bean
    /** 组装用户管理业务对象。 */
    public UserService userService(UserRepository userRepository, PasswordEncryptor passwordEncryptor) {
        return new UserServiceImpl(userRepository, passwordEncryptor);
    }

    @Bean
    /** 组装品牌管理业务对象，并传入销售记录仓库做删除前引用检查。 */
    public BrandService brandService(BrandRepository brandRepository, SalesRecordRepository salesRecordRepository) {
        return new BrandServiceImpl(brandRepository, salesRecordRepository);
    }

    @Bean
    /** 组装销售记录业务对象。 */
    public SalesService salesService(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository) {
        return new SalesServiceImpl(salesRecordRepository, brandRepository);
    }

    @Bean
    /** 组装统计业务对象，统计时同时需要销售记录和品牌规则。 */
    public StatisticsService statisticsService(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository) {
        return new StatisticsServiceImpl(salesRecordRepository, brandRepository);
    }

    @Bean
    /** 组装导入业务对象，需要销售记录、品牌和日志三类仓库。 */
    public ImportService importService(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository,
                                       ImportLogRepository importLogRepository) {
        return new ImportServiceImpl(salesRecordRepository, brandRepository, importLogRepository);
    }

    @Bean
    /** 提供无状态的 Excel 读取器，每次调用都会创建并关闭自己的工作簿对象。 */
    public SalesWorkbookReader salesWorkbookReader() {
        return new SalesWorkbookReader();
    }

    @Bean
    /** 提供无状态的 Excel 写出器。 */
    public SalesWorkbookWriter salesWorkbookWriter() {
        return new SalesWorkbookWriter();
    }
}
