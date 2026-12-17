package com.carsales.core.gateway;

/**
 * 密码加密工具的抽象接口。
 * 核心代码只调用 encode（生成密文）和 matches（核对密码），不依赖具体的加密库。
 */
public interface PasswordEncryptor {
    String encode(String rawPassword);
    boolean matches(String rawPassword, String encodedPassword);
}

