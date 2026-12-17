package com.carsales.core.exception;

/**
 * 已经登录，但当前角色没有权限做这件事时抛出。
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}

