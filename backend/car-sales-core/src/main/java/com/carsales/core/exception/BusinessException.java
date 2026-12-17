package com.carsales.core.exception;

/**
 * 业务异常：用户输入或操作不符合业务规则时抛出。
 * 例如“销售数量必须大于 0”“该品牌已有销售记录，不能删除”。
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}

