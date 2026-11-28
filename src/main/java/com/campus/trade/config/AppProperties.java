package com.campus.trade.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 自定义业务配置绑定（第2章 配置绑定）
 *
 * <p>对应 application.yml 中的 {@code app.*} 节点，不同环境（dev/test/prod）
 * 只需要覆盖对应属性，代码无需改动。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** 上传文件本地存储目录 */
    private String uploadPath = "./uploads/";

    /** 静态资源访问前缀 */
    private String uploadUrlPrefix = "/uploads/";

    /** 平台名称 */
    private String platformName = "校园闲置集市";

    private Cache cache = new Cache();

    private Mail mail = new Mail();

    private Task task = new Task();

    private Mq mq = new Mq();

    private Order order = new Order();

    @Data
    public static class Cache {
        private boolean enabled = true;
        private String hotItemKey = "campus:hot:items";
        private String categoryKey = "campus:all:categories";
        private int hotItemSize = 8;
        private long hotItemTtl = 1800;
        private long categoryTtl = 3600;
        private long itemDetailTtl = 600;
    }

    @Data
    public static class Mail {
        private boolean enabled = false;
        private String from = "campus-trade@example.com";
    }

    @Data
    public static class Task {
        private int offlineItemExpireDays = 30;
    }

    @Data
    public static class Mq {
        private boolean enabled = false;
        private String orderQueue = "campus.order.queue";
        private String orderExchange = "campus.order.exchange";
        private String orderRoutingKey = "order.created";
        private String orderDelayQueue = "campus.order.delay.queue";
        private String orderDelayExchange = "campus.order.delay.exchange";
        private String orderDelayRoutingKey = "order.delay";
        private long orderDelayMs = 1800000L;
    }

    @Data
    public static class Order {
        private int payTimeoutMinutes = 30;
    }
}
