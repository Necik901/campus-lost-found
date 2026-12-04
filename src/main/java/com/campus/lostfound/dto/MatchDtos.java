package com.campus.lostfound.dto;

import com.campus.lostfound.domain.entity.MatchRecord;
import com.campus.lostfound.domain.enums.MatchStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 匹配结果 DTO。
 */
public final class MatchDtos {

    private MatchDtos() {
    }

    /**
     * @param direction 以当前物品为视角的方向：LOST_2_FOUND / FOUND_2_LOST
     */
    public record MatchVO(
            Long id,
            double score,
            double textScore,
            double categoryScore,
            double locationScore,
            double timeScore,
            String reason,
            String status,
            String direction,
            ItemDtos.ItemBrief lost,
            ItemDtos.ItemBrief found,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt) {

        public static MatchVO from(MatchRecord record, ItemDtos.ItemBrief lost, ItemDtos.ItemBrief found,
                                   String direction) {
            return new MatchVO(record.getId(), record.getScore(), record.getTextScore(),
                    record.getCategoryScore(), record.getLocationScore(), record.getTimeScore(),
                    record.getReason(), record.getStatus().name(), direction, lost, found,
                    record.getCreatedAt());
        }
    }

    public record MatchDetail(Long matchId, List<MatchVO> candidates) {
    }

    public record IgnoreRequest(String reason) {
    }

    public record StatusUpdate(MatchStatus status) {
    }
}
