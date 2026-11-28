package com.campus.trade.vo;

import com.campus.trade.common.Constants;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物品列表 / 详情视图对象
 *
 * <p>由 Mapper 的多表关联查询直接映射（item + category + user），
 * 页面无需再逐条查询分类名与卖家昵称，避免 N+1 查询。</p>
 */
@Data
public class ItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private String coverImg;
    private String conditionLevel;
    private String tradePlace;
    private Integer status;
    private Integer viewCount;
    private String auditRemark;
    private LocalDateTime createTime;

    private Long categoryId;
    private String categoryName;

    private Long userId;
    private String sellerName;
    private String sellerAvatar;
    private String sellerRole;

    /** 留言条数 */
    private Integer messageCount;

    /**
     * 状态文字（页面直接展示，标 @JsonIgnore 避免污染 Redis 缓存 JSON）
     */
    @JsonIgnore
    public String getStatusText() {
        return Constants.itemStatusText(status);
    }

    /**
     * 状态样式类（页面徽标颜色）
     */
    @JsonIgnore
    public String getStatusClass() {
        return Constants.itemStatusClass(status);
    }
}
