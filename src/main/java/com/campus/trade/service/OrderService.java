package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.common.PageResult;
import com.campus.trade.common.ResultCode;
import com.campus.trade.config.AppProperties;
import com.campus.trade.config.RabbitConfig;
import com.campus.trade.dto.OrderCreateDTO;
import com.campus.trade.entity.Item;
import com.campus.trade.entity.Orders;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.ItemMapper;
import com.campus.trade.mapper.OrderMapper;
import com.campus.trade.mapper.UserMapper;
import com.campus.trade.vo.OrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * 订单业务（高阶级：订单全流程 + 幂等控制）
 *
 * <p>状态流转：待支付(0) → 待交付(1) → 已完成(2)，待支付可取消(3)。</p>
 * <p>并发与幂等：</p>
 * <ul>
 *   <li>Redis 令牌：确认页生成一次性 token，提交后立即失效，防止表单重复提交；</li>
 *   <li>数据库乐观更新：{@code UPDATE item SET status=3 WHERE id=? AND status=1}，
 *       只有抢到物品的用户才能创建订单，天然防止超卖；</li>
 *   <li>订单号唯一索引：最后一道防线，重复订单号直接插入失败。</li>
 * </ul>
 */
@Slf4j
@Service
public class OrderService {

    private static final DateTimeFormatter ORDER_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderMapper orderMapper;
    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final UserService userService;
    private final MailService mailService;
    private final ItemService itemService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final AppProperties appProperties;
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final Random random = new Random();

    public OrderService(OrderMapper orderMapper, ItemMapper itemMapper, UserMapper userMapper,
                        UserService userService, MailService mailService,
                        RedisTemplate<String, Object> redisTemplate, AppProperties appProperties,
                        ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
                        ItemService itemService) {
        this.orderMapper = orderMapper;
        this.itemMapper = itemMapper;
        this.userMapper = userMapper;
        this.userService = userService;
        this.mailService = mailService;
        this.itemService = itemService;
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
        this.rabbitTemplateProvider = rabbitTemplateProvider;
    }

