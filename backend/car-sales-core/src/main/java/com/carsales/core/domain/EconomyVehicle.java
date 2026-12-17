package com.carsales.core.domain;

import java.math.BigDecimal;

/**
 * 经济型汽车：例如昌河、吉利，提成比例 1%，质保 3 年。
 */
public class EconomyVehicle extends Vehicle {
    public EconomyVehicle(String brandName, BigDecimal unitPrice) {
        super(brandName, unitPrice);
    }

    @Override
    public String getCategoryCode() {
        return "ECONOMY";
    }

    @Override
    public String getCategoryName() {
        return "经济型";
    }

    @Override
    public int getWarrantyYears() {
        return 3;
    }

    @Override
    public BigDecimal getCommissionRate() {
        return new BigDecimal("0.0100");
    }
}

