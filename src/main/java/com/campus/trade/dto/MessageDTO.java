package com.campus.trade.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 留言 / 回复表单
 */
@Data
public class MessageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "物品 ID 不能为空")
    private Long itemId;

    /** 回复的留言 ID，为空表示直接留言 */
    private Long parentId;

    @NotBlank(message = "留言内容不能为空")
    @Size(max = 300, message = "留言最多 300 个字符")
    private String content;
}
