package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 物品留言实体
 *
 * <p>parentId 为 null 表示对物品的留言；不为 null 表示对某条留言的回复。</p>
 */
@Data
@TableName("item_message")
public class ItemMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long itemId;

    /** 留言人 ID */
    private Long userId;

    /** 回复的目标留言 ID，null 表示直接留言 */
    private Long parentId;

    /** 留言内容 */
    private String content;

    private LocalDateTime createTime;

    @TableLogic
    private Integer deleted;
}
