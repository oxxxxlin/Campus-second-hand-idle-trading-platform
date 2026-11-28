package com.campus.trade.task;

import com.campus.trade.config.AppProperties;
import com.campus.trade.service.ItemService;
import com.campus.trade.service.OrderService;
import com.campus.trade.service.StatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 定时任务（第9章 Spring Task）
 *
 * <p>三个任务分别对应选题一的进阶要求：</p>
 * <ol>
 *   <li>每日 00:30 生成前一天的平台交易统计；</li>
 *   <li>每月 1 号 03:00 清理超过 30 天的已下架物品；</li>
 *   <li>每 5 分钟兜底扫描超时未支付订单（未启用 MQ 时由此任务保证业务闭环）。</li>
 * </ol>
 */
@Slf4j
@Component
public class ScheduledTasks {

    private final StatService statService;
    private final ItemService itemService;
    private final OrderService orderService;
    private final AppProperties appProperties;

    public ScheduledTasks(StatService statService, ItemService itemService,
                          OrderService orderService, AppProperties appProperties) {
        this.statService = statService;
        this.itemService = itemService;
        this.orderService = orderService;
        this.appProperties = appProperties;
    }

    /**
     * 每日 00:30 生成平台日交易统计
     */
    @Scheduled(cron = "0 30 0 * * ?")
    public void generateDailyStat() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        try {
            statService.generateDailyStat(yesterday);
        } catch (Exception e) {
            log.error("生成 {} 平台日统计失败", yesterday, e);
        }
    }

    /**
     * 每月 1 号 03:00 清理超过 30 天的已下架物品
     */
    @Scheduled(cron = "0 0 3 1 * ?")
    public void cleanOfflineItems() {
        int days = appProperties.getTask().getOfflineItemExpireDays();
        try {
            int rows = itemService.cleanOfflineItems(days);
            log.info("每月清理任务执行完成，清理 {} 条已下架物品", rows);
        } catch (Exception e) {
            log.error("清理已下架物品失败", e);
        }
    }

    /**
     * 每 5 分钟检查一次超时未支付订单
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void cancelTimeoutOrders() {
        try {
            orderService.cancelTimeoutOrders();
        } catch (Exception e) {
            log.error("取消超时订单任务执行失败", e);
        }
    }
}
