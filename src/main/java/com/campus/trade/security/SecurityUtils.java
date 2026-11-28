package com.campus.trade.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 登录信息工具类
 *
 * <p>统一从 SecurityContext 中读取当前登录用户名与角色，
 * 避免各 Controller 重复写 SecurityContextHolder 的取值代码。</p>
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * 当前登录用户名，未登录返回 null
     */
    public static String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return authentication.getName();
    }

    /**
     * 是否已登录
     */
    public static boolean isLogin() {
        return currentUsername() != null;
    }

    /**
     * 是否拥有指定角色（传入不带前缀的角色名，如 ADMIN）
     */
    public static boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (("ROLE_" + role).equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 当前登录用户名，未登录抛出异常（供必须登录的业务方法使用）
     */
    public static String requireUsername() {
        String username = currentUsername();
        if (username == null) {
            throw new com.campus.trade.common.BusinessException(
                    com.campus.trade.common.ResultCode.UNAUTHORIZED);
        }
        return username;
    }
}
