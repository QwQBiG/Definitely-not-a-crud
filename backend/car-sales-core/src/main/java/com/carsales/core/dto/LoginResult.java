package com.carsales.core.dto;

/** 登录成功后返回给页面的数据：令牌、有效秒数、当前用户信息。 */
public class LoginResult {
    private final String token;
    private final long expiresInSeconds;
    private final UserView user;

    public LoginResult(String token, long expiresInSeconds, UserView user) {
        this.token = token;
        this.expiresInSeconds = expiresInSeconds;
        this.user = user;
    }

    public String getToken() { return token; }
    public long getExpiresInSeconds() { return expiresInSeconds; }
    public UserView getUser() { return user; }
}

