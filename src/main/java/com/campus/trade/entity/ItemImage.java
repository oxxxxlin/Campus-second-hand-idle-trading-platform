package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 物品图片实体（一物多图，第5章 一对多关联）
 */
@Data
@TableName("item_image")
public class ItemImage implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long itemId;

    /** 图片访问路径 */
    private String url;

    /** 展示顺序 */
    private Integer sort;

    private LocalDateTime createTime;
}
