package com.campus.lostfound.service.match;

/**
 * 匹配打分明细。
 *
 * @param score         综合得分
 * @param textScore     文本相似度
 * @param categoryScore 分类一致性
 * @param locationScore 地点相近度
 * @param timeScore     时间合理性
 * @param reason        可读的匹配理由
 */
public record MatchResult(
        double score,
        double textScore,
        double categoryScore,
        double locationScore,
        double timeScore,
        String reason) {

    public boolean aboveThreshold(double threshold) {
        return score >= threshold;
    }
}
