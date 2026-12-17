package com.carsales.core.domain;

import java.math.BigDecimal;

/**
 * 豪华型汽车：例如红旗，单价较高，提成比例和质保年限也更高。
 * extends 表示继承 Vehicle，自动拥有父类的 brandName、unitPrice 和 calculateCommission。
 */
public class LuxuryVehicle extends Vehicle {
    public LuxuryVehicle(String brandName, BigDecimal unitPrice) {
        super(brandName, unitPrice);
    }

    @Override
    public String getCategoryCode() {
        return "LUXURY";
    }

    @Override
    public String getCategoryName() {
        return "豪华型";
    }

    @Override
    public int getWarrantyYears() {
        return 5;
    }

    @Override
    public BigDecimal getCommissionRate() {
        return new BigDecimal("0.0200");
    }
}

