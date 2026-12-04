package com.campus.lostfound.service;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.common.PageResult;
import com.campus.lostfound.config.CurrentUser;
import com.campus.lostfound.domain.entity.ClaimOrder;
import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.OrderEvent;
import com.campus.lostfound.domain.enums.OrderStatus;
import com.campus.lostfound.dto.OrderDtos;
import com.campus.lostfound.repository.ClaimOrderRepository;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.service.statemachine.OrderStateMachine;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认领订单服务：申请、审核、完成、取消，全部流转经由状态机校验。
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final ClaimOrderRepository orderRepository;
    private final ItemRepository itemRepository;
    private final ItemService itemService;
    private final MatchService matchService;
    private final OrderStateMachine stateMachine;

    public OrderService(ClaimOrderRepository orderRepository,
                        ItemRepository itemRepository,
                        ItemService itemService,
                        MatchService matchService,
                        OrderStateMachine stateMachine) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.itemService = itemService;
        this.matchService = matchService;
        this.stateMachine = stateMachine;
    }

    /**
     * 提交认领申请。
     */
    @Transactional
    public OrderDtos.OrderVO apply(CurrentUser user, OrderDtos.ApplyRequest request) {
        Item item = itemService.requireItem(request.itemId());
        if (item.getPublisherId().equals(user.id())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能认领自己发布的信息");
        }
        if (!item.getStatus().isClaimable()) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    "该信息当前状态为[" + item.getStatus().getLabel() + "]，暂不可申请认领");
        }
        boolean duplicated = orderRepository.existsByItemIdAndApplicantIdAndStatusIn(
                item.getId(), user.id(), EnumSet.of(OrderStatus.PENDING, OrderStatus.APPROVED));
        if (duplicated) {
            throw new BizException(ErrorCode.CONFLICT, "你已提交过该物品的认领申请，请勿重复提交");
        }

        ClaimOrder order = new ClaimOrder();
        order.setOrderNo(generateNo());
        order.setItemId(item.getId());
        order.setItemTitle(item.getTitle());
        order.setItemType(item.getType());
        order.setApplicantId(user.id());
        order.setApplicantName(user.realName());
        order.setOwnerId(item.getPublisherId());
        order.setProof(request.proof() == null || request.proof().isBlank()
                ? "申请人未填写凭证，请在审核时线下核实" : request.proof());
        order.setStatus(OrderStatus.PENDING);
        order.setMatchId(request.matchId());
        ClaimOrder saved = orderRepository.save(order);

        if (request.matchId() != null) {
            matchService.confirm(request.matchId());
        }
        log.info("用户[{}]申请认领物品[{}]，订单号[{}]", user.username(), item.getItemNo(), saved.getOrderNo());
        return toVO(saved);
    }

    /**
     * 审核订单。通过时占用物品，并自动驳回同物品下其他待审核订单。
     */
    @Transactional
    public OrderDtos.OrderVO audit(CurrentUser user, Long orderId, OrderDtos.AuditRequest request) {
        ClaimOrder order = requireOrder(orderId);
        assertAuditor(user, order);

        OrderEvent event = Boolean.TRUE.equals(request.approve()) ? OrderEvent.APPROVE : OrderEvent.REJECT;
        OrderStatus target = stateMachine.next(order.getStatus(), event);

        if (event == OrderEvent.APPROVE) {
            Item item = itemService.requireItem(order.getItemId());
            if (!item.getStatus().isClaimable()) {
                throw new BizException(ErrorCode.ILLEGAL_STATE,
                        "物品已被处理（当前状态：" + item.getStatus().getLabel() + "），无法再次通过审核");
            }
            item.setStatus(ItemStatus.CLAIMED);
            item.setUpdatedAt(LocalDateTime.now());
            itemRepository.save(item);
            rejectOtherPendingOrders(order);
        }

        order.setStatus(target);
        order.setAuditRemark(request.remark());
        order.setAuditorId(user.id());
        order.setAuditedAt(LocalDateTime.now());
        ClaimOrder saved = orderRepository.save(order);
        log.info("订单[{}]审核结果：{}", order.getOrderNo(), target.getLabel());
        return toVO(saved);
    }

    /**
     * 线下交接完成，闭环订单。
     */
    @Transactional
    public OrderDtos.OrderVO complete(CurrentUser user, Long orderId) {
        ClaimOrder order = requireOrder(orderId);
        assertAuditor(user, order);
        OrderStatus target = stateMachine.next(order.getStatus(), OrderEvent.COMPLETE);

        order.setStatus(target);
        order.setCompletedAt(LocalDateTime.now());
        ClaimOrder saved = orderRepository.save(order);

        Item item = itemService.requireItem(order.getItemId());
        item.setStatus(ItemStatus.CLOSED);
        item.setUpdatedAt(LocalDateTime.now());
        itemRepository.save(item);
        log.info("订单[{}]已完成，物品[{}]归还", order.getOrderNo(), item.getItemNo());
        return toVO(saved);
    }

    /**
     * 取消订单。若订单已通过审核，物品回退为待认领。
     */
    @Transactional
    public OrderDtos.OrderVO cancel(CurrentUser user, Long orderId) {
        ClaimOrder order = requireOrder(orderId);
        boolean allowed = user.isAdmin()
                || user.owns(order.getApplicantId())
                || user.owns(order.getOwnerId());
        if (!allowed) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权取消该订单");
        }
        boolean wasApproved = order.getStatus() == OrderStatus.APPROVED;
        OrderStatus target = stateMachine.next(order.getStatus(), OrderEvent.CANCEL);

        order.setStatus(target);
        order.setAuditRemark("订单已取消");
        ClaimOrder saved = orderRepository.save(order);

        if (wasApproved) {
            Item item = itemService.requireItem(order.getItemId());
            if (item.getStatus() == ItemStatus.CLAIMED) {
                item.setStatus(ItemStatus.PUBLISHED);
                item.setUpdatedAt(LocalDateTime.now());
                itemRepository.save(item);
            }
        }
        return toVO(saved);
    }

    /**
     * 系统超时失效：超过 3 天未审核的申请自动失效，释放物品。
     */
    @Transactional
    public int expireStaleOrders(int days) {
        LocalDateTime deadline = LocalDateTime.now().minusDays(days);
        List<ClaimOrder> stale = orderRepository.findByStatusAndCreatedAtBefore(OrderStatus.PENDING, deadline);
        for (ClaimOrder order : stale) {
            order.setStatus(stateMachine.next(order.getStatus(), OrderEvent.EXPIRE));
            order.setAuditRemark("超过 " + days + " 天未处理，系统自动失效");
            order.setAuditedAt(LocalDateTime.now());
            orderRepository.save(order);
        }
        if (!stale.isEmpty()) {
            log.info("自动失效 {} 条超时订单", stale.size());
        }
        return stale.size();
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.OrderVO> mine(CurrentUser user) {
        return orderRepository.findByApplicantIdOrderByCreatedAtDesc(user.id()).stream()
                .map(this::toVO).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.OrderVO> received(CurrentUser user) {
        return orderRepository.findByOwnerIdOrderByCreatedAtDesc(user.id()).stream()
                .map(this::toVO).toList();
    }

    @Transactional(readOnly = true)
    public PageResult<OrderDtos.OrderVO> list(OrderStatus status, int page, int size) {
        Page<ClaimOrder> result = orderRepository.findAll(
                (root, cq, cb) -> status == null
                        ? cb.conjunction()
                        : cb.equal(root.get("status"), status),
                PageRequest.of(Math.max(page - 1, 0), size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResult.of(result, this::toVO);
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderVO detail(CurrentUser user, Long orderId) {
        ClaimOrder order = requireOrder(orderId);
        boolean visible = user.isAdmin() || user.owns(order.getApplicantId()) || user.owns(order.getOwnerId());
        if (!visible) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该订单");
        }
        return toVO(order);
    }

    private void rejectOtherPendingOrders(ClaimOrder approved) {
        List<ClaimOrder> others = orderRepository.findByItemIdAndStatus(approved.getItemId(), OrderStatus.PENDING);
        others.stream()
                .filter(o -> !o.getId().equals(approved.getId()))
                .forEach(o -> {
                    o.setStatus(OrderStatus.REJECTED);
                    o.setAuditRemark("该物品已有其他申请人通过审核，本申请自动失效");
                    o.setAuditedAt(LocalDateTime.now());
                    o.setAuditorId(approved.getAuditorId());
                });
        orderRepository.saveAll(others);
    }

    private void assertAuditor(CurrentUser user, ClaimOrder order) {
        if (!user.isAdmin() && !user.owns(order.getOwnerId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有物品发布者或管理员可以操作该订单");
        }
    }

    private ClaimOrder requireOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "订单不存在"));
    }

    private OrderDtos.OrderVO toVO(ClaimOrder order) {
        return OrderDtos.OrderVO.from(order, stateMachine.allowedEvents(order.getStatus()));
    }

    private String generateNo() {
        return "CO" + LocalDateTime.now().format(NO_FORMAT)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(1, 10000));
    }
}
