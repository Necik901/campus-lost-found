package com.campus.lostfound.config;

import com.campus.lostfound.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 订单超时扫描：每小时清理一次长期未审核的申请。
 */
@Component
public class OrderExpireTask {

    private static final Logger log = LoggerFactory.getLogger(OrderExpireTask.class);

    private final OrderService orderService;

    @Value("${lostfound.order.expire-days:3}")
    private int expireDays;

    public OrderExpireTask(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(cron = "0 0 * * * ?")
    public void expireOrders() {
        try {
            int count = orderService.expireStaleOrders(expireDays);
            if (count > 0) {
                log.info("订单超时扫描完成，失效 {} 条", count);
            }
        } catch (Exception e) {
            log.error("订单超时扫描失败", e);
        }
    }
}
