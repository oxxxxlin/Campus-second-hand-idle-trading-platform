package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 物品分类实体
 *
 * <p>分类数据变化频率低、访问频率高，适合放入 Redis 缓存（第6章）。</p>
 */
@Data
@TableName("category")
public class Category implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 分类名称，如 教材书籍 / 数码电子 */
    private String name;

    /** 图标（emoji 或图标类名），用于首页分类导航 */
    private String icon;

    /** 排序号，越小越靠前 */
    private Integer sort;

    /** 状态：1 启用，0 停用 */
    private Integer status;

    private LocalDateTime createTime;

    /** 该分类下在售物品数量（非数据库字段，查询时统计填充） */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer itemCount;
}
