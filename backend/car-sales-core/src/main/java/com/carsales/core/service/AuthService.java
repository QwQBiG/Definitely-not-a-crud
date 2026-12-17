package com.carsales.core.service;

import com.carsales.core.dto.LoginRequest;
import com.carsales.core.dto.LoginResult;
import com.carsales.core.dto.UserView;

/** 登录、读取当前用户、退出登录的业务接口。 */
public interface AuthService {
    LoginResult login(LoginRequest request);
    UserView getCurrentUser(String token);
    void logout(String token);
}

