package com.campus.trade.common;

/**
 * 统一状态码枚举
 */
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    FAIL(500, "操作失败"),
    PARAM_ERROR(400, "参数校验失败"),
    UNAUTHORIZED(401, "请先登录"),
    FORBIDDEN(403, "没有权限访问该资源"),
    NOT_FOUND(404, "资源不存在"),

    USER_NOT_EXIST(1001, "用户不存在"),
    USER_PASSWORD_ERROR(1002, "用户名或密码错误"),
    USER_DISABLED(1003, "账号已被禁用，请联系管理员"),
    USERNAME_EXIST(1004, "用户名已被占用"),

    ITEM_NOT_EXIST(2001, "物品不存在或已被删除"),
    ITEM_NOT_ON_SALE(2002, "该物品已下架或已售出"),
    ITEM_NOT_OWNER(2003, "只能操作自己发布的物品"),

    ORDER_NOT_EXIST(3001, "订单不存在"),
    ORDER_STATUS_ERROR(3002, "订单状态不允许该操作"),
    ORDER_REPEAT_SUBMIT(3003, "请勿重复提交订单"),

    UPLOAD_ERROR(4001, "文件上传失败");

    private final Integer code;
    private final String message;

    ResultCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    public Integer getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
