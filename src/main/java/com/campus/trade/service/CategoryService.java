package com.campus.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.common.BusinessException;
import com.campus.trade.config.AppProperties;
import com.campus.trade.entity.Category;
import com.campus.trade.mapper.CategoryMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 分类业务 + Redis 缓存（第6章）
 *
 * <p>分类属于典型的「读多写少」数据：首页、发布页、检索页都要用，
 * 因此整体放入 Redis，key 为 campus:all:categories；
 * 任何增删改操作后立即删除缓存，下次访问时重建（Cache Aside 模式）。</p>
 */
@Slf4j
@Service
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final AppProperties appProperties;

    public CategoryService(CategoryMapper categoryMapper,
                           RedisTemplate<String, Object> redisTemplate,
                           AppProperties appProperties) {
        this.categoryMapper = categoryMapper;
        this.redisTemplate = redisTemplate;
        this.appProperties = appProperties;
    }

    /**
     * 全部分类（含停用），带每个分类的在售物品数；优先读缓存
     */
    @SuppressWarnings("unchecked")
    public List<Category> listAll() {
        String key = appProperties.getCache().getCategoryKey();
        if (appProperties.getCache().isEnabled()) {
            try {
                Object cached = redisTemplate.opsForValue().get(key);
                if (cached instanceof List) {
                    return (List<Category>) cached;
                }
            } catch (Exception e) {
                // Redis 不可用时降级为直接查库，保证业务不中断
                log.warn("读取分类缓存失败，降级查询数据库：{}", e.getMessage());
            }
        }
        List<Category> list = categoryMapper.selectWithItemCount();
        if (appProperties.getCache().isEnabled()) {
            try {
                redisTemplate.opsForValue().set(key, list,
                        appProperties.getCache().getCategoryTtl(), TimeUnit.SECONDS);
            } catch (Exception e) {
                log.warn("写入分类缓存失败：{}", e.getMessage());
            }
        }
        return list;
    }

    /**
     * 启用的分类，用于前台导航与发布页下拉
     */
    public List<Category> listEnabled() {
        List<Category> all = listAll();
        if (all == null) {
            return new ArrayList<>();
        }
        return all.stream()
                .filter(c -> c.getStatus() != null && c.getStatus() == 1)
                .collect(Collectors.toList());
    }

    public Category getById(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException("分类不存在");
        }
        return category;
    }

    /**
     * 新增或修改分类
     */
    @Transactional(rollbackFor = Exception.class)
    public void save(Category category) {
        if (category.getName() == null || category.getName().trim().isEmpty()) {
            throw new BusinessException("分类名称不能为空");
        }
        Long count = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getName, category.getName().trim())
                .ne(category.getId() != null, Category::getId, category.getId()));
        if (count != null && count > 0) {
            throw new BusinessException("分类名称已存在");
        }
        category.setName(category.getName().trim());
        if (category.getSort() == null) {
            category.setSort(0);
        }
        if (category.getStatus() == null) {
            category.setStatus(1);
        }
        if (category.getIcon() == null || category.getIcon().isEmpty()) {
            category.setIcon("📦");
        }
        if (category.getId() == null) {
            categoryMapper.insert(category);
        } else {
            categoryMapper.updateById(category);
        }
        evictCache();
    }

    /**
     * 删除分类：分类下还有物品时禁止删除，避免产生孤儿数据
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        int count = categoryMapper.countItemsByCategory(id);
        if (count > 0) {
            throw new BusinessException("该分类下还有 " + count + " 件物品，不能删除");
        }
        categoryMapper.deleteById(id);
        evictCache();
    }

    /**
     * 清除分类缓存
     */
    public void evictCache() {
        try {
            redisTemplate.delete(appProperties.getCache().getCategoryKey());
            log.debug("已清除分类缓存");
        } catch (Exception e) {
            log.warn("清除分类缓存失败：{}", e.getMessage());
        }
    }
}
