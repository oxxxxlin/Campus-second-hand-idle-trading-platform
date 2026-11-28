package com.campus.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.trade.entity.Orders;
import com.campus.trade.vo.OrderVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 订单 Mapper
 */
@Mapper
public interface OrderMapper extends BaseMapper<Orders> {

    /**
     * 订单分页查询：关联物品与买卖双方，支持按买家 / 卖家 / 状态 / 订单号过滤
     */
    IPage<OrderVO> selectOrderPage(IPage<OrderVO> page,
                                   @Param("buyerId") Long buyerId,
                                   @Param("sellerId") Long sellerId,
                                   @Param("status") Integer status,
                                   @Param("keyword") String keyword);

    /**
     * 订单详情（按订单号）
     */
    OrderVO selectOrderDetail(@Param("orderNo") String orderNo);
}
