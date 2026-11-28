package com.campus.trade.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 物品发布 / 编辑表单
 */
@Data
public class ItemFormDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 编辑时携带 */
    private Long id;

    @NotNull(message = "请选择物品分类")
    private Long categoryId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 50, message = "标题最多 50 个字符")
    private String title;

    @NotBlank(message = "请填写物品描述")
    @Size(max = 800, message = "描述最多 800 个字符")
    private String description;

    @NotNull(message = "请填写价格")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    private BigDecimal price;

    private BigDecimal originalPrice;

    @NotBlank(message = "请选择成色")
    private String conditionLevel;

    @NotBlank(message = "请填写交易地点")
    @Size(max = 60, message = "交易地点最多 60 个字符")
    private String tradePlace;
}
