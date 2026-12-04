package com.campus.lostfound.domain.entity;

import com.campus.lostfound.domain.enums.MatchStatus;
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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 智能匹配记录：一条失物与一条招领之间的相似度快照。
 */
@Entity
@Table(name = "t_match_record",
        uniqueConstraints = @UniqueConstraint(name = "uk_match_pair", columnNames = {"lost_item_id", "found_item_id"}),
        indexes = {
                @Index(name = "idx_match_lost", columnList = "lost_item_id"),
                @Index(name = "idx_match_found", columnList = "found_item_id"),
                @Index(name = "idx_match_score", columnList = "score")
        })
@Getter
@Setter
@NoArgsConstructor
public class MatchRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lost_item_id", nullable = false)
    private Long lostItemId;

    @Column(name = "found_item_id", nullable = false)
    private Long foundItemId;

    /** 综合得分 0~1。 */
    @Column(nullable = false)
    private double score;

    @Column(nullable = false)
    private double textScore;

    @Column(nullable = false)
    private double categoryScore;

    @Column(nullable = false)
    private double locationScore;

    @Column(nullable = false)
    private double timeScore;

    /** 可读的匹配理由，便于人工复核。 */
    @Column(length = 300)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.NEW;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
