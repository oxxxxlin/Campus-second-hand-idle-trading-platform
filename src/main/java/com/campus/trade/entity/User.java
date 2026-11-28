package com.campus.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户表实体
 *
 * <p>对应表 {@code user}；role 取值 USER（普通用户）/ SELLER（认证卖家）/ ADMIN（管理员）。</p>
 */
@Data
@TableName("user")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录账号，唯一 */
    private String username;

    /** BCrypt 加密后的密码，不返回给前端 */
    @JsonIgnore
    private String password;

    /** 昵称 */
    private String nickname;

    /** 手机号 */
    private String phone;

    /** 邮箱，用于接收留言与审核通知 */
    private String email;

    /** 头像访问路径 */
    private String avatar;

    /** 角色：USER / SELLER / ADMIN */
    private String role;

    /** 状态：1 正常，0 禁用 */
    private Integer status;

    /** 累计完成交易笔数，达到阈值可申请认证卖家 */
    private Integer soldCount;

    /** 信用分，违规下架扣分 */
    private Integer creditScore;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** 逻辑删除标记 */
    @TableLogic
    private Integer deleted;
}
