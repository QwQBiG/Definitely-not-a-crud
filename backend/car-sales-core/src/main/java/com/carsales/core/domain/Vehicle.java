package com.carsales.core.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 汽车抽象父类：所有车型都有的共同属性和共同行为放在这里。
 *
 * “抽象类”的意思是：它只描述汽车应该有什么，不能直接 new 一辆“抽象汽车”。
 * 真正创建对象时要使用它的子类，例如 LuxuryVehicle、FamilyVehicle、EconomyVehicle。
 */
public abstract class Vehicle {
    /** 品牌名称，所有子类共用。 */
    private final String brandName;
    /** 当前指导价，所有子类共用。 */
    private final BigDecimal unitPrice;

    /** 子类创建对象时先调用这里，把品牌和价格保存好。 */
    protected Vehicle(String brandName, BigDecimal unitPrice) {
        this.brandName = brandName;
        this.unitPrice = unitPrice;
    }

    public String getBrandName() {
        return brandName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    /** 每个子类必须说明自己的类别代码。 */
    public abstract String getCategoryCode();

    /** 每个子类必须说明自己的中文类别名称。 */
    public abstract String getCategoryName();

    /** 整车质保年限，不同子类可以给不同答案。 */
    public abstract int getWarrantyYears();

    /** 销售提成比例，例如 0.0200 表示 2%。 */
    public abstract BigDecimal getCommissionRate();

    /**
     * 计算预计销售提成。这是父类写好的通用步骤，内部调用 getCommissionRate()。
     * 同一个方法在不同子类对象上会得到不同结果，这就是“多态”。
     */
    public BigDecimal calculateCommission(BigDecimal salesAmount) {
        if (salesAmount == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        // 提成 = 销售额 × 提成比例，最后保留两位小数并四舍五入。
        return salesAmount.multiply(getCommissionRate()).setScale(2, RoundingMode.HALF_UP);
    }
}

