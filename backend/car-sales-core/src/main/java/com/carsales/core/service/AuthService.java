package com.carsales.core.service;

import com.carsales.core.dto.LoginRequest;
import com.carsales.core.dto.LoginResult;
import com.carsales.core.dto.UserView;

/** 登录、读取当前用户、退出登录的业务接口。 */
public interface AuthService {
    /** 校验用户名和密码，成功后生成令牌并存入 TokenStore。 */
    LoginResult login(LoginRequest request);
    /** 根据请求携带的令牌返回当前用户；令牌无效时抛出未登录异常。 */
    UserView getCurrentUser(String token);
    /** 删除令牌，使用户立即退出登录。 */
    void logout(String token);
}
