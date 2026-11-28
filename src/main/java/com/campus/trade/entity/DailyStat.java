package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 平台日交易统计实体（第9章 定时任务生成）
 *
 * <p>每天凌晨由定时任务聚合前一天的注册数、发布数、订单量与成交额，
 * 后台数据看板直接读取该表，避免实时聚合大表。</p>
 */
@Data
@TableName("daily_stat")
public class DailyStat implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 统计日期，唯一索引 */
    private LocalDate statDate;

    /** 新增用户数 */
    private Integer newUserCount;

    /** 新增物品数 */
    private Integer newItemCount;

    /** 订单数（不含已取消） */
    private Integer orderCount;

    /** 成交金额 */
    private BigDecimal tradeAmount;

    private LocalDateTime createTime;
}
