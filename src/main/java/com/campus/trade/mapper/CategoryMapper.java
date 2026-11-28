package com.campus.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.trade.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 分类 Mapper
 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

    /**
     * 查询全部分类，并统计每个分类下「在售」物品数量
     */
    List<Category> selectWithItemCount();

    /**
     * 统计某分类下的物品总数（含各状态，用于删除前校验）
     */
    int countItemsByCategory(@Param("categoryId") Long categoryId);
}
