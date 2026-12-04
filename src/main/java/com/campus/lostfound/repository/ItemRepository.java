package com.campus.lostfound.repository;

import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ItemRepository extends JpaRepository<Item, Long>, JpaSpecificationExecutor<Item> {

    Optional<Item> findByItemNo(String itemNo);

    List<Item> findByPublisherIdOrderByCreatedAtDesc(Long publisherId);

    /** 匹配候选集：对向类型、且未被认领/下架的信息。 */
    List<Item> findByTypeAndStatusInOrderByEventTimeDesc(ItemType type, Collection<ItemStatus> statuses);

    long countByStatus(ItemStatus status);

    long countByType(ItemType type);
}
