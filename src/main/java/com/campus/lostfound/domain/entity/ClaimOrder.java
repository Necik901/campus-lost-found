package com.campus.lostfound.domain.entity;

import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.domain.enums.OrderStatus;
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
 * 认领订单：申请人对某条物品信息发起认领，经审核、交接后闭环。
 */
@Entity
@Table(name = "t_claim_order", indexes = {
        @Index(name = "idx_order_item", columnList = "item_id"),
        @Index(name = "idx_order_applicant", columnList = "applicant_id"),
        @Index(name = "idx_order_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
public class ClaimOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 业务单号，形如 CO20261204001。 */
    @Column(nullable = false, unique = true, length = 32)
    private String orderNo;

    @Column(nullable = false)
    private Long itemId;

    /** 冗余物品标题与类型，列表页展示免去关联查询。 */
    @Column(nullable = false, length = 100)
    private String itemTitle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ItemType itemType;

    @Column(nullable = false)
    private Long applicantId;

    @Column(nullable = false, length = 50)
    private String applicantName;

    /** 物品发布者，即有权审核该订单的人。 */
    @Column(nullable = false)
    private Long ownerId;

    /** 若申请来源于系统匹配推荐，记录匹配记录 ID。 */
    private Long matchId;

    /** 认领凭证描述，如「手机壳背面有一张公交卡贴纸」。 */
    @Column(nullable = false, length = 500)
    private String proof;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(length = 200)
    private String auditRemark;

    private Long auditorId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedAt;

    @Version
    private Long version;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
