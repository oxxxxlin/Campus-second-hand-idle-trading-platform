package com.campus.trade.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 留言视图对象
 *
 * <p>留言与回复以一级列表 + 子列表结构返回，页面用两层循环渲染。</p>
 */
@Data
public class MessageVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long parentId;
    private String content;
    private LocalDateTime createTime;

    private Long userId;
    private String nickname;
    private String avatar;

    /** 是否为卖家本人发言，页面加「卖家」标识 */
    private Boolean seller;

    /** 回复列表 */
    private List<MessageVO> replies = new ArrayList<>();
}
