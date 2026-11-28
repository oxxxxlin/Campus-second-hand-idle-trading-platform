package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.BusinessException;
import com.campus.trade.common.Constants;
import com.campus.trade.common.PageResult;
import com.campus.trade.common.ResultCode;
import com.campus.trade.config.AppProperties;
import com.campus.trade.dto.ItemFormDTO;
import com.campus.trade.entity.Item;
import com.campus.trade.entity.ItemImage;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.ItemImageMapper;
import com.campus.trade.mapper.ItemMapper;
import com.campus.trade.mapper.UserMapper;
import com.campus.trade.util.FileUploadUtil;
import com.campus.trade.vo.ItemQuery;
import com.campus.trade.vo.ItemVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 物品业务：发布、编辑、下架、审核、检索、热门缓存
 */
@Slf4j
@Service
public class ItemService {

    /** 违规关键词，发布时做基础拦截（配合后台人工审核） */
    private static final List<String> BANNED_WORDS = Arrays.asList(
            "代考", "代写", "烟草", "香烟", "管制刀具", "处方药", "银行卡", "身份证", "黄牛");

    private static final String DEFAULT_COVER = "/images/demo/placeholder.svg";

    /* ---------- Redis 键定义（第6章 缓存 + 第8章 高阶级 多级缓存） ---------- */
    /** 物品详情缓存键前缀 */
    private static final String DETAIL_KEY_PREFIX = "campus:item:detail:";
    /** 详情缓存互斥锁（防击穿） */
    private static final String DETAIL_LOCK_PREFIX = "campus:item:lock:";
    /** 浏览量计数（与缓存解耦，保证详情页数字实时） */
    private static final String VIEW_COUNT_PREFIX = "campus:item:views:";
    /** 用户浏览记录（Redis List，仅保留最近 20 条） */
    private static final String VIEW_HISTORY_PREFIX = "campus:user:history:";
    /** 用户收藏（Redis Set） */
    private static final String FAVORITE_PREFIX = "campus:user:favorite:";
    /** 空值标记：缓存穿透保护 */
    private static final String NULL_VALUE = "__NULL__";
    /** 空值缓存时长（秒） */
    private static final long NULL_TTL = 60;
    /** 浏览记录保留条数 */
    private static final int HISTORY_LIMIT = 20;

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final UserMapper userMapper;
    private final FileUploadUtil fileUploadUtil;
    private final RedisTemplate<String, Object> redisTemplate;
    private final AppProperties appProperties;
    private final MailService mailService;
    private final UserService userService;

    public ItemService(ItemMapper itemMapper, ItemImageMapper itemImageMapper, UserMapper userMapper,
                       FileUploadUtil fileUploadUtil, RedisTemplate<String, Object> redisTemplate,
                       AppProperties appProperties, MailService mailService, UserService userService) {
        this.itemMapper = itemMapper;
        this.itemImageMapper = itemImageMapper;
        this.userMapper = userMapper;
        this.fileUploadUtil = fileUploadUtil;
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
        this.mailService = mailService;
        this.userService = userService;
    }

    /* ==================== 查询 ==================== */

    public PageResult<ItemVO> pageItems(ItemQuery query) {
        Page<ItemVO> page = new Page<>(query.getPage(), query.getPageSize());
        IPage<ItemVO> result = itemMapper.selectItemPage(page, query);
        return PageResult.of(result);
    }

    /**
     * 物品详情查询（Cache Aside + 三防）
     *
     * <ol>
     *   <li><b>防穿透</b>：查不到的数据写入 {@code __NULL__} 标记，短 TTL 60 秒，避免恶意 ID 反复打库；</li>
     *   <li><b>防击穿</b>：热点 key 过期瞬间用 Redis {@code SETNX} 互斥锁，只放一个线程回源，其余线程短暂等待后读缓存；</li>
     *   <li><b>防雪崩</b>：TTL 增加 0~60 秒随机抖动，避免同一时刻批量 key 集体过期。</li>
     * </ol>
     *
     * <p>浏览量单独用计数器维护：数据库持久化 + Redis 自增，读到的数字不受缓存 TTL 影响。</p>
     */
    public ItemVO detail(Long id, boolean increaseView) {
        boolean cacheEnabled = appProperties.getCache().isEnabled();
        String key = DETAIL_KEY_PREFIX + id;
        ItemVO vo = cacheEnabled ? readDetailCache(key) : null;

        if (vo == null) {
            vo = loadDetailFromDb(id, key, cacheEnabled);
        }

        // 浏览量：先落库再自增计数器，缓存命中与否都能拿到实时值
        long views = increaseView ? increaseViews(id, vo.getViewCount()) : readViews(id, vo.getViewCount());
        vo.setViewCount((int) views);
        return vo;
    }

