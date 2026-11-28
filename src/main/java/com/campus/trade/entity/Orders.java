package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体
 *
 * <p>表名使用 {@code orders}，避免与 MySQL 关键字 order 冲突。
 * 状态流转：待支付(0) → 待交付(1) → 已完成(2)；待支付可取消为 3。</p>
 */
@Data
@TableName("orders")
public class Orders implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务订单号，唯一索引，用于幂等控制 */
    private String orderNo;

    private Long itemId;

    private Long buyerId;

    private Long sellerId;

    /** 成交金额 */
    private BigDecimal amount;

    /** 状态：0 待支付 1 待交付 2 已完成 3 已取消 */
    private Integer status;

    /** 支付时间（模拟支付） */
    private LocalDateTime payTime;

    /** 交易完成时间 */
    private LocalDateTime finishTime;

    /** 取消原因 */
    private String cancelReason;

    /** 买家留言（如约定的交易时间地点） */
    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
