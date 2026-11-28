package com.campus.trade.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 错误页路由
 *
 * <p>Spring Security 的 accessDeniedPage 指向 /error/403，需要显式提供页面映射。</p>
 */
@Controller
public class ErrorPageController {

    @GetMapping("/error/403")
    public String forbidden() {
        return "error/403";
    }
}
