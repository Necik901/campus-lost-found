package com.campus.lostfound.service.match;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 文本相似度算法测试。
 */
class TextSimilarityTest {

    @Test
    @DisplayName("同义改写的中文标题应获得较高相似度")
    void similarTitlesShouldScoreHigh() {
        double score = TextSimilarity.similarity(
                "丢失黑色华为蓝牙耳机", "拾到黑色无线蓝牙耳机一副",
                "黑色华为FreeBuds，充电盒有划痕", "在图书馆捡到黑色无线耳机，带充电盒");
        double unrelated = TextSimilarity.similarity(
                "丢失校园卡", "拾到黑色雨伞", "卡面姓名张三", "长柄雨伞，木质伞柄");

        assertThat(score).isGreaterThan(0.4);
        // 语义相近的改写，得分应显著高于无关文本，而不是只靠一个魔法阈值
        assertThat(score).isGreaterThan(unrelated * 3);
    }

    @Test
    @DisplayName("完全无关的物品相似度应接近 0")
    void unrelatedTitlesShouldScoreLow() {
        double score = TextSimilarity.similarity(
                "丢失校园卡", "拾到黑色雨伞",
                "卡面姓名张三", "长柄雨伞，木质伞柄");
        assertThat(score).isLessThan(0.15);
    }

    @Test
    @DisplayName("相同文本相似度应为 1")
    void identicalTextShouldScoreOne() {
        double score = TextSimilarity.similarity("蓝色保温杯", "蓝色保温杯", "杯身有贴纸", "杯身有贴纸");
        assertThat(score).isEqualTo(1.0);
    }

    @Test
    @DisplayName("归一化应去除标点、空格并统一大小写")
    void normalizeShouldCleanText() {
        assertThat(TextSimilarity.normalize("iPhone 13 银色！")).isEqualTo("iphone13银色");
        assertThat(TextSimilarity.normalize("ＡＢＣ　１２３")).isEqualTo("abc123");
        assertThat(TextSimilarity.normalize(null)).isEmpty();
    }

    @Test
    @DisplayName("空文本不应抛异常")
    void emptyTextShouldBeSafe() {
        assertThat(TextSimilarity.similarity("", "", "", "")).isZero();
        assertThat(TextSimilarity.bigrams(null)).isEmpty();
    }
}
