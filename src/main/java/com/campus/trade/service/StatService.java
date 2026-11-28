package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.entity.DailyStat;
import com.campus.trade.mapper.DailyStatMapper;
import com.campus.trade.mapper.StatMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计业务（第9章 定时任务 + 后台数据看板）
 *
 * <p>看板数据分两类：实时聚合（总览、分类占比）与离线聚合（daily_stat 日统计表），
 * 后者由定时任务每天凌晨生成，避免看板直接扫描大表。</p>
 */
@Slf4j
@Service
public class StatService {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("MM-dd");

    private final StatMapper statMapper;
    private final DailyStatMapper dailyStatMapper;

    public StatService(StatMapper statMapper, DailyStatMapper dailyStatMapper) {
        this.statMapper = statMapper;
        this.dailyStatMapper = dailyStatMapper;
    }

    /**
     * 平台总览指标
     */
    public Map<String, Object> overview() {
        Map<String, Object> data = statMapper.selectOverview();
        return data == null ? new HashMap<>() : data;
    }

    /**
     * 后台看板数据：一次性返回 ECharts 所需的全部结构
     */
    public Map<String, Object> dashboard(int days) {
        LocalDate start = LocalDate.now().minusDays(days - 1L);
        List<String> dayLabels = new ArrayList<>();
        Map<String, Long> orderMap = new HashMap<>();
        Map<String, BigDecimal> amountMap = new HashMap<>();
        Map<String, Long> userMap = new HashMap<>();

        for (int i = 0; i < days; i++) {
            dayLabels.add(start.plusDays(i).format(DAY_FORMAT));
        }
        for (Map<String, Object> row : statMapper.selectOrderTrend(start)) {
            String day = String.valueOf(row.get("statDay"));
            orderMap.put(day, toLong(row.get("orderCount")));
            amountMap.put(day, toDecimal(row.get("amount")));
        }
        for (Map<String, Object> row : statMapper.selectUserTrend(start)) {
            userMap.put(String.valueOf(row.get("statDay")), toLong(row.get("userCount")));
        }

        List<Long> orderCounts = new ArrayList<>();
        List<BigDecimal> amounts = new ArrayList<>();
        List<Long> userCounts = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            String day = start.plusDays(i).toString();
            orderCounts.add(orderMap.getOrDefault(day, 0L));
            amounts.add(amountMap.getOrDefault(day, BigDecimal.ZERO));
            userCounts.add(userMap.getOrDefault(day, 0L));
        }

        List<String> categoryNames = new ArrayList<>();
        List<Long> categoryValues = new ArrayList<>();
        for (Map<String, Object> row : statMapper.selectCategoryDistribution()) {
            categoryNames.add(String.valueOf(row.get("name")));
            categoryValues.add(toLong(row.get("value")));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("overview", overview());
        result.put("days", dayLabels);
        result.put("orderCounts", orderCounts);
        result.put("amounts", amounts);
        result.put("userCounts", userCounts);
        result.put("categoryNames", categoryNames);
        result.put("categoryValues", categoryValues);
        return result;
    }

    /**
     * 最近 N 天的日统计（读取 daily_stat）
     */
    public List<DailyStat> recentDailyStats(int days) {
        return dailyStatMapper.selectRecent(LocalDate.now().minusDays(days - 1L));
    }

    /**
     * 生成指定日期的平台统计（已存在则更新）
     */
    @Transactional(rollbackFor = Exception.class)
    public DailyStat generateDailyStat(LocalDate day) {
        Map<String, Object> summary = statMapper.selectDaySummary(day);
        long newUser = summary == null ? 0 : toLong(summary.get("newUserCount"));
        long newItem = summary == null ? 0 : toLong(summary.get("newItemCount"));
        long orders = summary == null ? 0 : toLong(summary.get("orderCount"));
        BigDecimal amount = summary == null ? BigDecimal.ZERO : toDecimal(summary.get("tradeAmount"));

        DailyStat exist = dailyStatMapper.selectOne(new LambdaQueryWrapper<DailyStat>()
                .eq(DailyStat::getStatDate, day).last("limit 1"));
        if (exist == null) {
            DailyStat stat = new DailyStat();
            stat.setStatDate(day);
            stat.setNewUserCount((int) newUser);
            stat.setNewItemCount((int) newItem);
            stat.setOrderCount((int) orders);
            stat.setTradeAmount(amount);
            dailyStatMapper.insert(stat);
            log.info("生成 {} 的平台统计：新增用户 {}，新增物品 {}，订单 {}，成交额 {}",
                    day, newUser, newItem, orders, amount);
            return stat;
        }
        exist.setNewUserCount((int) newUser);
        exist.setNewItemCount((int) newItem);
        exist.setOrderCount((int) orders);
        exist.setTradeAmount(amount);
        dailyStatMapper.updateById(exist);
        log.info("更新 {} 的平台统计", day);
        return exist;
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
