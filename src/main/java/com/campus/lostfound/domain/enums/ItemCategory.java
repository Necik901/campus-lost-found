package com.campus.lostfound.domain.enums;

/**
 * 物品分类，匹配时作为维度权重之一。
 */
public enum ItemCategory {

    ELECTRONICS("电子产品", new String[]{"手机", "电脑", "耳机", "充电宝", "平板", "相机", "手表", "u盘"}),
    CARD("证件卡片", new String[]{"校园卡", "身份证", "学生证", "银行卡", "门禁卡", "饭卡"}),
    BOOK("书籍资料", new String[]{"书", "教材", "笔记", "资料", "试卷"}),
    CLOTHING("衣物饰品", new String[]{"外套", "衣服", "帽子", "围巾", "手套", "包", "鞋"}),
    KEY("钥匙", new String[]{"钥匙", "钥匙串", "钥匙扣"}),
    DAILY("生活用品", new String[]{"水杯", "雨伞", "眼镜", "行李箱", "化妆包", "充电器"}),
    OTHER("其他", new String[]{});

    private final String label;
    private final String[] keywords;

    ItemCategory(String label, String[] keywords) {
        this.label = label;
        this.keywords = keywords;
    }

    public String getLabel() {
        return label;
    }

    public String[] getKeywords() {
        return keywords;
    }

    /**
     * 依据标题与描述推断分类，避免用户选错分类导致匹配失效。
     */
    public static ItemCategory infer(String text) {
        if (text == null || text.isBlank()) {
            return OTHER;
        }
        String lower = text.toLowerCase();
        ItemCategory best = OTHER;
        int bestHits = 0;
        for (ItemCategory category : values()) {
            int hits = 0;
            for (String keyword : category.keywords) {
                if (lower.contains(keyword)) {
                    hits++;
                }
            }
            if (hits > bestHits) {
                bestHits = hits;
                best = category;
            }
        }
        return best;
    }
}
