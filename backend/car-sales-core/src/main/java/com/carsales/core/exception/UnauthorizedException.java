package com.carsales.core.exception;

/**
 * 未登录或登录凭证失效时抛出的异常。
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}

