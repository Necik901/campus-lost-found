package com.campus.lostfound.domain.enums;

/**
 * 信息类型：失物 / 招领。
 */
public enum ItemType {

    /** 我丢了东西，发布寻物启事 */
    LOST("失物"),
    /** 我捡到东西，发布招领启事 */
    FOUND("招领");

    private final String label;

    ItemType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** 与之互补的类型，用于匹配候选集筛选。 */
    public ItemType opposite() {
        return this == LOST ? FOUND : LOST;
    }
}
