package com.carsales.core.enums;

/**
 * 系统里的两种用户角色。
 * 枚举就是一组固定的值，这里只允许“管理员”和“销售员”两种。
 */
public enum UserRole {
    /** 管理员：可以管理用户、品牌、导入数据，也能删除销售记录。 */
    ADMIN("管理员"),
    /** 销售员：可以查看数据、新增和修改销售记录，不能做管理员操作。 */
    SALES("销售员");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    /** 返回给页面显示的中文名称。 */
    public String getLabel() {
        return label;
    }
}

