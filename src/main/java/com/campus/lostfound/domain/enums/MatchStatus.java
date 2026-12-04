package com.campus.lostfound.domain.enums;

/**
 * 匹配记录处理状态。
 */
public enum MatchStatus {

    NEW("待处理"),
    CONFIRMED("已确认"),
    IGNORED("已忽略");

    private final String label;

    MatchStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
