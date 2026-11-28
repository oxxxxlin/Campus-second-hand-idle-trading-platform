package com.campus.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.trade.entity.Item;
import com.campus.trade.vo.ItemQuery;
import com.campus.trade.vo.ItemVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 物品 Mapper
 *
 * <p>单表 CRUD 由 MyBatis-Plus 提供；多表关联、动态条件查询、
 * 浏览量自增等复杂 SQL 写在 ItemMapper.xml 中（第5章）。</p>
 */
@Mapper
public interface ItemMapper extends BaseMapper<Item> {

    /**
     * 条件分页查询：关联分类、卖家表，支持关键词 / 价格区间 / 状态 / 排序
     */
    IPage<ItemVO> selectItemPage(IPage<ItemVO> page, @Param("q") ItemQuery query);

    /**
     * 物品详情（含分类名、卖家信息、留言数）
     */
    ItemVO selectItemDetail(@Param("id") Long id);

    /**
     * 首页热门物品：按浏览量倒序
     */
    List<ItemVO> selectHotItems(@Param("limit") int limit);

    /**
     * 最新上架物品
     */
    List<ItemVO> selectLatestItems(@Param("limit") int limit);

    /**
     * 浏览量 +1（数据库原子操作，避免并发覆盖）
     */
    int increaseViewCount(@Param("id") Long id);

    /**
     * 上架/下架：仅当当前状态为 expectStatus 时才更新，返回影响行数用于并发控制
     */
    int updateStatus(@Param("id") Long id, @Param("status") int status,
                     @Param("expectStatus") int expectStatus);

    /**
     * 清理超过指定天数的已下架物品（逻辑删除）
     */
    int cleanOfflineItems(@Param("days") int days);
}
