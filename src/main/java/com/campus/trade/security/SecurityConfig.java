package com.campus.trade.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 安全配置（第7章）
 *
 * <ul>
 *   <li>两级角色：ROLE_USER 普通用户、ROLE_ADMIN 管理员；</li>
 *   <li>自定义登录页 /auth/login，登录请求由框架拦截处理；</li>
 *   <li>URL 级权限拦截 + {@code @PreAuthorize} 方法级权限双重校验；</li>
 *   <li>密码使用 BCrypt 加密存储，禁止明文。</li>
 * </ul>
 *
 * <p>说明：课程项目采用 Session + 表单登录，为简化前端交互关闭了 CSRF；
 * 若上线到公网，应开启 CSRF 并在表单中携带 _csrf 令牌。</p>
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    /** 无需登录即可访问的静态资源与公开页面 */
    private static final String[] WHITE_LIST = {
            "/", "/index", "/item/list", "/item/detail/**", "/category/**",
            "/auth/**", "/error", "/error/**", "/403",
            "/css/**", "/js/**", "/images/**", "/uploads/**", "/favicon.ico"
    };

    private final UserDetailsServiceImpl userDetailsService;
    private final LoginSuccessHandler loginSuccessHandler;

    public SecurityConfig(UserDetailsServiceImpl userDetailsService,
                          LoginSuccessHandler loginSuccessHandler) {
        this.userDetailsService = userDetailsService;
        this.loginSuccessHandler = loginSuccessHandler;
    }

    /**
     * 密码编码器：BCrypt 强哈希，自带随机盐
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 关闭 CSRF（前后端同源的表单登录，课程环境简化；生产建议开启）
                .csrf().disable()
                // 允许同源 iframe，便于后台图表页嵌入
                .headers().frameOptions().sameOrigin()
                .and()
                .authorizeRequests()
                .antMatchers(WHITE_LIST).permitAll()
                // 后台管理：仅管理员
                .antMatchers("/admin/**").hasRole("ADMIN")
                // 需要登录的业务操作
                .antMatchers("/user/**", "/item/publish", "/item/edit/**", "/item/offline/**",
                        "/item/delete/**", "/message/**", "/order/**").authenticated()
                .anyRequest().authenticated()
                .and()
                .formLogin()
                .loginPage("/auth/login")
                .loginProcessingUrl("/auth/doLogin")
                .usernameParameter("username")
                .passwordParameter("password")
                .successHandler(loginSuccessHandler)
                .failureUrl("/auth/login?error=true")
                .permitAll()
                .and()
                .logout()
                .logoutUrl("/auth/logout")
                .logoutSuccessUrl("/?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .and()
                .exceptionHandling()
                .accessDeniedPage("/error/403")
                .and()
                .userDetailsService(userDetailsService);
        return http.build();
    }
}
