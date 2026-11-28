package com.campus.trade.vo;

import com.campus.trade.common.Constants;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单视图对象：订单 + 物品 + 买卖双方信息
 */
@Data
public class OrderVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String orderNo;
    private BigDecimal amount;
    private Integer status;
    private String remark;
    private String cancelReason;
    private LocalDateTime createTime;
    private LocalDateTime payTime;
    private LocalDateTime finishTime;

    private Long itemId;
    private String itemTitle;
    private String itemCover;

    private Long buyerId;
    private String buyerName;

    private Long sellerId;
    private String sellerName;

    /**
     * 订单状态文字
     */
    @JsonIgnore
    public String getStatusText() {
        return Constants.orderStatusText(status);
    }

    /**
     * 订单状态样式类
     */
    @JsonIgnore
    public String getStatusClass() {
        if (status == null) {
            return "badge-gray";
        }
        switch (status) {
            case Constants.ORDER_UNPAID:
                return "badge-orange";
            case Constants.ORDER_PAID:
                return "badge-blue";
            case Constants.ORDER_FINISHED:
                return "badge-green";
            default:
                return "badge-gray";
        }
    }
}
