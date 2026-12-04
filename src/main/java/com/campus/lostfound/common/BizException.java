package com.campus.lostfound.common;

/**
 * 业务异常，由全局异常处理器统一转换为标准响应。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(String message) {
        this(ErrorCode.BIZ_ERROR, message);
    }

    public int getCode() {
        return code;
    }
}
