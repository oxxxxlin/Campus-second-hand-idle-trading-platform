package com.campus.trade.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;

/**
 * 下单表单
 */
@Data
public class OrderCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "物品 ID 不能为空")
    private Long itemId;

    /** 幂等令牌：由确认页生成，服务端校验并立即作废，防止重复下单 */
    private String token;

    @Size(max = 100, message = "备注最多 100 个字符")
    private String remark;
}
