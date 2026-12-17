package com.carsales.core.dto;

import com.carsales.core.enums.UserRole;

/** 返回给页面的用户信息，故意不包含 passwordHash，避免泄露密码密文。 */
public class UserView {
    // 用户主键，修改或删除用户时用它定位。
    private Long id;
    // 登录名，例如 admin。
    private String username;
    // 中文显示名称，例如“系统管理员”。
    private String displayName;
    // 角色枚举，序列化为 ADMIN 或 SALES。
    private UserRole role;
    // true 表示允许登录；false 表示账号已停用。
    private boolean enabled;

    public UserView() {
    }

    public UserView(Long id, String username, String displayName, UserRole role, boolean enabled) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.role = role;
        this.enabled = enabled;
    }

    /** 页面显示用的中文角色名，随 role 一起返回，前端不用自己写翻译表。 */
    public String getRoleLabel() {
        return role == null ? "" : role.getLabel();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
