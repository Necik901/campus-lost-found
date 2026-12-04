package com.campus.lostfound.service.statemachine;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.common.ErrorCode;
import com.campus.lostfound.domain.enums.OrderEvent;
import com.campus.lostfound.domain.enums.OrderStatus;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 认领订单状态机。
 *
 * <p>用「当前状态 + 事件 → 下一状态」的显式转换表替代散落在业务代码里的 if/else，
 * 非法流转在入口处统一拦截，新增状态只需改这张表。</p>
 *
 * <pre>
 *                  APPROVE
 *   PENDING ────────────────> APPROVED ──COMPLETE──> COMPLETED
 *      │  │                       │
 *      │  └──REJECT──> REJECTED    ├──CANCEL──> CANCELLED
 *      └──────CANCEL──────────────┘
 *      └──────EXPIRE──> EXPIRED
 * </pre>
 */
@Component
public class OrderStateMachine {

    private static final Map<OrderStatus, Map<OrderEvent, OrderStatus>> TRANSITIONS;

    static {
        Map<OrderStatus, Map<OrderEvent, OrderStatus>> table = new EnumMap<>(OrderStatus.class);

        Map<OrderEvent, OrderStatus> pending = new EnumMap<>(OrderEvent.class);
        pending.put(OrderEvent.APPROVE, OrderStatus.APPROVED);
        pending.put(OrderEvent.REJECT, OrderStatus.REJECTED);
        pending.put(OrderEvent.CANCEL, OrderStatus.CANCELLED);
        pending.put(OrderEvent.EXPIRE, OrderStatus.EXPIRED);
        table.put(OrderStatus.PENDING, pending);

        Map<OrderEvent, OrderStatus> approved = new EnumMap<>(OrderEvent.class);
        approved.put(OrderEvent.COMPLETE, OrderStatus.COMPLETED);
        approved.put(OrderEvent.CANCEL, OrderStatus.CANCELLED);
        approved.put(OrderEvent.EXPIRE, OrderStatus.EXPIRED);
        table.put(OrderStatus.APPROVED, approved);

        // 终态不配置任何出边
        for (OrderStatus status : EnumSet.of(
                OrderStatus.REJECTED, OrderStatus.CANCELLED, OrderStatus.COMPLETED, OrderStatus.EXPIRED)) {
            table.put(status, Collections.emptyMap());
        }

        TRANSITIONS = Collections.unmodifiableMap(table);
    }

    /**
     * 计算下一状态，非法流转直接抛出业务异常。
     */
    public OrderStatus next(OrderStatus current, OrderEvent event) {
        OrderStatus next = TRANSITIONS.getOrDefault(current, Collections.emptyMap()).get(event);
        if (next == null) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    String.format("订单当前状态为[%s]，不支持[%s]操作", current.getLabel(), event.getLabel()));
        }
        return next;
    }

    public boolean canTransit(OrderStatus current, OrderEvent event) {
        return TRANSITIONS.getOrDefault(current, Collections.emptyMap()).containsKey(event);
    }

    /**
     * 当前状态下允许的事件集合，供前端渲染可用按钮。
     */
    public Set<OrderEvent> allowedEvents(OrderStatus current) {
        Map<OrderEvent, OrderStatus> map = TRANSITIONS.getOrDefault(current, Collections.emptyMap());
        return map.isEmpty() ? EnumSet.noneOf(OrderEvent.class) : EnumSet.copyOf(map.keySet());
    }

    /**
     * 断言流转合法，不关心目标状态时使用。
     */
    public void assertTransit(OrderStatus current, OrderEvent event) {
        if (!canTransit(current, event)) {
            throw new BizException(ErrorCode.ILLEGAL_STATE,
                    String.format("订单当前状态为[%s]，不支持[%s]操作", current.getLabel(), event.getLabel()));
        }
    }
}
