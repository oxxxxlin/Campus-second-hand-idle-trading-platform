package com.campus.trade.common;

/**
 * 业务异常
 *
 * <p>业务规则校验不通过时抛出，由 {@link GlobalExceptionHandler} 统一处理，
 * 避免在 Controller 中到处写 if-else 判断与重复的提示逻辑。</p>
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Integer code;

    public BusinessException(String message) {
        super(message);
        this.code = ResultCode.FAIL.getCode();
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public Integer getCode() {
        return code;
    }
}
