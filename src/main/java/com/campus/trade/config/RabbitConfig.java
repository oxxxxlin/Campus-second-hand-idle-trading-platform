package com.campus.trade.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 配置（第8章 消息服务 / 高阶级扩展）
 *
 * <p>业务队列：下单成功后异步发送通知与邮件，实现业务解耦；</p>
 * <p>延迟队列：基于「TTL + 死信交换机」实现下单 30 分钟未支付自动取消并恢复库存。
 * 消息先进入延迟队列，到期后成为死信被转发到业务交换机，由消费者判断订单状态。</p>
 *
 * <p>默认关闭（app.mq.enabled=false），保证没有 RabbitMQ 的环境也能正常启动；
 * 需要演示消息队列时把开关改为 true 并启动 RabbitMQ 即可。</p>
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
public class RabbitConfig {

    public static final String ORDER_QUEUE = "campus.order.queue";
    public static final String ORDER_EXCHANGE = "campus.order.exchange";
    public static final String ORDER_ROUTING_KEY = "order.created";

    public static final String ORDER_DELAY_QUEUE = "campus.order.delay.queue";
    public static final String ORDER_DELAY_EXCHANGE = "campus.order.delay.exchange";
    public static final String ORDER_DELAY_ROUTING_KEY = "order.delay";

    private final AppProperties appProperties;

    public RabbitConfig(AppProperties appProperties) {
        this.appProperties = appProperties;
        log.info("RabbitMQ 已启用，延迟时间 {} ms", appProperties.getMq().getOrderDelayMs());
    }

    /** 业务交换机 */
    @Bean
    public DirectExchange orderExchange() {
        return new DirectExchange(ORDER_EXCHANGE, true, false);
    }

    /** 业务队列：订单创建后的异步处理 */
    @Bean
    public Queue orderQueue() {
        return QueueBuilder.durable(ORDER_QUEUE).build();
    }

    @Bean
    public Binding orderBinding() {
        return BindingBuilder.bind(orderQueue()).to(orderExchange()).with(ORDER_ROUTING_KEY);
    }

    /** 延迟交换机 */
    @Bean
    public DirectExchange orderDelayExchange() {
        return new DirectExchange(ORDER_DELAY_EXCHANGE, true, false);
    }

    /** 延迟队列：消息在这里等待 TTL，到期后死信转发到业务交换机 */
    @Bean
    public Queue orderDelayQueue() {
        return QueueBuilder.durable(ORDER_DELAY_QUEUE)
                .withArgument("x-message-ttl", appProperties.getMq().getOrderDelayMs())
                .withArgument("x-dead-letter-exchange", ORDER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", ORDER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding orderDelayBinding() {
        return BindingBuilder.bind(orderDelayQueue()).to(orderDelayExchange())
                .with(ORDER_DELAY_ROUTING_KEY);
    }
}
