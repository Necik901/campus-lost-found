package com.campus.lostfound.repository;

import com.campus.lostfound.domain.entity.ClaimOrder;
import com.campus.lostfound.domain.enums.OrderStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ClaimOrderRepository
        extends JpaRepository<ClaimOrder, Long>, JpaSpecificationExecutor<ClaimOrder> {

    List<ClaimOrder> findByApplicantIdOrderByCreatedAtDesc(Long applicantId);

    List<ClaimOrder> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<ClaimOrder> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    List<ClaimOrder> findByItemIdAndStatus(Long itemId, OrderStatus status);

    List<ClaimOrder> findByItemIdAndStatusIn(Long itemId, Collection<OrderStatus> statuses);

    /** 同一用户对同一物品不能重复发起有效申请。 */
    boolean existsByItemIdAndApplicantIdAndStatusIn(Long itemId, Long applicantId, Collection<OrderStatus> statuses);

    /** 超时未处理的订单。 */
    List<ClaimOrder> findByStatusAndCreatedAtBefore(OrderStatus status, LocalDateTime deadline);

    long countByStatus(OrderStatus status);
}
