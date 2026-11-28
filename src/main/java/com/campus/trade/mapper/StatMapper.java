package com.campus.trade.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 统计 Mapper（后台数据看板 / 第9章 定时任务聚合）
 *
 * <p>统一返回 Map，字段别名直接作为 JSON 的 key 传给 ECharts。</p>
 */
@Mapper
public interface StatMapper {

    /** 平台总览：用户数、在售物品数、累计订单数、累计成交额 */
    Map<String, Object> selectOverview();

    /** 近 N 天订单量与成交额趋势 */
    List<Map<String, Object>> selectOrderTrend(@Param("startDate") LocalDate startDate);

    /** 近 N 天新增用户趋势 */
    List<Map<String, Object>> selectUserTrend(@Param("startDate") LocalDate startDate);

    /** 各分类在售物品数量占比 */
    List<Map<String, Object>> selectCategoryDistribution();

    /** 某一天的统计数据（定时任务用） */
    Map<String, Object> selectDaySummary(@Param("day") LocalDate day);
}
