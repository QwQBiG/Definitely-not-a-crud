package com.carsales.core.domain;

import java.math.BigDecimal;

/**
 * 家用型汽车：例如中华、东风，提成比例 1.5%，质保 4 年。
 */
public class FamilyVehicle extends Vehicle {
    public FamilyVehicle(String brandName, BigDecimal unitPrice) {
        super(brandName, unitPrice);
    }

    @Override
    public String getCategoryCode() {
        return "FAMILY";
    }

    @Override
    public String getCategoryName() {
        return "家用型";
    }

    @Override
    public int getWarrantyYears() {
        return 4;
    }

    @Override
    public BigDecimal getCommissionRate() {
        return new BigDecimal("0.0150");
    }
}

