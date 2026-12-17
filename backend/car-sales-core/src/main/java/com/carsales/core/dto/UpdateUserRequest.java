package com.carsales.core.dto;

import com.carsales.core.enums.UserRole;

/** 管理员修改用户时提交的数据。password 可以为空，为空表示不修改密码。 */
public class UpdateUserRequest {
    // 修改后的显示名称。
    private String displayName;
    // 修改后的角色。
    private UserRole role;
    // 是否启用账号。
    private Boolean enabled;
    // 新密码；为空或只有空格时保持原密码不变。
    private String password;

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
