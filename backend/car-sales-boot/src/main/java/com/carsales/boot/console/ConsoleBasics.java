package com.carsales.boot.console;

import com.carsales.core.domain.Vehicle;
import com.carsales.core.domain.VehicleFactory;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.model.SalesRecord;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 终端版的 Java 基础演示。
 *
 * 这里不访问数据库、不依赖 Spring，只用 JDK 和项目里的纯 Java 核心类：
 * 通过几段可以直接运行的小程序展示类与对象、封装、继承、多态、集合循环和异常。
 */
public class ConsoleBasics {
    /** 读取一行输入的统一入口，由 ConsoleMenu 提供：真实终端用 Console，重定向测试退回 Scanner。 */
    @FunctionalInterface
    public interface LineReader {
        String readLine(String prompt);
    }

    /** 终端演示菜单：读取用户输入的数字，调用对应的小演示。 */
    public void showMenu(LineReader reader, Runnable clearPage) {
        while (true) {
            // 每一页先清屏，菜单始终从窗口顶部开始显示，旧输出不会把内容顶到看不见的位置。
            clearPage.run();
            System.out.println();
            System.out.println("──────────── Java 基础演示 ────────────");
            System.out.println("  1. 继承与多态：不同车型的质保和提成");
            System.out.println("  2. 封装与金额计算：SalesRecord + BigDecimal");
            System.out.println("  3. for 循环与 Map：按品牌汇总销量和占比");
            System.out.println("  4. 异常处理：if 校验不通过就抛出业务异常");
            System.out.println("  5. 依次运行以上全部演示");
            System.out.println("  0. 返回上一级菜单");
            String choice = reader.readLine("请选择：");
            if (choice == null || "0".equals(choice)) {
                return;
            }
            switch (choice) {
                case "1":
                    demoVehiclePolymorphism();
                    break;
                case "2":
                    demoRecordAndAmount();
                    break;
                case "3":
                    demoStatisticsLoop();
                    break;
                case "4":
                    demoBusinessException();
                    break;
                case "5":
                    demoVehiclePolymorphism();
                    demoRecordAndAmount();
                    demoStatisticsLoop();
                    demoBusinessException();
                    break;
                default:
                    System.out.println("没有这个选项，请输入 0～5。");
            }
            // 输出结束后停住等待回车，用户看完这一页再回到菜单，不会出现提示符被挤在最后一行的情况。
            reader.readLine("按回车返回演示菜单……");
        }
    }

    /** 演示一：父类引用指向不同子类对象，同一个提成方法得到不同结果。 */
    private void demoVehiclePolymorphism() {
        System.out.println("\n【演示一】继承、抽象类与多态");
        // Vehicle 是父类类型，右边实际创建的是三个不同的子类对象。
        List<Vehicle> vehicles = new ArrayList<>();
        vehicles.add(VehicleFactory.create("LUXURY", "红旗", new BigDecimal("319800.00")));
        vehicles.add(VehicleFactory.create("FAMILY", "东风", new BigDecimal("107800.00")));
        vehicles.add(VehicleFactory.create("ECONOMY", "吉利", new BigDecimal("54800.00")));

        BigDecimal sampleSales = new BigDecimal("1000000.00");
        System.out.println("假设某品牌销售额为 " + sampleSales.toPlainString() + " 元：");
        for (Vehicle vehicle : vehicles) {
            // 同一个 vehicle.calculateCommission 调用，会根据真实子类选择不同提成比例。
            BigDecimal commission = vehicle.calculateCommission(sampleSales);
            System.out.printf("  %-4s %-4s 质保 %d 年 提成比例 %s%% 预计提成 %s 元%n",
                    vehicle.getBrandName(), vehicle.getCategoryName(), vehicle.getWarrantyYears(),
                    vehicle.getCommissionRate().multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString(),
                    commission.toPlainString());
        }
        System.out.println("结论：父类引用指向子类对象，调用被重写的方法表现出不同行为，这就是多态。");
    }