    /* ==================== 下单 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public Orders create(OrderCreateDTO dto) {
        Long buyerId = userService.currentUserId();

        // 1. 一次性令牌校验：0=未使用，1=已使用；Redis 不可用时自动降级，不影响主流程
        if (dto.getToken() != null && !dto.getToken().isEmpty()) {
            String key = Constants.IDEMPOTENT_KEY_PREFIX + dto.getToken();
            try {
                Object value = redisTemplate.opsForValue().get(key);
                if (value == null) {
                    log.warn("下单令牌不存在或已过期：{}", dto.getToken());
                } else if ("1".equals(String.valueOf(value))) {
                    throw new BusinessException(ResultCode.ORDER_REPEAT_SUBMIT);
                } else {
                    redisTemplate.opsForValue().set(key, "1", 10, TimeUnit.MINUTES);
                }
            } catch (BusinessException be) {
                throw be;
            } catch (Exception e) {
                log.warn("幂等令牌校验失败，降级跳过：{}", e.getMessage());
            }
        }

        // 2. 物品校验
        Item item = itemMapper.selectById(dto.getItemId());
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (item.getStatus() != Constants.ITEM_ON_SALE) {
            throw new BusinessException(ResultCode.ITEM_NOT_ON_SALE);
        }
        if (item.getUserId().equals(buyerId)) {
            throw new BusinessException("不能购买自己发布的物品");
        }

        // 3. 抢锁物品：状态从「在售」原子改为「已售出」，失败说明已被他人下单
        int rows = itemMapper.updateStatus(item.getId(), Constants.ITEM_SOLD, Constants.ITEM_ON_SALE);
        if (rows == 0) {
            throw new BusinessException("手慢了，该物品已被其他同学下单");
        }
        // 状态变更后同步清除详情缓存，避免页面显示「在售」
        itemService.evictDetail(item.getId());

        // 4. 创建订单
        Orders order = new Orders();
        order.setOrderNo(generateOrderNo());
        order.setItemId(item.getId());
        order.setBuyerId(buyerId);
        order.setSellerId(item.getUserId());
        order.setAmount(item.getPrice());
        order.setStatus(Constants.ORDER_UNPAID);
        order.setRemark(dto.getRemark());
        orderMapper.insert(order);

        // 5. 投递延迟消息：30 分钟未支付自动取消（MQ 开启时生效）
        sendDelayMessage(order.getOrderNo());

        // 6. 异步通知卖家
        User seller = userMapper.selectById(item.getUserId());
        if (seller != null && seller.getEmail() != null) {
            mailService.send(seller.getEmail(), "【校园闲置集市】你有一笔新订单", "新订单提醒",
                    "物品：《" + item.getTitle() + "》\n金额：￥" + item.getPrice()
                            + "\n请及时与买家约定交易时间地点，并在买家付款后完成交付。");
        }
        log.info("用户 {} 下单成功，订单号 {}，物品 {}", buyerId, order.getOrderNo(), item.getId());
        return order;
    }

    /* ==================== 支付 / 取消 / 完成 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public void pay(String orderNo) {
        Orders order = requireOrder(orderNo);
        Long userId = userService.currentUserId();
        if (!order.getBuyerId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        if (order.getStatus() != Constants.ORDER_UNPAID) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR);
        }
        Orders update = new Orders();
        update.setId(order.getId());
        update.setStatus(Constants.ORDER_PAID);
        update.setPayTime(LocalDateTime.now());
        orderMapper.updateById(update);

        User seller = userMapper.selectById(order.getSellerId());
        if (seller != null && seller.getEmail() != null) {
            mailService.send(seller.getEmail(), "【校园闲置集市】买家已付款", "付款通知",
                    "订单号：" + order.getOrderNo() + "\n金额：￥" + order.getAmount()
                            + "\n请尽快与买家完成线下交付，交付后由买家确认收货。");
        }
        log.info("订单 {} 支付成功（模拟）", orderNo);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(String orderNo, String reason) {
        Orders order = requireOrder(orderNo);
        Long userId = userService.currentUserId();
        if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        doCancel(order, reason == null || reason.trim().isEmpty() ? "用户主动取消" : reason.trim());
    }

    /**
     * 买家确认收货，交易完成；卖家成交笔数 +1
     */
    @Transactional(rollbackFor = Exception.class)
    public void finish(String orderNo) {
        Orders order = requireOrder(orderNo);
        Long userId = userService.currentUserId();
        if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        if (order.getStatus() != Constants.ORDER_PAID) {
            throw new BusinessException("只有已付款的订单才能确认完成");
        }
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, order.getId())
                .eq(Orders::getStatus, Constants.ORDER_PAID)
                .set(Orders::getStatus, Constants.ORDER_FINISHED)
                .set(Orders::getFinishTime, LocalDateTime.now()));
        if (rows == 0) {
            throw new BusinessException("订单状态已变更，请刷新后重试");
        }
        userService.increaseSoldCount(order.getSellerId());
        itemService.evictDetail(order.getItemId());
        log.info("订单 {} 交易完成", orderNo);
    }

    /* ==================== 超时取消 ==================== */

    /**
     * 扫描并取消超时未支付订单（定时任务兜底；MQ 开启时由延迟消息更实时地触发）
     */
    public int cancelTimeoutOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(appProperties.getOrder().getPayTimeoutMinutes());
        List<Orders> list = orderMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, Constants.ORDER_UNPAID)
                .lt(Orders::getCreateTime, deadline));
        int count = 0;
        for (Orders order : list) {
            try {
                doCancel(order, "超过 " + appProperties.getOrder().getPayTimeoutMinutes() + " 分钟未支付，系统自动取消");
                count++;
            } catch (Exception e) {
                log.warn("自动取消订单 {} 失败：{}", order.getOrderNo(), e.getMessage());
            }
        }
        if (count > 0) {
            log.info("超时未支付订单自动取消 {} 笔", count);
        }
        return count;
    }

    /**
     * 按订单号取消未支付订单（MQ 延迟消息消费者调用）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelIfUnpaid(String orderNo) {
        Orders order = orderMapper.selectOne(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getOrderNo, orderNo).last("limit 1"));
        if (order == null || order.getStatus() != Constants.ORDER_UNPAID) {
            return false;
        }
        doCancel(order, "超过 " + appProperties.getOrder().getPayTimeoutMinutes() + " 分钟未支付，系统自动取消");
        return true;
    }

    /**
     * 取消订单并恢复物品库存（状态回到在售）
     */
    private void doCancel(Orders order, String reason) {
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Orders>()
                .eq(Orders::getId, order.getId())
                .eq(Orders::getStatus, Constants.ORDER_UNPAID)
                .set(Orders::getStatus, Constants.ORDER_CANCELED)
                .set(Orders::getCancelReason, reason));
        if (rows == 0) {
            throw new BusinessException(ResultCode.ORDER_STATUS_ERROR);
        }
        // 恢复物品为在售，供其他同学继续购买
        itemMapper.updateStatus(order.getItemId(), Constants.ITEM_ON_SALE, Constants.ITEM_SOLD);
        // 物品恢复在售，同步清除详情缓存
        itemService.evictDetail(order.getItemId());
        log.info("订单 {} 已取消：{}", order.getOrderNo(), reason);
    }

    /* ==================== 查询 ==================== */

    public PageResult<OrderVO> pageOrders(Long buyerId, Long sellerId, Integer status,
                                          String keyword, long pageNum, long pageSize) {
        Page<OrderVO> page = new Page<>(pageNum, pageSize);
        IPage<OrderVO> result = orderMapper.selectOrderPage(page, buyerId, sellerId, status, keyword);
        return PageResult.of(result);
    }

    public PageResult<OrderVO> myOrders(String type, Integer status, long pageNum, long pageSize) {
        Long userId = userService.currentUserId();
        if ("sell".equals(type)) {
            return pageOrders(null, userId, status, null, pageNum, pageSize);
        }
        return pageOrders(userId, null, status, null, pageNum, pageSize);
    }

    /**
     * 统计当前用户作为买家的订单数量（个人中心展示）
     */
    public long countAsBuyer(Long userId, Integer status) {
        return orderMapper.selectCount(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getBuyerId, userId)
                .eq(status != null, Orders::getStatus, status));
    }

    /**
     * 统计当前用户作为卖家的订单数量
     */
    public long countAsSeller(Long userId, Integer status) {
        return orderMapper.selectCount(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getSellerId, userId)
                .eq(status != null, Orders::getStatus, status));
    }

    public OrderVO detail(String orderNo) {        OrderVO vo = orderMapper.selectOrderDetail(orderNo);
        if (vo == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_EXIST);
        }
        Long userId = userService.currentUserId();
        if (!vo.getBuyerId().equals(userId) && !vo.getSellerId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return vo;
    }

    public Orders requireOrder(String orderNo) {
        Orders order = orderMapper.selectOne(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getOrderNo, orderNo).last("limit 1"));
        if (order == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_EXIST);
        }
        return order;
    }

    /**
     * 生成确认页一次性令牌
     */
    public String createOrderToken() {
        String token = java.util.UUID.randomUUID().toString().replace("-", "");
        try {
            redisTemplate.opsForValue().set(Constants.IDEMPOTENT_KEY_PREFIX + token, "0", 10, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("生成下单令牌失败（Redis 不可用）：{}", e.getMessage());
        }
        return token;
    }

    private String generateOrderNo() {
        return "CT" + LocalDateTime.now().format(ORDER_NO_FORMAT)
                + String.format("%04d", random.nextInt(10000));
    }

    /**
     * 投递订单延迟消息（未开启 MQ 时静默跳过）
     */
    private void sendDelayMessage(String orderNo) {
        if (!appProperties.getMq().isEnabled()) {
            return;
        }
        RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
        if (template == null) {
            return;
        }
        try {
            template.convertAndSend(RabbitConfig.ORDER_DELAY_EXCHANGE,
                    RabbitConfig.ORDER_DELAY_ROUTING_KEY, orderNo);
            log.info("已投递订单延迟消息：{}", orderNo);
        } catch (Exception e) {
            log.error("投递订单延迟消息失败：{}", orderNo, e);
        }
    }
}
