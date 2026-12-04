package com.campus.lostfound.domain.enums;

/**
 * 物品信息状态。
 *
 * <pre>
 * PUBLISHED ──申请认领──> CLAIMING ──管理员通过──> CLAIMED ──确认归还──> CLOSED
 *     │                      │
 *     ├──下架──────────────> OFFLINE（可由发布者重新上架为 PUBLISHED）
 *     └──匹配到候选────────> MATCHED（仅标记，不影响认领）
 * </pre>
 */
public enum ItemStatus {

    PUBLISHED("待认领"),
    MATCHED("已匹配"),
    CLAIMING("认领审核中"),
    CLAIMED("已确认认领"),
    CLOSED("已完成"),
    OFFLINE("已下架");

    private final String label;

    ItemStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 是否仍可接受新的认领申请。 */
    public boolean isClaimable() {
        return this == PUBLISHED || this == MATCHED;
    }
}
