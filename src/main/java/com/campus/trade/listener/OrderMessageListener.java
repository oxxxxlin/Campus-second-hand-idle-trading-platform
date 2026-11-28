package com.campus.trade.listener;

import com.campus.trade.config.RabbitConfig;
import com.campus.trade.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 订单超时取消消息消费者（第8章 RabbitMQ，高阶级扩展）
 *
 * <p>下单时投递到延迟队列，消息到期后经死信交换机转发到此队列；
 * 消费者判断订单是否仍未支付，未支付则取消订单并恢复物品库存。</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
public class OrderMessageListener {

    private final OrderService orderService;

    public OrderMessageListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = RabbitConfig.ORDER_QUEUE)
    public void onOrderDelayMessage(String orderNo) {
        log.info("收到订单延迟消息：{}", orderNo);
        try {
            boolean canceled = orderService.cancelIfUnpaid(orderNo);
            if (canceled) {
                log.info("订单 {} 超时未支付，已自动取消并恢复库存", orderNo);
            } else {
                log.info("订单 {} 已支付或已处理，无需取消", orderNo);
            }
        } catch (Exception e) {
            log.error("处理订单延迟消息失败：{}", orderNo, e);
        }
    }
}
