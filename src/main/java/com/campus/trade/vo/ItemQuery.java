package com.campus.trade.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 物品查询条件（第5章 动态 SQL + 分页）
 *
 * <p>前端筛选栏的所有条件都绑定到该对象，Mapper 中通过
 * {@code <if test="...">} 动态拼接，实现「有值才过滤」。</p>
 */
@Data
public class ItemQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 关键词：标题 / 描述模糊匹配 */
    private String keyword;

    /** 分类 ID */
    private Long categoryId;

    /** 价格区间下限 */
    private java.math.BigDecimal minPrice;

    /** 价格区间上限 */
    private java.math.BigDecimal maxPrice;

    /** 物品状态，后台审核可按状态过滤 */
    private Integer status;

    /** 卖家 ID，用于「我的发布」 */
    private Long userId;

    /** 排序方式：new 最新、priceAsc 价格升序、priceDesc 价格降序、hot 最热 */
    private String sort = "new";

    /** 页码（与页面分页组件的 page 参数保持一致） */
    private long page = 1;

    /** 每页条数 */
    private long pageSize = 12;
}
