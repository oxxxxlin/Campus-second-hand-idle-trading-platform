package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 闲置物品实体
 *
 * <p>状态流转：待审核(0) → 在售(1) → 已售出(3)；发布者可下架为 2；
 * 管理员审核不通过为 4。</p>
 */
@Data
@TableName("item")
public class Item implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 发布者 ID */
    private Long userId;

    /** 分类 ID */
    private Long categoryId;

    /** 标题 */
    private String title;

    /** 详细描述 */
    private String description;

    /** 出售价格 */
    private BigDecimal price;

    /** 原价，用于展示折扣 */
    private BigDecimal originalPrice;

    /** 封面图（第一张图） */
    private String coverImg;

    /** 成色 */
    private String conditionLevel;

    /** 交易地点 */
    private String tradePlace;

    /** 状态：0 待审核 1 在售 2 已下架 3 已售出 4 审核不通过 */
    private Integer status;

    /** 浏览量 */
    private Integer viewCount;

    /** 审核意见 / 下架原因 */
    private String auditRemark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
