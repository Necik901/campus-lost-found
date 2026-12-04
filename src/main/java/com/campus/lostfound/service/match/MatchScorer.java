package com.campus.lostfound.service.match;

import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.enums.ItemCategory;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 多维加权匹配打分器。
 *
 * <p>权重设计依据校园场景的实际区分度：文本特征最能判断「是不是同一件东西」，
 * 因此占 45%；分类是强约束但可由用户选错，占 20%；时间合理性同样占 20%
 * ——拾获时间早于丢失时间基本可判定为不同物品；地点占 15%，因为同一物品
 * 可能被移动（如从教室捡到后交到收发室）。</p>
 */
@Component
public class MatchScorer {

    private static final double W_TEXT = 0.45;
    private static final double W_CATEGORY = 0.20;
    private static final double W_LOCATION = 0.15;
    private static final double W_TIME = 0.20;

    /** 校园常见地标，用于判断地点是否属于同一区域。 */
    private static final List<String> CAMPUS_LANDMARKS = Arrays.asList(
            "图书馆", "食堂", "教学楼", "宿舍", "操场", "体育馆", "实验楼", "行政楼",
            "校医院", "快递站", "超市", "自习室", "教室", "报告厅", "篮球场", "足球场",
            "停车场", "广场", "南门", "北门", "东门", "西门", "学生活动中心", "机房");

    /**
     * 计算「失物 → 招领」的匹配度。
     *
     * @param lost  失物信息（寻物启事）
     * @param found 招领信息（拾获启事）
     */
    public MatchResult score(Item lost, Item found) {
        double textScore = scoreText(lost, found);
        double categoryScore = scoreCategory(lost.getCategory(), found.getCategory());
        double locationScore = scoreLocation(lost.getLocation(), found.getLocation());
        double timeScore = scoreTime(lost, found);

        double total = W_TEXT * textScore
                + W_CATEGORY * categoryScore
                + W_LOCATION * locationScore
                + W_TIME * timeScore;

        return new MatchResult(
                TextSimilarity.round(TextSimilarity.clamp(total), 3),
                TextSimilarity.round(textScore, 3),
                TextSimilarity.round(categoryScore, 3),
                TextSimilarity.round(locationScore, 3),
                TextSimilarity.round(timeScore, 3),
                buildReason(lost, found, textScore, categoryScore, locationScore, timeScore));
    }

    private double scoreText(Item lost, Item found) {
        double titleSim = TextSimilarity.mixedSimilarity(lost.getTitle(), found.getTitle());
        double allSim = TextSimilarity.similarity(
                lost.getTitle(), found.getTitle(), lost.fullText(), found.fullText());
        double score = 0.55 * titleSim + 0.45 * allSim;

        // 颜色是强特征：一致则加权，明确冲突则降权
        String colorA = TextSimilarity.normalize(lost.getColor());
        String colorB = TextSimilarity.normalize(found.getColor());
        if (!colorA.isEmpty() && !colorB.isEmpty()) {
            if (colorA.equals(colorB)) {
                score = Math.min(1d, score + 0.12);
            } else {
                score *= 0.85;
            }
        }
        return TextSimilarity.clamp(score);
    }

    private double scoreCategory(ItemCategory a, ItemCategory b) {
        if (a == null || b == null) {
            return 0.5;
        }
        if (a == b) {
            return 1.0;
        }
        // 有一方没分类正确，不能直接判死，给中等分
        if (a == ItemCategory.OTHER || b == ItemCategory.OTHER) {
            return 0.5;
        }
        return 0.1;
    }

    private double scoreLocation(String a, String b) {
        String la = TextSimilarity.normalize(a);
        String lb = TextSimilarity.normalize(b);
        if (la.isEmpty() || lb.isEmpty()) {
            return 0.5;
        }
        if (la.equals(lb)) {
            return 1.0;
        }
        if (la.contains(lb) || lb.contains(la)) {
            return 0.9;
        }
        Set<String> landmarkA = landmarks(la);
        Set<String> landmarkB = landmarks(lb);
        landmarkA.retainAll(landmarkB);
        return landmarkA.isEmpty() ? 0.1 : 0.8;
    }

    private Set<String> landmarks(String location) {
        Set<String> result = new LinkedHashSet<>();
        for (String landmark : CAMPUS_LANDMARKS) {
            if (location.contains(landmark)) {
                result.add(landmark);
            }
        }
        return result;
    }

    private double scoreTime(Item lost, Item found) {
        if (lost.getEventTime() == null || found.getEventTime() == null) {
            return 0.5;
        }
        long minutes = Duration.between(lost.getEventTime(), found.getEventTime()).toMinutes();
        if (minutes < 0) {
            // 拾获时间早于丢失时间，逻辑上不可能是同一件物品
            return 0.15;
        }
        double hours = minutes / 60d;
        if (hours <= 6) {
            return 1.0;
        }
        if (hours <= 24) {
            return 0.9;
        }
        if (hours <= 72) {
            return 0.65;
        }
        if (hours <= 168) {
            return 0.4;
        }
        return 0.15;
    }

    private String buildReason(Item lost, Item found, double text, double category,
                               double location, double time) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "文本相似 %.2f", text));
        if (category >= 0.99) {
            sb.append("；分类一致（").append(lost.getCategory().getLabel()).append("）");
        } else if (category >= 0.5) {
            sb.append("；分类不明确，未作为排除条件");
        } else {
            sb.append("；分类不一致");
        }
        if (location >= 0.8) {
            sb.append("；地点相近（").append(lost.getLocation()).append(" / ").append(found.getLocation()).append("）");
        }
        if (lost.getEventTime() != null && found.getEventTime() != null) {
            long minutes = Duration.between(lost.getEventTime(), found.getEventTime()).toMinutes();
            if (minutes < 0) {
                sb.append("；拾获早于丢失，请人工核查");
            } else if (minutes <= 1440) {
                sb.append(String.format(Locale.ROOT, "；时间间隔 %.1f 小时", minutes / 60d));
            } else {
                sb.append(String.format(Locale.ROOT, "；时间间隔 %d 天", minutes / 1440));
            }
        }
        return sb.toString();
    }
}
