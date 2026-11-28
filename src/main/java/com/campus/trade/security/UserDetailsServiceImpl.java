package com.campus.trade.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.common.Constants;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Spring Security 认证数据源（第7章）
 *
 * <p>从数据库读取账号信息，交给 Security 完成密码比对；
 * 密码在库中以 BCrypt 密文存储，比对过程由框架自动完成。</p>
 */
@Slf4j
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserMapper userMapper;

    public UserDetailsServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .last("limit 1"));
        if (user == null) {
            log.warn("登录失败，用户不存在：{}", username);
            throw new UsernameNotFoundException("用户名或密码错误");
        }
        boolean disabled = user.getStatus() != null && user.getStatus() == Constants.USER_DISABLED;
        String role = (user.getRole() == null || user.getRole().isEmpty())
                ? Constants.ROLE_USER : user.getRole();

        // roles("ADMIN") 会自动转换为 ROLE_ADMIN 权限
        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getUsername())
                .password(user.getPassword())
                .roles(role)
                .disabled(disabled)
                .build();
    }
}
