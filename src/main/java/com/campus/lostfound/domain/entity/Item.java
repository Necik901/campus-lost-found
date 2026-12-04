package com.campus.lostfound.domain.entity;

import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 物品信息：失物与招领共用一张表，通过 {@link ItemType} 区分。
 *
 * <p>合并建模的好处是匹配算法只需比较同一实体的两个实例，
 * 且状态流转、认领流程完全复用一套逻辑。</p>
 */
@Entity
@Table(name = "t_item", indexes = {
        @Index(name = "idx_item_type_status", columnList = "type,status"),
        @Index(name = "idx_item_publisher", columnList = "publisher_id"),
        @Index(name = "idx_item_category", columnList = "category")
})
@Getter
@Setter
@NoArgsConstructor
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 业务编号，形如 L20261204001。 */
    @Column(nullable = false, unique = true, length = 32)
    private String itemNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ItemType type;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ItemCategory category = ItemCategory.OTHER;

    /** 主色调等显著特征，匹配时作为强特征词。 */
    @Column(length = 50)
    private String color;

    /** 丢失 / 拾获地点，如「图书馆三楼自习室」。 */
    @Column(length = 100)
    private String location;

    /** 丢失时间或拾获时间。 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(nullable = false)
    private LocalDateTime eventTime;

    /** 图片地址，多个用逗号分隔。 */
    @Column(length = 500)
    private String images;

    @Column(length = 50)
    private String contact;

    @Column(nullable = false)
    private Long publisherId;

    @Column(nullable = false, length = 50)
    private String publisherName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ItemStatus status = ItemStatus.PUBLISHED;

    /** 乐观锁，防止同一物品被并发认领。 */
    @Version
    private Long version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    /** 供匹配算法使用的全量文本。 */
    public String fullText() {
        StringBuilder sb = new StringBuilder();
        sb.append(title == null ? "" : title).append(' ');
        sb.append(description == null ? "" : description).append(' ');
        sb.append(color == null ? "" : color).append(' ');
        sb.append(category == null ? "" : category.getLabel());
        return sb.toString();
    }
}
