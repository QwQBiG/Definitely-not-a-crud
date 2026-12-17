package com.carsales.core.dto;

/** 登录接口收到的数据：用户名和原始密码。 */
public class LoginRequest {
    // 用户在登录框里输入的登录名，后端会先去掉首尾空格再查询。
    private String username;
    // 用户输入的原始密码，只在本次登录校验中使用，不会保存到数据库或日志。
    private String password;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
