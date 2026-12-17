package com.carsales.core.dto;

/** 登录成功后返回给页面的数据：令牌、有效秒数、当前用户信息。 */
public class LoginResult {
    // 一串随机字符，页面之后每次请求都把它放在 Authorization 请求头里。
    private final String token;
    // 令牌有效时间（秒），页面可以用它显示“登录状态还剩多久”。
    private final long expiresInSeconds;
    // 登录人的安全视图对象，不包含密码密文。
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