    /** 演示二：用 private 字段和 getter/setter 封装，用 BigDecimal 精确计算销售额。 */
    private void demoRecordAndAmount() {
        System.out.println("\n【演示二】类的封装与 BigDecimal 金额计算");
        SalesRecord record = new SalesRecord();
        // 通过公开的 setter 赋值，private 字段不能被外部直接修改。
        record.setBrandName("红旗");
        record.setSalesQuantity(1310);
        record.setUnitPrice(new BigDecimal("319800.00"));

        // 与 SalesServiceImpl.calculateAmount 相同的公式：单价 × 数量，保留两位小数。
        BigDecimal amount = record.getUnitPrice()
                .multiply(BigDecimal.valueOf(record.getSalesQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
        record.setSalesAmount(amount);

        System.out.println("品牌 getter：" + record.getBrandName());
        System.out.println("销量 getter：" + record.getSalesQuantity() + " 辆");
        System.out.println("单价 getter：" + record.getUnitPrice().toPlainString() + " 元");
        System.out.println("销售额 = 319800.00 × 1310 = " + record.getSalesAmount().toPlainString() + " 元");
        System.out.println("说明：金额用 BigDecimal，不用 double，避免小数精度误差。");
    }

    /** 演示三：增强 for 遍历，用 Map 按品牌累加，再计算每个品牌占比。 */
    private void demoStatisticsLoop() {
        System.out.println("\n【演示三】for 循环 + Map 汇总品牌销量");
        // 为了不连接数据库，这里直接准备五条内存中的示例记录。
        List<SalesRecord> records = new ArrayList<>();
        addQuantity(records, "红旗", 12050);
        addQuantity(records, "东风", 11344);
        addQuantity(records, "中华", 9733);
        addQuantity(records, "吉利", 12726);
        addQuantity(records, "昌河", 11867);

        Map<String, Long> quantityByBrand = new LinkedHashMap<>();
        long total = 0L;
        for (SalesRecord record : records) {
            String brand = record.getBrandName();
            long oldQuantity = quantityByBrand.getOrDefault(brand, 0L);
            long newQuantity = oldQuantity + record.getSalesQuantity();
            quantityByBrand.put(brand, newQuantity);
            total = total + record.getSalesQuantity();
        }

        System.out.println("品牌    销量(辆)    占比");
        for (Map.Entry<String, Long> entry : quantityByBrand.entrySet()) {
            // 占比 = 品牌销量 × 100 ÷ 总销量，保留两位小数。
            BigDecimal percent = BigDecimal.valueOf(entry.getValue())
                    .multiply(new BigDecimal("100"))
                    .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
            System.out.printf("  %-4s %8d   %s%%%n", entry.getKey(), entry.getValue(), percent.toPlainString());
        }
        System.out.println("总销量：" + total + " 辆");
        System.out.println("说明：Map 的 key 是品牌名，value 是累计销量；for 每取出一条记录就累加一次。");
    }

    /** 往演示列表里放一条记录：只填演示需要的品牌和销量。 */
    private void addQuantity(List<SalesRecord> records, String brandName, int quantity) {
        SalesRecord record = new SalesRecord();
        record.setBrandName(brandName);
        record.setSalesQuantity(quantity);
        records.add(record);
    }

    /** 演示四：不满足业务规则时用 throw 抛出异常，调用处用 try-catch 给出友好提示。 */
    private void demoBusinessException() {
        System.out.println("\n【演示四】if 校验与自定义业务异常");
        String[] passwords = {"123", "abc@123456"};
        for (String password : passwords) {
            try {
                checkPassword(password);
                System.out.println("密码 [" + password + "] 校验通过。");
            } catch (BusinessException e) {
                // 捕获自定义异常后只打印 message，不把程序崩溃给用户看。
                System.out.println("密码 [" + password + "] 校验失败：" + e.getMessage());
            }
        }
        System.out.println("说明：throw 会立刻结束当前方法，由调用者 try-catch 处理。");
    }

    /** 与 UserServiceImpl.checkPassword 相同的入门版校验：null 或长度不在 6～50 就抛异常。 */
    private void checkPassword(String password) {
        if (password == null || password.length() < 6 || password.length() > 50) {
            throw new BusinessException("密码长度必须在 6～50 位之间");
        }
    }

}
