package com.campus.lostfound.service;

import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.domain.enums.OrderStatus;
import com.campus.lostfound.dto.StatsDtos;
import com.campus.lostfound.repository.ClaimOrderRepository;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.MatchRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 数据看板统计。
 */
@Service
public class StatsService {

    private final ItemRepository itemRepository;
    private final ClaimOrderRepository orderRepository;
    private final MatchRecordRepository matchRecordRepository;

    public StatsService(ItemRepository itemRepository,
                        ClaimOrderRepository orderRepository,
                        MatchRecordRepository matchRecordRepository) {
        this.itemRepository = itemRepository;
        this.orderRepository = orderRepository;
        this.matchRecordRepository = matchRecordRepository;
    }

    @Transactional(readOnly = true)
    public StatsDtos.Overview overview() {
        long totalItems = itemRepository.count();
        long lost = itemRepository.countByType(ItemType.LOST);
        long found = itemRepository.countByType(ItemType.FOUND);
        long pending = itemRepository.countByStatus(ItemStatus.PUBLISHED)
                + itemRepository.countByStatus(ItemStatus.MATCHED);
        long closed = itemRepository.countByStatus(ItemStatus.CLOSED);

        long totalOrders = orderRepository.count();
        long pendingOrders = orderRepository.countByStatus(OrderStatus.PENDING);
        long completedOrders = orderRepository.countByStatus(OrderStatus.COMPLETED);
        double successRate = totalOrders == 0 ? 0d
                : Math.round((double) completedOrders / totalOrders * 1000) / 10d;

        return new StatsDtos.Overview(totalItems, lost, found, pending, closed,
                totalOrders, pendingOrders, completedOrders, successRate);
    }

    @Transactional(readOnly = true)
    public long matchCount() {
        return matchRecordRepository.count();
    }
}
