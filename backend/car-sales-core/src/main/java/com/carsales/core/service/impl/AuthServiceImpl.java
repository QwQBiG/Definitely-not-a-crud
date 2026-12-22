package com.carsales.core.service.impl;

import com.carsales.core.dto.LoginRequest;
import com.carsales.core.dto.LoginResult;
import com.carsales.core.dto.UserView;
import com.carsales.core.exception.UnauthorizedException;
import com.carsales.core.gateway.PasswordEncryptor;
import com.carsales.core.gateway.TokenStore;
import com.carsales.core.model.UserAccount;
import com.carsales.core.repository.UserRepository;
import com.carsales.core.service.AuthService;

import java.util.UUID;

/**
 * 登录业务实现。
 * 步骤：查用户 → 核对密码 → 生成随机令牌 → 把“令牌对应哪个用户”存进 TokenStore（实际是 Redis）。
 */
public class AuthServiceImpl implements AuthService {
    /** 登录令牌有效时间：2 小时。 */
    public static final long TOKEN_TTL_SECONDS = 7200;

    private final UserRepository userRepository;
    private final TokenStore tokenStore;
    private final PasswordEncryptor passwordEncryptor;

    public AuthServiceImpl(UserRepository userRepository, TokenStore tokenStore, PasswordEncryptor passwordEncryptor) {
        this.userRepository = userRepository;
        this.tokenStore = tokenStore;
        this.passwordEncryptor = passwordEncryptor;
    }

    @Override
    /** 登录：校验输入 → 查用户 → BCrypt 核对密码 → 判断启用 → 生成 UUID 令牌 → 写入 TokenStore，返回令牌和用户视图。 */
    public LoginResult login(LoginRequest request) {
        if (request == null || isBlank(request.getUsername()) || isBlank(request.getPassword())) {
            throw new UnauthorizedException("请输入用户名和密码");
        }
        String username = request.getUsername().trim();
        UserAccount account = userRepository.findByUsername(username);
        // 用户不存在和密码错误给同一个提示，避免别人借此判断哪些用户名存在。
        if (account == null || !passwordEncryptor.matches(request.getPassword(), account.getPasswordHash())) {
            throw new UnauthorizedException("用户名或密码错误");
        }
        if (!Boolean.TRUE.equals(account.getEnabled())) {
            throw new UnauthorizedException("账号已停用，请联系管理员");
        }
        // UUID 生成的字符串几乎不会重复，去掉横线后作为随机的登录令牌。
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenStore.save(token, account.getId(), TOKEN_TTL_SECONDS);
        return new LoginResult(token, TOKEN_TTL_SECONDS, toView(account));
    }

    @Override
    public UserView getCurrentUser(String token) {
        if (isBlank(token)) {
            throw new UnauthorizedException("请先登录");
        }
        Long userId = tokenStore.findUserId(token);
        if (userId == null) {
            throw new UnauthorizedException("登录已过期，请重新登录");
        }
        UserAccount account = userRepository.findById(userId);
        if (account == null || !Boolean.TRUE.equals(account.getEnabled())) {
            tokenStore.remove(token);
            throw new UnauthorizedException("账号不可用，请重新登录");
        }
        return toView(account);
    }

    @Override
    /** 退出登录：令牌不为空时让 TokenStore 删除它，令牌立即失效。 */
    public void logout(String token) {
        if (!isBlank(token)) {
            tokenStore.remove(token);
        }
    }

    /** 把数据库账号转成可以安全返回给前端的视图对象。 */
    public static UserView toView(UserAccount account) {
        return new UserView(account.getId(), account.getUsername(), account.getDisplayName(),
                account.getRole(), Boolean.TRUE.equals(account.getEnabled()));
    }

    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
