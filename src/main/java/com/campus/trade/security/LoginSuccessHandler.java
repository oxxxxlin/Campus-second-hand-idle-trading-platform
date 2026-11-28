package com.campus.trade.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.common.Constants;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Collection;

/**
 * 登录成功处理器（第7章）
 *
 * <p>1. 按角色跳转不同首页：管理员进入后台，普通用户进入前台；
 * 2. 把当前登录用户写入 Session，供页面导航栏展示昵称与头像。</p>
 */
@Slf4j
@Component
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final UserMapper userMapper;

    public LoginSuccessHandler(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        String username = authentication.getName();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .last("limit 1"));
        if (user != null) {
            user.setPassword(null);
            HttpSession session = request.getSession(true);
            session.setAttribute(Constants.SESSION_USER, user);
            log.info("用户登录成功：{}（{}）", user.getUsername(), user.getRole());
        }

        boolean isAdmin = false;
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        for (GrantedAuthority authority : authorities) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                isAdmin = true;
                break;
            }
        }
        response.sendRedirect(request.getContextPath() + (isAdmin ? "/admin" : "/"));
    }
}
