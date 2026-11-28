package com.campus.trade.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;

import javax.servlet.http.HttpServletRequest;

/**
 * 全局异常处理器（第3章 / 进阶级工程化规范）
 *
 * <p>统一捕获业务异常、上传超限异常与未预期异常，渲染统一的错误页面，
 * 避免把异常堆栈直接暴露给用户，同时把完整堆栈写入日志便于排障。</p>
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常：属于可预期的规则校验失败，只需提示用户
     */
    @ExceptionHandler(BusinessException.class)
    public ModelAndView handleBusinessException(BusinessException e, HttpServletRequest request) {
        log.warn("业务异常 [{}] {} -> {}", e.getCode(), request.getRequestURI(), e.getMessage());
        return buildErrorView(e.getCode(), e.getMessage(), request);
    }

    /**
     * 上传文件超过大小限制
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView handleMaxUploadSize(MaxUploadSizeExceededException e, HttpServletRequest request) {
        log.warn("文件上传超限：{}", request.getRequestURI());
        return buildErrorView(400, "上传文件过大，单张图片不能超过 5MB", request);
    }

    /**
     * 404
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ModelAndView handleNotFound(NoHandlerFoundException e, HttpServletRequest request) {
        return buildErrorView(404, "页面不存在：" + request.getRequestURI(), request);
    }

    /**
     * 兜底异常：记录完整堆栈，页面只展示友好提示
     */
    @ExceptionHandler(Exception.class)
    public ModelAndView handleException(Exception e, HttpServletRequest request) {
        log.error("系统异常：{}", request.getRequestURI(), e);
        return buildErrorView(500, "系统开小差了，请稍后再试", request);
    }

    private ModelAndView buildErrorView(Integer code, String message, HttpServletRequest request) {
        ModelAndView mv = new ModelAndView("error/error");
        mv.addObject("code", code);
        mv.addObject("message", message);
        mv.addObject("path", request.getRequestURI());
        // 同时返回真实的 HTTP 状态码，便于前端与运维监控识别
        mv.setStatus(HttpStatus.valueOf(toHttpStatus(code)));
        return mv;
    }

    /**
     * 业务错误码（如 2001 物品不存在）不是 HTTP 状态码，统一归为 400
     */
    private int toHttpStatus(Integer code) {
        if (code == null) {
            return 500;
        }
        if (code == 401 || code == 403 || code == 404 || code == 400 || code == 500) {
            return code;
        }
        return 400;
    }
}
