package com.campus.lostfound.domain.enums;

/**
 * 订单流转事件，状态机以「事件驱动」方式推进。
 */
public enum OrderEvent {

    /** 提交认领申请 */
    SUBMIT,
    /** 管理员审核通过 */
    APPROVE,
    /** 管理员驳回 */
    REJECT,
    /** 申请人/管理员取消 */
    CANCEL,
    /** 线下交接完成，确认归还 */
    COMPLETE,
    /** 超时未处理，系统置为失效 */
    EXPIRE;

    public String getLabel() {
        return switch (this) {
            case SUBMIT -> "提交申请";
            case APPROVE -> "审核通过";
            case REJECT -> "驳回申请";
            case CANCEL -> "取消订单";
            case COMPLETE -> "确认完成";
            case EXPIRE -> "超时失效";
        };
    }
}
