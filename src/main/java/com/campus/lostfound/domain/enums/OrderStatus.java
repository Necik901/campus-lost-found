package com.campus.lostfound.domain.enums;

/**
 * 认领订单状态。
 */
public enum OrderStatus {

    PENDING("待审核"),
    APPROVED("审核通过"),
    REJECTED("已驳回"),
    CANCELLED("已取消"),
    COMPLETED("已完成"),
    EXPIRED("已失效");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 终态不可再流转。 */
    public boolean isFinal() {
        return this == REJECTED || this == CANCELLED || this == COMPLETED || this == EXPIRED;
    }

    /** 是否占用物品的认领名额。 */
    public boolean isActive() {
        return this == PENDING || this == APPROVED;
    }
}
