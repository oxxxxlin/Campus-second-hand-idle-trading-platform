package com.campus.trade.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * Spring MVC 配置（第3章）
 *
 * <p>把本地上传目录映射为可访问的静态资源路径，页面通过
 * {@code /uploads/xxx.jpg} 即可回显用户上传的图片。</p>
 */
@Slf4j
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AppProperties appProperties;

    public WebMvcConfig(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String path = appProperties.getUploadPath();
        if (!path.endsWith("/") && !path.endsWith("\\")) {
            path = path + "/";
        }
        File dir = new File(path);
        if (!dir.exists() && dir.mkdirs()) {
            log.info("创建上传目录成功：{}", dir.getAbsolutePath());
        }
        String location = "file:" + dir.getAbsolutePath() + File.separator;
        log.info("上传资源映射：{}/** -> {}", appProperties.getUploadUrlPrefix(), location);

        registry.addResourceHandler(appProperties.getUploadUrlPrefix() + "**")
                .addResourceLocations(location);

        // 默认静态资源
        registry.addResourceHandler("/css/**", "/js/**", "/images/**")
                .addResourceLocations("classpath:/static/css/", "classpath:/static/js/",
                        "classpath:/static/images/");
    }
}
