package com.campus.lostfound.service.match;

import static org.assertj.core.api.Assertions.assertThat;

import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 匹配打分器测试：覆盖高分命中、时间倒挂、分类不符等场景。
 */
class MatchScorerTest {

    private final MatchScorer scorer = new MatchScorer();

    private Item item(ItemType type, String title, String desc, ItemCategory category,
                      String color, String location, LocalDateTime eventTime) {
        Item item = new Item();
        item.setType(type);
        item.setTitle(title);
        item.setDescription(desc);
        item.setCategory(category);
        item.setColor(color);
        item.setLocation(location);
        item.setEventTime(eventTime);
        return item;
    }

    @Test
    @DisplayName("同一件物品的失物与招领应判为高匹配")
    void samePhysicalItemShouldMatch() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
        Item lost = item(ItemType.LOST, "丢失黑色华为蓝牙耳机",
                "黑色华为FreeBuds蓝牙耳机，充电盒背面有一道划痕",
                ItemCategory.ELECTRONICS, "黑色", "图书馆三楼自习室", base);
        Item found = item(ItemType.FOUND, "拾到黑色无线蓝牙耳机一副",
                "在图书馆三楼自习室捡到黑色无线蓝牙耳机，带充电盒，盒背有划痕",
                ItemCategory.ELECTRONICS, "黑色", "图书馆三楼自习室", base.plusHours(2));

        MatchResult result = scorer.score(lost, found);

        assertThat(result.score()).isGreaterThan(0.55);
        assertThat(result.textScore()).isGreaterThan(0.5);
        assertThat(result.categoryScore()).isEqualTo(1.0);
        assertThat(result.locationScore()).isEqualTo(1.0);
        assertThat(result.timeScore()).isEqualTo(1.0);
        assertThat(result.reason()).contains("分类一致");
    }

    @Test
    @DisplayName("拾获时间早于丢失时间应显著降权")
    void foundBeforeLostShouldBePenalized() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
        Item lost = item(ItemType.LOST, "丢失黑色蓝牙耳机", "黑色耳机",
                ItemCategory.ELECTRONICS, "黑色", "图书馆", base);
        Item found = item(ItemType.FOUND, "拾到黑色蓝牙耳机", "黑色耳机",
                ItemCategory.ELECTRONICS, "黑色", "图书馆", base.minusDays(2));

        MatchResult result = scorer.score(lost, found);

        assertThat(result.timeScore()).isEqualTo(0.15);
        assertThat(result.reason()).contains("拾获早于丢失");
    }

    @Test
    @DisplayName("分类与文本都不相关时应低于阈值")
    void unrelatedItemsShouldNotMatch() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
        Item lost = item(ItemType.LOST, "丢失校园卡", "卡面姓名张三",
                ItemCategory.CARD, "白色", "第二食堂", base);
        Item found = item(ItemType.FOUND, "拾到黑色雨伞", "长柄雨伞，木质伞柄",
                ItemCategory.DAILY, "黑色", "体育馆东门", base.plusDays(5));

        MatchResult result = scorer.score(lost, found);

        assertThat(result.score()).isLessThan(0.55);
    }

    @Test
    @DisplayName("同区域不同表述的地点应判为相近")
    void sameLandmarkShouldBeClose() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
        Item lost = item(ItemType.LOST, "丢失水杯", "蓝色保温杯",
                ItemCategory.DAILY, "蓝色", "图书馆三楼自习室", base);
        Item found = item(ItemType.FOUND, "拾到水杯", "保温杯一个",
                ItemCategory.DAILY, "银色", "图书馆一楼大厅", base.plusHours(3));

        MatchResult result = scorer.score(lost, found);
        assertThat(result.locationScore()).isEqualTo(0.8);
    }

    @Test
    @DisplayName("分类未填（OTHER）时不应直接排除")
    void otherCategoryShouldBeNeutral() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
        Item lost = item(ItemType.LOST, "丢失钥匙串", "三把钥匙带蓝色钥匙扣",
                ItemCategory.OTHER, "蓝色", "南门", base);
        Item found = item(ItemType.FOUND, "拾到钥匙串", "钥匙串带蓝色扣",
                ItemCategory.OTHER, "蓝色", "南门", base.plusHours(1));

        MatchResult result = scorer.score(lost, found);
        assertThat(result.categoryScore()).isEqualTo(1.0);
        assertThat(result.score()).isGreaterThan(0.55);
    }
}
