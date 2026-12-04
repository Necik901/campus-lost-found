package com.campus.lostfound.repository;

import com.campus.lostfound.domain.entity.MatchRecord;
import com.campus.lostfound.domain.enums.MatchStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchRecordRepository extends JpaRepository<MatchRecord, Long> {

    Optional<MatchRecord> findByLostItemIdAndFoundItemId(Long lostItemId, Long foundItemId);

    List<MatchRecord> findByLostItemIdOrFoundItemIdOrderByScoreDesc(Long lostItemId, Long foundItemId);

    List<MatchRecord> findTop20ByStatusOrderByScoreDesc(MatchStatus status);

    long countByStatus(MatchStatus status);
}
