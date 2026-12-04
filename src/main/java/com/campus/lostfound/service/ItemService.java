package com.campus.lostfound.service;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.common.PageResult;
import com.campus.lostfound.config.CurrentUser;
import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.entity.MatchRecord;
import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.dto.ItemDtos;
import com.campus.lostfound.dto.MatchDtos;
import com.campus.lostfound.repository.ItemRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 失物 / 招领信息管理。发布时自动触发智能匹配。
 */
@Service
public class ItemService {

    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final ItemRepository itemRepository;
    private final MatchService matchService;

    public ItemService(ItemRepository itemRepository, MatchService matchService) {
        this.itemRepository = itemRepository;
        this.matchService = matchService;
    }

    /**
     * 发布信息，并在同一事务内完成首次匹配。
     */
    @Transactional
    public ItemDtos.PublishResult publish(CurrentUser user, ItemDtos.CreateRequest request) {
        Item item = new Item();
        item.setItemNo(generateNo(request.type()));
        item.setType(request.type());
        item.setTitle(request.title().trim());
        item.setDescription(request.description());
        item.setCategory(request.category() != null
                ? request.category()
                : ItemCategory.infer(request.title() + " " + (request.description() == null ? "" : request.description())));
        item.setColor(request.color());
        item.setLocation(request.location());
        item.setEventTime(request.eventTime() != null ? request.eventTime() : LocalDateTime.now());
        item.setImages(request.images());
        item.setContact(request.contact());
        item.setPublisherId(user.id());
        item.setPublisherName(user.realName());
        item.setStatus(ItemStatus.PUBLISHED);
        Item saved = itemRepository.save(item);

        List<MatchRecord> matches = matchService.matchForItem(saved);

        String tip = matches.isEmpty()
                ? "已发布，暂未发现高相似度的" + saved.getType().opposite().getLabel() + "信息，系统会在新信息入库时继续比对"
                : "已发布，为你找到 " + matches.size() + " 条高相似度信息，请及时核实";

        return new ItemDtos.PublishResult(
                ItemDtos.ItemVO.from(saved),
                matchService.toVOList(matches),
                tip);
    }

    @Transactional(readOnly = true)
    public PageResult<ItemDtos.ItemVO> search(ItemDtos.Query query, int page, int size) {
        Specification<Item> spec = buildSpec(query);
        Page<Item> result = itemRepository.findAll(spec,
                PageRequest.of(Math.max(page - 1, 0), size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResult.of(result, ItemDtos.ItemVO::from);
    }

    private Specification<Item> buildSpec(ItemDtos.Query query) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.type() != null) {
                predicates.add(cb.equal(root.get("type"), query.type()));
            }
            if (query.category() != null) {
                predicates.add(cb.equal(root.get("category"), query.category()));
            }
            if (query.status() != null) {
                predicates.add(cb.equal(root.get("status"), query.status()));
            }
            if (query.publisherId() != null) {
                predicates.add(cb.equal(root.get("publisherId"), query.publisherId()));
            }
            if (StringUtils.hasText(query.keyword())) {
                String like = "%" + query.keyword().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like),
                        cb.like(cb.lower(root.get("location")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public ItemDtos.ItemVO detail(Long id) {
        return ItemDtos.ItemVO.from(requireItem(id));
    }

    @Transactional
    public ItemDtos.ItemVO update(CurrentUser user, Long id, ItemDtos.UpdateRequest request) {
        Item item = requireItem(id);
        assertOwnerOrAdmin(user, item);
        if (!item.getStatus().isClaimable()) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    "当前状态[" + item.getStatus().getLabel() + "]不允许编辑");
        }
        item.setTitle(request.title().trim());
        item.setDescription(request.description());
        if (request.category() != null) {
            item.setCategory(request.category());
        }
        item.setColor(request.color());
        item.setLocation(request.location());
        if (request.eventTime() != null) {
            item.setEventTime(request.eventTime());
        }
        item.setImages(request.images());
        item.setContact(request.contact());
        item.setUpdatedAt(LocalDateTime.now());
        Item saved = itemRepository.save(item);
        // 关键字段变化后重新匹配，避免旧匹配结果失效
        List<MatchRecord> matches = matchService.matchForItem(saved);
        return ItemDtos.ItemVO.from(saved);
    }

    @Transactional
    public void changeStatus(CurrentUser user, Long id, ItemStatus target) {
        Item item = requireItem(id);
        assertOwnerOrAdmin(user, item);
        if (target == ItemStatus.OFFLINE) {
            if (item.getStatus() == ItemStatus.CLAIMED || item.getStatus() == ItemStatus.CLOSED) {
                throw new BizException(ErrorCode.ILLEGAL_STATE, "已进入认领流程的信息不能下架");
            }
            item.setStatus(ItemStatus.OFFLINE);
        } else if (target == ItemStatus.PUBLISHED) {
            if (item.getStatus() != ItemStatus.OFFLINE) {
                throw new BizException(ErrorCode.ILLEGAL_STATE, "只有已下架的信息可以重新上架");
            }
            item.setStatus(ItemStatus.PUBLISHED);
        } else {
            throw new BizException(ErrorCode.PARAM_ERROR, "不支持的状态变更");
        }
        item.setUpdatedAt(LocalDateTime.now());
        itemRepository.save(item);
    }

    @Transactional(readOnly = true)
    public ItemDtos.ItemVO mine(CurrentUser user, Long id) {
        Item item = requireItem(id);
        assertOwnerOrAdmin(user, item);
        return ItemDtos.ItemVO.from(item);
    }

    public Item requireItem(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "信息不存在或已删除"));
    }

    private void assertOwnerOrAdmin(CurrentUser user, Item item) {
        if (!user.owns(item.getPublisherId()) && !user.isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能操作自己发布的信息");
        }
    }

    private String generateNo(ItemType type) {
        String prefix = type == ItemType.LOST ? "L" : "F";
        for (int i = 0; i < 5; i++) {
            String no = prefix + LocalDateTime.now().format(NO_FORMAT)
                    + String.format("%04d", ThreadLocalRandom.current().nextInt(1, 10000));
            if (itemRepository.findByItemNo(no).isEmpty()) {
                return no;
            }
        }
        throw new BizException(ErrorCode.SYSTEM_ERROR, "编号生成失败，请重试");
    }
}
