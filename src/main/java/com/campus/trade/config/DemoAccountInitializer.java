package com.campus.trade.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.trade.entity.User;
import com.campus.trade.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 演示账号自检（部署辅助）
 *
 * <p>BCrypt 密文无法人工比对，为了防止手工修改 SQL 脚本导致演示账号登录不上，
 * 启动时校验演示账号密码是否仍为 123456，不一致则自动修复并打印日志。</p>
 */
@Slf4j
@Component
public class DemoAccountInitializer implements ApplicationRunner {

    private static final String DEFAULT_PASSWORD = "123456";
    private static final String[] DEMO_ACCOUNTS = {"admin", "seller01", "user01", "user02", "user03"};

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public DemoAccountInitializer(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            for (String username : DEMO_ACCOUNTS) {
                User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                        .eq(User::getUsername, username)
                        .last("limit 1"));
                if (user == null || user.getPassword() == null) {
                    continue;
                }
                if (!passwordEncoder.matches(DEFAULT_PASSWORD, user.getPassword())) {
                    User update = new User();
                    update.setId(user.getId());
                    update.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
                    userMapper.updateById(update);
                    log.warn("演示账号 {} 的密码已重置为 {}", username, DEFAULT_PASSWORD);
                }
            }
        } catch (Exception e) {
            // 数据库尚未初始化时不阻断应用启动，仅提示
            log.warn("演示账号自检跳过：{}", e.getMessage());
        }
    }
}
