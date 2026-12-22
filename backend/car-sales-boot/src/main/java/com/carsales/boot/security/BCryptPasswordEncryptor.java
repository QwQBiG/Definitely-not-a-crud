package com.carsales.boot.security;

import com.carsales.core.gateway.PasswordEncryptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 使用 BCrypt 算法加密和核对密码。同一个密码每次加密结果都不同，但 matches 能正确比对。
 */
public class BCryptPasswordEncryptor implements PasswordEncryptor {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    /** 把原始密码用 BCrypt 加盐哈希成不可逆密文，每次结果不同，用于写入数据库。 */
    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    /** 核对用户输入的原始密码与数据库中的 BCrypt 密文是否匹配，不进行解密。 */
    public boolean matches(String rawPassword, String encodedPassword) {
        return encodedPassword != null && encoder.matches(rawPassword, encodedPassword);
    }
}
