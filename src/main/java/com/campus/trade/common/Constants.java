package com.campus.trade.common;

import java.util.Arrays;
import java.util.List;

/**
 * 全局常量：角色、状态值与其文字描述
 *
 * <p>状态值统一在此维护，避免魔法数字散落在各层代码中。</p>
 */
public final class Constants {

    private Constants() {
    }

    /* ==================== 角色（第7章 Spring Security） ==================== */
    public static final String ROLE_USER = "USER";        // 普通用户
    public static final String ROLE_SELLER = "SELLER";    // 认证卖家（高阶：细粒度角色）
    public static final String ROLE_ADMIN = "ADMIN";      // 超级管理员

    /** 认证卖家门槛：成功完成交易笔数 */
    public static final int SELLER_CERTIFY_ORDERS = 3;

    /* ==================== 账号状态 ==================== */
    public static final int USER_DISABLED = 0;
    public static final int USER_ENABLED = 1;

    /* ==================== 物品状态 ==================== */
    public static final int ITEM_PENDING = 0;   // 待审核
    public static final int ITEM_ON_SALE = 1;   // 在售
    public static final int ITEM_OFFLINE = 2;   // 已下架
    public static final int ITEM_SOLD = 3;      // 已售出
    public static final int ITEM_REJECTED = 4;  // 审核不通过

    /* ==================== 订单状态 ==================== */
    public static final int ORDER_UNPAID = 0;    // 待支付
    public static final int ORDER_PAID = 1;      // 已支付 / 待交付
    public static final int ORDER_FINISHED = 2;  // 已完成
    public static final int ORDER_CANCELED = 3;  // 已取消

    /* ==================== 会话与缓存 key ==================== */
    public static final String SESSION_USER = "loginUser";
    public static final String IDEMPOTENT_KEY_PREFIX = "campus:order:token:";

    /**
     * 物品状态文字
     */
    public static String itemStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case ITEM_PENDING:
                return "待审核";
            case ITEM_ON_SALE:
                return "在售";
            case ITEM_OFFLINE:
                return "已下架";
            case ITEM_SOLD:
                return "已售出";
            case ITEM_REJECTED:
                return "审核不通过";
            default:
                return "未知";
        }
    }

    /**
     * 订单状态文字
     */
    public static String orderStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case ORDER_UNPAID:
                return "待支付";
            case ORDER_PAID:
                return "待交付";
            case ORDER_FINISHED:
                return "已完成";
            case ORDER_CANCELED:
                return "已取消";
            default:
                return "未知";
        }
    }

    /**
     * 物品成色选项
     */
    public static List<String> conditionOptions() {
        return Arrays.asList("全新", "几乎全新", "轻微使用痕迹", "明显使用痕迹", "功能正常");
    }

    /**
     * 状态对应的样式类（页面徽标颜色）
     */
    public static String itemStatusClass(Integer status) {
        if (status == null) {
            return "badge-gray";
        }
        switch (status) {
            case ITEM_ON_SALE:
                return "badge-green";
            case ITEM_PENDING:
                return "badge-orange";
            case ITEM_SOLD:
                return "badge-blue";
            default:
                return "badge-gray";
        }
    }
}
