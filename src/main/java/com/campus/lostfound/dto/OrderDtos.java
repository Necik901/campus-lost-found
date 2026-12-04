package com.campus.lostfound.dto;

import com.campus.lostfound.domain.entity.ClaimOrder;
import com.campus.lostfound.domain.enums.OrderEvent;
import com.campus.lostfound.domain.enums.OrderStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 认领订单 DTO。
 */
public final class OrderDtos {

    private OrderDtos() {
    }

    public record ApplyRequest(
            @NotNull(message = "物品 ID 不能为空") Long itemId,
            @Size(max = 500, message = "凭证描述不能超过 500 字") String proof,
            Long matchId) {
    }

    public record AuditRequest(
            @NotNull(message = "审核结果不能为空") Boolean approve,
            @Size(max = 200, message = "备注不能超过 200 字") String remark) {
    }

    public record OrderVO(
            Long id,
            String orderNo,
            Long itemId,
            String itemTitle,
            String itemType,
            String itemTypeLabel,
            Long applicantId,
            String applicantName,
            Long ownerId,
            String proof,
            String status,
            String statusLabel,
            String auditRemark,
            List<String> allowedActions,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime auditedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt) {

        public static OrderVO from(ClaimOrder order, Set<OrderEvent> allowedEvents) {
            return new OrderVO(
                    order.getId(),
                    order.getOrderNo(),
                    order.getItemId(),
                    order.getItemTitle(),
                    order.getItemType().name(),
                    order.getItemType().getLabel(),
                    order.getApplicantId(),
                    order.getApplicantName(),
                    order.getOwnerId(),
                    order.getProof(),
                    order.getStatus().name(),
                    order.getStatus().getLabel(),
                    order.getAuditRemark(),
                    allowedEvents.stream().map(OrderEvent::name).sorted().toList(),
                    order.getAuditedAt(),
                    order.getCompletedAt(),
                    order.getCreatedAt());
        }
    }

    /** 订单状态流转轨迹，供详情页时间线展示。 */
    public record OrderTrace(Long orderId, String orderNo, OrderStatus status,
                             List<TraceNode> nodes) {
    }

    public record TraceNode(String event, String label, String status, String statusLabel,
                            String operator, String remark, LocalDateTime time) {
    }
}
