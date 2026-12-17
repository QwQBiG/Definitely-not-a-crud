package com.carsales.core.gateway;

/**
 * 登录令牌存储的抽象接口。
 * 业务核心只关心“保存、查用户编号、删除”，真正存到 Redis 的实现放在 Spring Boot 外壳里。
 */
public interface TokenStore {
    /** 保存令牌和它对应的用户编号，ttlSeconds 秒后自动过期。 */
    void save(String token, Long userId, long ttlSeconds);

    /** 根据令牌找用户编号；令牌不存在或已过期时返回 null。 */
    Long findUserId(String token);

    /** 删除令牌，用于退出登录。 */
    void remove(String token);
}

