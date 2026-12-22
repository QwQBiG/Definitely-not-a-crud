package com.carsales.boot.security;

import com.carsales.core.gateway.TokenStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 用 Redis 保存登录令牌。
 * Redis 的键会自动过期，所以用户登录两小时后令牌自动失效，不需要定时任务清理。
 */
@Component
public class RedisTokenStore implements TokenStore {
    private static final String KEY_PREFIX = "car-sales:login:token:";

    private final StringRedisTemplate redisTemplate;

    public RedisTokenStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    /** 把“令牌 → 用户编号”写入 Redis，并设置 ttlSeconds 秒后自动过期。 */
    public void save(String token, Long userId, long ttlSeconds) {
        redisTemplate.opsForValue().set(KEY_PREFIX + token, String.valueOf(userId), Duration.ofSeconds(ttlSeconds));
    }

    @Override
    /** 用令牌拼出 Redis key 并读取用户编号；不存在或值格式异常都返回 null。 */
    public Long findUserId(String token) {
        String value = redisTemplate.opsForValue().get(KEY_PREFIX + token);
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    /** 删除令牌对应的 Redis key，使用户退出后该令牌立即失效。 */
    public void remove(String token) {
        redisTemplate.delete(KEY_PREFIX + token);
    }
}
