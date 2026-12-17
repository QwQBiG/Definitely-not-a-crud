package com.carsales.core.model;

import com.carsales.core.enums.UserRole;

/**
 * 数据库 sys_user 表的一行：一个系统账号。
 * 这个类只保存数据，具体登录和校验规则写在 UserService、AuthService 里。
 */
public class UserAccount {
    /** 主键，新增前为 null，插入数据库后由数据库生成。 */
    private Long id;
    /** 登录名，不允许重复。 */
    private String username;
    /** 加密后的密码，只保存 BCrypt 密文，绝不保存原始密码。 */
    private String passwordHash;
    /** 页面和导航栏上显示的名字。 */
    private String displayName;
    /** 角色：ADMIN 管理员，SALES 销售员。 */
    private UserRole role;
    /** 是否启用，false 表示账号被停用，不能登录。 */
    private Boolean enabled;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
}

