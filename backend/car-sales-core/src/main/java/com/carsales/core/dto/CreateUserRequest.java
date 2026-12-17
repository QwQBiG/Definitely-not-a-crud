package com.carsales.core.dto;

import com.carsales.core.enums.UserRole;

/** 管理员新增用户时提交的数据。 */
public class CreateUserRequest {
    private String username;
    private String password;
    private String displayName;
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

