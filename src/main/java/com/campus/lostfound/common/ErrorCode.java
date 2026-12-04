package com.campus.lostfound.common;

/**
 * 业务状态码。
 */
public final class ErrorCode {

    public static final int BIZ_ERROR = 1000;
    public static final int PARAM_ERROR = 1001;
    public static final int UNAUTHORIZED = 1002;
    public static final int FORBIDDEN = 1003;
    public static final int NOT_FOUND = 1004;
    public static final int CONFLICT = 1005;
    public static final int ILLEGAL_STATE = 1006;
    public static final int SYSTEM_ERROR = 9999;

    private ErrorCode() {
    }
}
