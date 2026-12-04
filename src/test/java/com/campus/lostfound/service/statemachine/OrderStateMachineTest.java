package com.campus.lostfound.service.statemachine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.domain.enums.OrderEvent;
import com.campus.lostfound.domain.enums.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * 订单状态机测试：覆盖全部合法流转与关键非法流转。
 */
class OrderStateMachineTest {

    private final OrderStateMachine machine = new OrderStateMachine();

    @ParameterizedTest(name = "{0} + {1} -> {2}")
    @DisplayName("合法流转应返回目标状态")
    @CsvSource({
            "PENDING,  APPROVE,  APPROVED",
            "PENDING,  REJECT,   REJECTED",
            "PENDING,  CANCEL,   CANCELLED",
            "PENDING,  EXPIRE,   EXPIRED",
            "APPROVED, COMPLETE, COMPLETED",
            "APPROVED, CANCEL,   CANCELLED",
            "APPROVED, EXPIRE,   EXPIRED"
    })
    void legalTransitions(OrderStatus from, OrderEvent event, OrderStatus expected) {
        assertThat(machine.next(from, event)).isEqualTo(expected);
    }

    @Test
    @DisplayName("待审核订单不能直接完成")
    void pendingCannotComplete() {
        assertThat(machine.canTransit(OrderStatus.PENDING, OrderEvent.COMPLETE)).isFalse();
        assertThatThrownBy(() -> machine.next(OrderStatus.PENDING, OrderEvent.COMPLETE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不支持");
    }

    @Test
    @DisplayName("已驳回订单不可再次审批")
    void rejectedIsFinal() {
        assertThatThrownBy(() -> machine.next(OrderStatus.REJECTED, OrderEvent.APPROVE))
                .isInstanceOf(BizException.class);
    }

    @ParameterizedTest
    @DisplayName("终态不应存在任何出边")
    @EnumSource(value = OrderStatus.class, names = {"REJECTED", "CANCELLED", "COMPLETED", "EXPIRED"})
    void finalStatesHaveNoOutgoingEdges(OrderStatus status) {
        assertThat(status.isFinal()).isTrue();
        assertThat(machine.allowedEvents(status)).isEmpty();
    }

    @Test
    @DisplayName("允许的事件集合应随状态变化")
    void allowedEventsShouldReflectState() {
        assertThat(machine.allowedEvents(OrderStatus.PENDING))
                .containsExactlyInAnyOrder(OrderEvent.APPROVE, OrderEvent.REJECT,
                        OrderEvent.CANCEL, OrderEvent.EXPIRE);
        assertThat(machine.allowedEvents(OrderStatus.APPROVED))
                .containsExactlyInAnyOrder(OrderEvent.COMPLETE, OrderEvent.CANCEL, OrderEvent.EXPIRE);
    }
}
