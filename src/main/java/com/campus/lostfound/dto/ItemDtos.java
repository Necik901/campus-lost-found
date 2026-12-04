package com.campus.lostfound.dto;

import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 物品信息相关 DTO。
 */
public final class ItemDtos {

    private ItemDtos() {
    }

    public record CreateRequest(
            @NotNull(message = "信息类型不能为空") ItemType type,

            @NotBlank(message = "标题不能为空")
            @Size(max = 100, message = "标题不能超过 100 字")
            String title,

            @Size(max = 1000, message = "描述不能超过 1000 字")
            String description,

            ItemCategory category,

            String color,

            String location,

            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
            LocalDateTime eventTime,

            String images,

            String contact) {
    }

    public record UpdateRequest(
            @NotBlank(message = "标题不能为空") String title,
            String description,
            ItemCategory category,
            String color,
            String location,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime eventTime,
            String images,
            String contact) {
    }

    /**
     * 发布结果：物品信息 + 系统实时匹配到的候选。
     */
    public record PublishResult(ItemVO item, List<MatchDtos.MatchVO> matches, String tip) {
    }

    public record ItemVO(
            Long id,
            String itemNo,
            String type,
            String typeLabel,
            String title,
            String description,
            String category,
            String categoryLabel,
            String color,
            String location,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime eventTime,
            String images,
            String contact,
            Long publisherId,
            String publisherName,
            String status,
            String statusLabel,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt) {

        public static ItemVO from(Item item) {
            return new ItemVO(
                    item.getId(),
                    item.getItemNo(),
                    item.getType().name(),
                    item.getType().getLabel(),
                    item.getTitle(),
                    item.getDescription(),
                    item.getCategory().name(),
                    item.getCategory().getLabel(),
                    item.getColor(),
                    item.getLocation(),
                    item.getEventTime(),
                    item.getImages(),
                    item.getContact(),
                    item.getPublisherId(),
                    item.getPublisherName(),
                    item.getStatus().name(),
                    item.getStatus().getLabel(),
                    item.getCreatedAt());
        }
    }

    /**
     * 列表页精简视图，去掉描述等大字段。
     */
    public record ItemBrief(
            Long id,
            String itemNo,
            String type,
            String title,
            String category,
            String color,
            String location,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime eventTime,
            String status,
            String statusLabel) {

        public static ItemBrief from(Item item) {
            return new ItemBrief(item.getId(), item.getItemNo(), item.getType().name(), item.getTitle(),
                    item.getCategory().getLabel(), item.getColor(), item.getLocation(),
                    item.getEventTime(), item.getStatus().name(), item.getStatus().getLabel());
        }
    }

    /** 列表查询条件。 */
    public record Query(ItemType type, ItemCategory category, ItemStatus status,
                        String keyword, Long publisherId) {
    }
}
