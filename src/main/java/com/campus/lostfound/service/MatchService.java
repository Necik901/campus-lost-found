package com.campus.lostfound.service;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.entity.MatchRecord;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.domain.enums.MatchStatus;
import com.campus.lostfound.dto.ItemDtos;
import com.campus.lostfound.dto.MatchDtos;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.MatchRecordRepository;
import com.campus.lostfound.service.match.MatchResult;
import com.campus.lostfound.service.match.MatchScorer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 智能匹配服务：为一条新信息寻找互补类型的候选，并落库高分结果。
 */
@Service
public class MatchService {

    private static final Logger log = LoggerFactory.getLogger(MatchService.class);

    private final ItemRepository itemRepository;
    private final MatchRecordRepository matchRecordRepository;
    private final MatchScorer scorer;

    /** 相似度阈值，低于该值不生成匹配记录。 */
    @Value("${lostfound.match.threshold:0.55}")
    private double threshold;

    /** 单次匹配最多比对的候选数量，防止全表扫描。 */
    @Value("${lostfound.match.max-candidates:300}")
    private int maxCandidates;

    /** 粗筛时间窗口（天）：失物与拾获相隔超过该天数几乎不可能相关。 */
    @Value("${lostfound.match.time-window-days:60}")
    private long timeWindowDays;

    public MatchService(ItemRepository itemRepository,
                        MatchRecordRepository matchRecordRepository,
                        MatchScorer scorer) {
        this.itemRepository = itemRepository;
        this.matchRecordRepository = matchRecordRepository;
        this.scorer = scorer;
    }

    /**
     * 为指定物品执行匹配，返回命中的记录（按分数降序）。
     */
    @Transactional
    public List<MatchRecord> matchForItem(Item item) {
        ItemType opposite = item.getType().opposite();
        List<Item> candidates = itemRepository.findByTypeAndStatusInOrderByEventTimeDesc(
                opposite, List.of(ItemStatus.PUBLISHED, ItemStatus.MATCHED, ItemStatus.CLAIMING));

        List<MatchRecord> hits = new ArrayList<>();
        int compared = 0;
        for (Item candidate : candidates) {
            if (compared >= maxCandidates) {
                break;
            }
            if (candidate.getId().equals(item.getId()) || candidate.getPublisherId().equals(item.getPublisherId())) {
                continue;
            }
            if (!withinTimeWindow(item, candidate)) {
                continue;
            }
            compared++;

            MatchResult result = scorePair(item, candidate);
            if (!result.aboveThreshold(threshold)) {
                continue;
            }
            hits.add(upsert(item, candidate, result));
        }

        hits.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));

        // 命中候选时把物品标记为「已匹配」，便于列表页突出展示
        if (!hits.isEmpty() && item.getStatus() == ItemStatus.PUBLISHED) {
            item.setStatus(ItemStatus.MATCHED);
            itemRepository.save(item);
        }
        log.debug("物品[{}]匹配完成，候选比对 {} 条，命中 {} 条", item.getItemNo(), compared, hits.size());
        return hits;
    }

    private boolean withinTimeWindow(Item a, Item b) {
        if (a.getEventTime() == null || b.getEventTime() == null) {
            return true;
        }
        return Math.abs(Duration.between(a.getEventTime(), b.getEventTime()).toDays()) <= timeWindowDays;
    }

    /**
     * 统一方向：始终以「失物 → 招领」的顺序传入打分器。
     */
    private MatchResult scorePair(Item a, Item b) {
        return a.getType() == ItemType.LOST ? scorer.score(a, b) : scorer.score(b, a);
    }

    private MatchRecord upsert(Item a, Item b, MatchResult result) {
        Item lost = a.getType() == ItemType.LOST ? a : b;
        Item found = a.getType() == ItemType.LOST ? b : a;

        Optional<MatchRecord> existing = matchRecordRepository
                .findByLostItemIdAndFoundItemId(lost.getId(), found.getId());
        MatchRecord record = existing.orElseGet(MatchRecord::new);
        record.setLostItemId(lost.getId());
        record.setFoundItemId(found.getId());
        record.setScore(result.score());
        record.setTextScore(result.textScore());
        record.setCategoryScore(result.categoryScore());
        record.setLocationScore(result.locationScore());
        record.setTimeScore(result.timeScore());
        record.setReason(result.reason());
        if (existing.isEmpty()) {
            record.setStatus(MatchStatus.NEW);
        }
        return matchRecordRepository.save(record);
    }

    /**
     * 查询与某条信息相关的匹配结果。
     */
    @Transactional(readOnly = true)
    public List<MatchDtos.MatchVO> listByItem(Long itemId, ItemType currentType) {
        List<MatchRecord> records = matchRecordRepository
                .findByLostItemIdOrFoundItemIdOrderByScoreDesc(itemId, itemId);
        return toVOList(records);
    }

    /**
     * 全站高分匹配榜，供「可能属于你」推荐位使用。
     */
    @Transactional(readOnly = true)
    public List<MatchDtos.MatchVO> hotMatches() {
        return toVOList(matchRecordRepository.findTop20ByStatusOrderByScoreDesc(MatchStatus.NEW));
    }

    @Transactional
    public void confirm(Long matchId) {
        MatchRecord record = requireMatch(matchId);
        record.setStatus(MatchStatus.CONFIRMED);
        matchRecordRepository.save(record);
    }

    @Transactional
    public void ignore(Long matchId) {
        MatchRecord record = requireMatch(matchId);
        record.setStatus(MatchStatus.IGNORED);
        matchRecordRepository.save(record);
    }

    private MatchRecord requireMatch(Long matchId) {
        return matchRecordRepository.findById(matchId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "匹配记录不存在"));
    }

    /**
     * 批量装配 VO，避免逐条查询物品造成 N+1。
     */
    public List<MatchDtos.MatchVO> toVOList(List<MatchRecord> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        List<Long> itemIds = records.stream()
                .flatMap(r -> java.util.stream.Stream.of(r.getLostItemId(), r.getFoundItemId()))
                .distinct()
                .toList();
        Map<Long, Item> itemMap = new HashMap<>();
        itemRepository.findAllById(itemIds).forEach(item -> itemMap.put(item.getId(), item));

        return records.stream()
                .filter(r -> itemMap.containsKey(r.getLostItemId()) && itemMap.containsKey(r.getFoundItemId()))
                .map(r -> MatchDtos.MatchVO.from(
                        r,
                        ItemDtos.ItemBrief.from(itemMap.get(r.getLostItemId())),
                        ItemDtos.ItemBrief.from(itemMap.get(r.getFoundItemId())),
                        "LOST_2_FOUND"))
                .collect(Collectors.toList());
    }

    /** 供统计等场景使用的批量物品索引。 */
    public Map<Long, Item> indexItems(List<Long> ids) {
        return itemRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Item::getId, Function.identity()));
    }
}
