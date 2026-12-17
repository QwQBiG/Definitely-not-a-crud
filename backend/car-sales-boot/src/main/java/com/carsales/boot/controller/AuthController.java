package com.carsales.boot.controller;

import com.carsales.boot.security.AuthInterceptor;
import com.carsales.core.dto.LoginRequest;
import com.carsales.core.dto.LoginResult;
import com.carsales.core.dto.UserView;
import com.carsales.core.service.AuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;

/** 登录、退出、获取当前用户信息的接口。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 登录接口不需要令牌，其他接口都会被 AuthInterceptor 检查。 */
    @PostMapping("/login")
    public LoginResult login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserView me(@RequestAttribute(AuthInterceptor.CURRENT_USER) UserView user) {
        return user;
    }

    @PostMapping("/logout")
    public Map<String, String> logout(@RequestAttribute(AuthInterceptor.CURRENT_TOKEN) String token) {
        authService.logout(token);
        return Collections.singletonMap("message", "已退出登录");
    }
}

