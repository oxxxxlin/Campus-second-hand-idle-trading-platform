package com.campus.trade.config;

import com.campus.trade.common.Constants;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 全局页面数据拦截器（第3章）
 *
 * <p>给所有 Thymeleaf 页面注入平台名称与当前登录用户，
 * 页面头部导航、页脚无需每个 Controller 重复塞数据。</p>
 */
@Component
public class GlobalWebConfig implements WebMvcConfigurer {

    private final AppProperties appProperties;

    public GlobalWebConfig(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void postHandle(HttpServletRequest request, HttpServletResponse response,
                                   Object handler, ModelAndView modelAndView) {
                if (modelAndView == null) {
                    return;
                }
                String viewName = modelAndView.getViewName();
                if (viewName != null && viewName.startsWith("redirect:")) {
                    return;
                }
                modelAndView.addObject("platformName", appProperties.getPlatformName());
                modelAndView.addObject("sessionUser",
                        request.getSession().getAttribute(Constants.SESSION_USER));
            }
        }).addPathPatterns("/**")
          .excludePathPatterns("/css/**", "/js/**", "/images/**", "/uploads/**");
    }
}
