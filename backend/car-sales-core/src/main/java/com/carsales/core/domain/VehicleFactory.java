package com.carsales.core.domain;

import com.carsales.core.exception.BusinessException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/**
 * 车型工厂：根据类别代码创建对应的汽车子类对象。
 * 页面和统计代码只需要拿到 Vehicle，具体是哪个子类由这里统一决定。
 */
public final class VehicleFactory {
    private VehicleFactory() {
        // 工具类不需要创建对象，所以构造方法设为私有。
    }

    /** 返回系统支持的车型类别代码，新增品牌时只允许从这些值中选择。 */
    public static List<String> supportedCategoryCodes() {
        return Arrays.asList("LUXURY", "FAMILY", "ECONOMY");
    }

    /**
     * 创建汽车对象。
     * 父类引用 Vehicle 指向不同的子类对象，调用提成方法时表现不同，这就是多态。
     */
    public static Vehicle create(String categoryCode, String brandName, BigDecimal unitPrice) {
        if ("LUXURY".equals(categoryCode)) {
            return new LuxuryVehicle(brandName, unitPrice);
        }
        if ("FAMILY".equals(categoryCode)) {
            return new FamilyVehicle(brandName, unitPrice);
        }
        if ("ECONOMY".equals(categoryCode)) {
            return new EconomyVehicle(brandName, unitPrice);
        }
        throw new BusinessException("不支持的车型类别：" + categoryCode);
    }
}
