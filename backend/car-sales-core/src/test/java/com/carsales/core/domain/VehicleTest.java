package com.carsales.core.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 验证抽象父类、三个子类以及多态提成计算。 */
class VehicleTest {
    @Test
    void differentVehicleTypesHaveDifferentPolicies() {
        Vehicle luxury = VehicleFactory.create("LUXURY", "红旗", new BigDecimal("319800"));
        Vehicle family = VehicleFactory.create("FAMILY", "东风", new BigDecimal("107800"));
        Vehicle economy = VehicleFactory.create("ECONOMY", "吉利", new BigDecimal("54800"));

        assertEquals("豪华型", luxury.getCategoryName());
        assertEquals(5, luxury.getWarrantyYears());
        assertEquals(new BigDecimal("0.0200"), luxury.getCommissionRate());
        assertEquals("家用型", family.getCategoryName());
        assertEquals(4, family.getWarrantyYears());
        assertEquals(new BigDecimal("0.0150"), family.getCommissionRate());
        assertEquals("经济型", economy.getCategoryName());
        assertEquals(3, economy.getWarrantyYears());
        assertEquals(new BigDecimal("0.0100"), economy.getCommissionRate());
    }

    @Test
    void sameParentReferenceCallsDifferentOverriddenBehavior() {
        List<Vehicle> vehicles = Arrays.asList(
                new LuxuryVehicle("红旗", new BigDecimal("319800")),
                new FamilyVehicle("东风", new BigDecimal("107800")),
                new EconomyVehicle("吉利", new BigDecimal("54800"))
        );
        BigDecimal amount = new BigDecimal("10000.00");

        assertEquals(new BigDecimal("200.00"), vehicles.get(0).calculateCommission(amount));
        assertEquals(new BigDecimal("150.00"), vehicles.get(1).calculateCommission(amount));
        assertEquals(new BigDecimal("100.00"), vehicles.get(2).calculateCommission(amount));
        assertEquals(new BigDecimal("0.00"), vehicles.get(0).calculateCommission(null));
    }
}

