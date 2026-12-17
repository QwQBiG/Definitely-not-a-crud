package com.carsales.core.dto;

import com.carsales.core.enums.UserRole;

/** 管理员新增用户时提交的数据。 */
public class CreateUserRequest {
    // 新用户的登录名，必须由字母、数字或下划线组成且不能重复。
    private String username;
    // 初始密码，业务层只保存它的 BCrypt 密文。
    private String password;
    // 页面显示名称。
    private String displayName;
    // 新用户的角色：ADMIN 管理员或 SALES 销售员。
    private UserRole role;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
}