    /**
     * 读取详情缓存；命中空值标记时直接抛「物品不存在」，不再查库
     */
    private ItemVO readDetailCache(String key) {
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (NULL_VALUE.equals(cached)) {
                throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
            }
            return cached instanceof ItemVO ? (ItemVO) cached : null;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("读取物品详情缓存失败，降级查库：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 回源查库：带互斥锁防止缓存击穿
     */
    private ItemVO loadDetailFromDb(Long id, String key, boolean cacheEnabled) {
        String lockKey = DETAIL_LOCK_PREFIX + id;
        boolean locked = false;
        if (cacheEnabled) {
            try {
                locked = Boolean.TRUE.equals(redisTemplate.opsForValue()
                        .setIfAbsent(lockKey, "1", 5, TimeUnit.SECONDS));
            } catch (Exception e) {
                log.warn("获取详情缓存锁失败：{}", e.getMessage());
            }
            if (!locked) {
                // 没抢到锁：短暂等待后重试读缓存，避免并发全部压到数据库
                try {
                    Thread.sleep(50);
                    ItemVO waiting = readDetailCache(key);
                    if (waiting != null) {
                        return waiting;
                    }
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        try {
            ItemVO vo = itemMapper.selectItemDetail(id);
            if (vo == null) {
                if (cacheEnabled) {
                    cacheNullValue(key);
                }
                throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
            }
            if (cacheEnabled) {
                writeDetailCache(key, vo);
            }
            return vo;
        } finally {
            if (locked) {
                try {
                    redisTemplate.delete(lockKey);
                } catch (Exception e) {
                    log.warn("释放详情缓存锁失败：{}", e.getMessage());
                }
            }
        }
    }

    private void cacheNullValue(String key) {
        try {
            redisTemplate.opsForValue().set(key, NULL_VALUE, NULL_TTL, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("写入空值缓存失败：{}", e.getMessage());
        }
    }

    private void writeDetailCache(String key, ItemVO vo) {
        try {
            long ttl = appProperties.getCache().getItemDetailTtl() + (long) (Math.random() * 60);
            redisTemplate.opsForValue().set(key, vo, ttl, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("写入物品详情缓存失败：{}", e.getMessage());
        }
    }

    /**
     * 浏览量自增：数据库持久化 + Redis 计数器
     */
    private long increaseViews(Long id, Integer dbValue) {
        itemMapper.increaseViewCount(id);
        String key = VIEW_COUNT_PREFIX + id;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                // 计数器首次建立时以数据库值为基准
                redisTemplate.opsForValue().set(key, (dbValue == null ? 0 : dbValue) + 1);
                return (dbValue == null ? 0 : dbValue) + 1;
            }
            return count == null ? (dbValue == null ? 0 : dbValue) : count;
        } catch (Exception e) {
            log.warn("浏览量计数器不可用，返回数据库值：{}", e.getMessage());
            return dbValue == null ? 0 : dbValue;
        }
    }

    /**
     * 只读取浏览量，不写数据库
     */
    private long readViews(Long id, Integer dbValue) {
        if (!appProperties.getCache().isEnabled()) {
            return dbValue == null ? 0 : dbValue;
        }
        try {
            Object count = redisTemplate.opsForValue().get(VIEW_COUNT_PREFIX + id);
            if (count instanceof Number) {
                return ((Number) count).longValue();
            }
        } catch (Exception e) {
            log.warn("读取浏览量计数器失败：{}", e.getMessage());
        }
        return dbValue == null ? 0 : dbValue;
    }

    /* ==================== 浏览记录 / 收藏（Redis 存储） ==================== */

    /**
     * 记录用户浏览记录：Redis List 头插 + 截断，保留最近 {@value #HISTORY_LIMIT} 条
     */
    public void recordViewHistory(Long userId, Long itemId) {
        if (userId == null || itemId == null || !appProperties.getCache().isEnabled()) {
            return;
        }
        String key = VIEW_HISTORY_PREFIX + userId;
        try {
            redisTemplate.opsForList().remove(key, 0, itemId);
            redisTemplate.opsForList().leftPush(key, itemId);
            redisTemplate.opsForList().trim(key, 0, HISTORY_LIMIT - 1);
            redisTemplate.expire(key, 7, TimeUnit.DAYS);
        } catch (Exception e) {
            log.warn("写入浏览记录失败：{}", e.getMessage());
        }
    }

    /**
     * 最近浏览的物品（按浏览时间倒序，已下架的自动跳过）
     */
    public List<ItemVO> recentViewed(Long userId, int limit) {
        List<ItemVO> list = new ArrayList<>();
        if (userId == null || !appProperties.getCache().isEnabled()) {
            return list;
        }
        String key = VIEW_HISTORY_PREFIX + userId;
        try {
            List<Object> ids = redisTemplate.opsForList().range(key, 0, limit - 1L);
            if (ids == null) {
                return list;
            }
            for (Object itemId : ids) {
                if (!(itemId instanceof Number)) {
                    continue;
                }
                ItemVO vo = itemMapper.selectItemDetail(((Number) itemId).longValue());
                if (vo != null) {
                    list.add(vo);
                }
            }
        } catch (Exception e) {
            log.warn("读取浏览记录失败：{}", e.getMessage());
        }
        return list;
    }

    /**
     * 切换收藏状态，返回 true 表示已收藏
     */
    public boolean toggleFavorite(Long userId, Long itemId) {
        if (userId == null || itemId == null) {
            throw new BusinessException("请先登录");
        }
        String key = FAVORITE_PREFIX + userId;
        try {
            Boolean member = redisTemplate.opsForSet().isMember(key, itemId);
            if (Boolean.TRUE.equals(member)) {
                redisTemplate.opsForSet().remove(key, itemId);
                return false;
            }
            redisTemplate.opsForSet().add(key, itemId);
            redisTemplate.expire(key, 30, TimeUnit.DAYS);
            return true;
        } catch (Exception e) {
            log.warn("收藏操作失败：{}", e.getMessage());
            throw new BusinessException("收藏服务暂时不可用，请稍后再试");
        }
    }

    public boolean isFavorite(Long userId, Long itemId) {
        if (userId == null || itemId == null || !appProperties.getCache().isEnabled()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.opsForSet()
                    .isMember(FAVORITE_PREFIX + userId, itemId));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 我的收藏列表
     */
    public List<ItemVO> favoriteItems(Long userId) {
        List<ItemVO> list = new ArrayList<>();
        if (userId == null || !appProperties.getCache().isEnabled()) {
            return list;
        }
        try {
            java.util.Set<Object> ids = redisTemplate.opsForSet().members(FAVORITE_PREFIX + userId);
            if (ids == null) {
                return list;
            }
            for (Object itemId : ids) {
                if (!(itemId instanceof Number)) {
                    continue;
                }
                ItemVO vo = itemMapper.selectItemDetail(((Number) itemId).longValue());
                if (vo != null) {
                    list.add(vo);
                }
            }
            list.sort((a, b) -> Long.compare(b.getId(), a.getId()));
        } catch (Exception e) {
            log.warn("读取收藏列表失败：{}", e.getMessage());
        }
        return list;
    }

    /**
     * 清除单个物品的详情缓存（物品信息变更时调用）
     */
    public void evictDetail(Long id) {
        if (id == null) {
            return;
        }
        try {
            redisTemplate.delete(DETAIL_KEY_PREFIX + id);
            log.debug("已清除物品 {} 的详情缓存", id);
        } catch (Exception e) {
            log.warn("清除物品详情缓存失败：{}", e.getMessage());
        }
    }

    /**
     * 物品图片列表
     */
    public List<ItemImage> images(Long itemId) {
        return itemImageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                .eq(ItemImage::getItemId, itemId)
                .orderByAsc(ItemImage::getSort)
                .orderByAsc(ItemImage::getId));
    }

    /**
     * 首页热门物品：Redis 缓存（Cache Aside）
     */
    @SuppressWarnings("unchecked")
    public List<ItemVO> hotItems() {
        String key = appProperties.getCache().getHotItemKey();
        int size = appProperties.getCache().getHotItemSize();
        if (appProperties.getCache().isEnabled()) {
            try {
                Object cached = redisTemplate.opsForValue().get(key);
                if (cached instanceof List) {
                    List<ItemVO> list = (List<ItemVO>) cached;
                    if (!list.isEmpty()) {
                        return list;
                    }
                }
            } catch (Exception e) {
                log.warn("读取热门物品缓存失败，降级查询数据库：{}", e.getMessage());
            }
        }
        List<ItemVO> list = itemMapper.selectHotItems(size);
        if (appProperties.getCache().isEnabled()) {
            try {
                redisTemplate.opsForValue().set(key, list,
                        appProperties.getCache().getHotItemTtl(), TimeUnit.SECONDS);
            } catch (Exception e) {
                log.warn("写入热门物品缓存失败：{}", e.getMessage());
            }
        }
        return list;
    }

    public List<ItemVO> latestItems(int limit) {
        return itemMapper.selectLatestItems(limit);
    }

    /**
     * 统计某用户发布的物品数量，status 为 null 时统计全部
     */
    public long countByUser(Long userId, Integer status) {
        return itemMapper.selectCount(new LambdaQueryWrapper<Item>()
                .eq(Item::getUserId, userId)
                .eq(status != null, Item::getStatus, status));
    }

    /**
     * 清除首页热门缓存：物品状态变化后调用，保证数据一致性
     */
    public void evictHotCache() {
        try {
            redisTemplate.delete(appProperties.getCache().getHotItemKey());
            log.debug("已清除首页热门物品缓存");
        } catch (Exception e) {
            log.warn("清除热门缓存失败：{}", e.getMessage());
        }
    }

    /* ==================== 发布与维护 ==================== */

    /**
     * 发布闲置物品：保存物品 + 多图，进入待审核状态
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publish(ItemFormDTO dto, MultipartFile[] files) {
        Long userId = userService.currentUserId();
        checkContent(dto);

        Item item = new Item();
        item.setUserId(userId);
        item.setCategoryId(dto.getCategoryId());
        item.setTitle(dto.getTitle().trim());
        item.setDescription(dto.getDescription().trim());
        item.setPrice(dto.getPrice());
        item.setOriginalPrice(dto.getOriginalPrice());
        item.setConditionLevel(dto.getConditionLevel());
        item.setTradePlace(dto.getTradePlace());
        item.setStatus(Constants.ITEM_PENDING);
        item.setViewCount(0);
        itemMapper.insert(item);

        List<String> urls = saveImages(item.getId(), files, 0);
        Item update = new Item();
        update.setId(item.getId());
        update.setCoverImg(urls.isEmpty() ? DEFAULT_COVER : urls.get(0));
        itemMapper.updateById(update);

        log.info("用户 {} 发布物品：{}（待审核）", userId, item.getTitle());
        return item.getId();
    }

    /**
     * 编辑物品：仅本人可编辑，编辑后重新进入待审核
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ItemFormDTO dto, MultipartFile[] files) {
        if (dto.getId() == null) {
            throw new BusinessException("物品 ID 不能为空");
        }
        Long userId = userService.currentUserId();
        Item item = itemMapper.selectById(dto.getId());
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (!item.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.ITEM_NOT_OWNER);
        }
        if (item.getStatus() == Constants.ITEM_SOLD) {
            throw new BusinessException("已售出的物品不能编辑");
        }
        checkContent(dto);

        Item update = new Item();
        update.setId(item.getId());
        update.setCategoryId(dto.getCategoryId());
        update.setTitle(dto.getTitle().trim());
        update.setDescription(dto.getDescription().trim());
        update.setPrice(dto.getPrice());
        update.setOriginalPrice(dto.getOriginalPrice());
        update.setConditionLevel(dto.getConditionLevel());
        update.setTradePlace(dto.getTradePlace());
        update.setStatus(Constants.ITEM_PENDING);
        update.setAuditRemark(null);
        itemMapper.updateById(update);

        saveImages(item.getId(), files, 90);
        evictHotCache();
        evictDetail(item.getId());
        log.info("用户 {} 编辑物品 {}", userId, item.getId());
    }

    /**
     * 下架：仅本人在售物品可下架
     */
    @Transactional(rollbackFor = Exception.class)
    public void offline(Long id) {
        Long userId = userService.currentUserId();
        Item item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (!item.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.ITEM_NOT_OWNER);
        }
        int rows = itemMapper.updateStatus(id, Constants.ITEM_OFFLINE, Constants.ITEM_ON_SALE);
        if (rows == 0) {
            throw new BusinessException("当前状态不允许下架");
        }
        evictHotCache();
        evictDetail(id);
    }

    /**
     * 重新上架：已下架物品恢复到待审核
     */
    @Transactional(rollbackFor = Exception.class)
    public void rePublish(Long id) {
        Long userId = userService.currentUserId();
        Item item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (!item.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.ITEM_NOT_OWNER);
        }
        if (item.getStatus() != Constants.ITEM_OFFLINE && item.getStatus() != Constants.ITEM_REJECTED) {
            throw new BusinessException("只有已下架或审核不通过的物品才能重新上架");
        }
        // 以读到的状态作为期望状态，防止并发下重复提交
        int rows = itemMapper.updateStatus(id, Constants.ITEM_PENDING, item.getStatus());
        if (rows == 0) {
            throw new BusinessException("物品状态已变化，请刷新后重试");
        }
        evictHotCache();
        evictDetail(id);
    }

    /**
     * 删除：逻辑删除，仅本人可操作
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long userId = userService.currentUserId();
        Item item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (!item.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.ITEM_NOT_OWNER);
        }
        if (item.getStatus() == Constants.ITEM_SOLD) {
            throw new BusinessException("已售出的物品不能删除");
        }
        itemMapper.deleteById(id);
        evictHotCache();
        evictDetail(id);
    }

    /* ==================== 后台审核 ==================== */

    /**
     * 审核物品：通过则上架，驳回则记录审核意见并邮件通知卖家
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, boolean pass, String remark) {
        Item item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        if (item.getStatus() != Constants.ITEM_PENDING) {
            throw new BusinessException("该物品不处于待审核状态");
        }
        int target = pass ? Constants.ITEM_ON_SALE : Constants.ITEM_REJECTED;
        int rows = itemMapper.updateStatus(id, target, Constants.ITEM_PENDING);
        if (rows == 0) {
            throw new BusinessException("审核失败，请刷新后重试");
        }
        Item update = new Item();
        update.setId(id);
        update.setAuditRemark(pass ? "审核通过" : (remark == null || remark.trim().isEmpty() ? "内容不符合平台规范" : remark.trim()));
        itemMapper.updateById(update);
        evictHotCache();
        evictDetail(id);

        // 审核结果邮件通知卖家
        User seller = userMapper.selectById(item.getUserId());
        if (seller != null && seller.getEmail() != null) {
            String title = pass ? "物品审核通过" : "物品审核未通过";
            String content = "你发布的《" + item.getTitle() + "》" + (pass ? "已通过审核，现已上架展示。"
                    : "未通过审核。\n审核意见：" + update.getAuditRemark() + "\n修改后可重新提交审核。");
            mailService.send(seller.getEmail(), "【校园闲置集市】" + title, title, content);
        }
        log.info("物品 {} 审核结果：{}", id, pass ? "通过" : "驳回");
    }

    /**
     * 管理员强制下架违规物品
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminOffline(Long id, String reason) {
        Item item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_EXIST);
        }
        int rows = itemMapper.updateStatus(id, Constants.ITEM_OFFLINE, item.getStatus());
        if (rows == 0) {
            throw new BusinessException("下架失败，请刷新后重试");
        }
        Item update = new Item();
        update.setId(id);
        update.setAuditRemark(reason == null || reason.trim().isEmpty() ? "管理员下架" : reason.trim());
        itemMapper.updateById(update);
        evictHotCache();
        evictDetail(id);

        User seller = userMapper.selectById(item.getUserId());
        if (seller != null && seller.getEmail() != null) {
            mailService.send(seller.getEmail(), "【校园闲置集市】物品被下架", "物品被下架通知",
                    "你发布的《" + item.getTitle() + "》已被管理员下架。\n原因：" + update.getAuditRemark());
        }
    }

    /* ==================== 定时任务支撑 ==================== */

    /**
     * 清理长期已下架物品，返回清理条数
     */
    public int cleanOfflineItems(int days) {
        int rows = itemMapper.cleanOfflineItems(days);
        if (rows > 0) {
            evictHotCache();
            log.info("定时任务清理超过 {} 天的已下架物品，共 {} 条", days, rows);
        }
        return rows;
    }

    /* ==================== 私有方法 ==================== */

    private void checkContent(ItemFormDTO dto) {
        String text = (dto.getTitle() == null ? "" : dto.getTitle())
                + (dto.getDescription() == null ? "" : dto.getDescription());
        for (String word : BANNED_WORDS) {
            if (text.contains(word)) {
                throw new BusinessException("内容包含违规关键词「" + word + "」，请修改后再提交");
            }
        }
        if (dto.getOriginalPrice() != null && dto.getPrice() != null
                && dto.getOriginalPrice().compareTo(dto.getPrice()) < 0) {
            throw new BusinessException("原价不能低于出售价格");
        }
    }

    private List<String> saveImages(Long itemId, MultipartFile[] files, int startSort) {
        List<String> urls = new ArrayList<>();
        if (files == null || files.length == 0) {
            return urls;
        }
        int sort = startSort;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            String url = fileUploadUtil.upload(file, "item");
            if (url == null) {
                continue;
            }
            ItemImage image = new ItemImage();
            image.setItemId(itemId);
            image.setUrl(url);
            image.setSort(sort++);
            itemImageMapper.insert(image);
            urls.add(url);
        }
        return urls;
    }
}
