package com.campus.lostfound.dto;

/**
 * 统计看板数据。
 */
public final class StatsDtos {

    private StatsDtos() {
    }

    public record Overview(
            long totalItems,
            long lostItems,
            long foundItems,
            long pendingItems,
            long closedItems,
            long totalOrders,
            long pendingOrders,
            long completedOrders,
            double claimSuccessRate) {
    }
}
