package com.campus.trade.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * 空库自动初始化。
 *
 * <p>场景：部署到云数据库（Render + TiDB Serverless、阿里云 RDS 等）时，
 * 用户往往只有一个空库，没有 mysql 客户端可用，手工导入 SQL 很麻烦。
 * 这里在应用启动时检测核心表是否存在：不存在才执行 classpath:db/init-data.sql。</p>
 *
 * <p>脚本已剔除 DROP TABLE 语句，因此即便重复触发也不会清掉已有数据；
 * 通过 app.init-schema 开关可关闭（默认开启）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.init-schema", havingValue = "true", matchIfMissing = true)
public class SchemaInitializer implements ApplicationRunner {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            Integer exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables "
                            + "WHERE table_schema = DATABASE() AND table_name = 'item'",
                    Integer.class);
            if (exists != null && exists > 0) {
                log.info("检测到数据表已存在，跳过自动初始化");
                return;
            }
            log.info("检测到空库，开始初始化表结构与演示数据...");
            long start = System.currentTimeMillis();
            try (Connection conn = dataSource.getConnection()) {
                ScriptUtils.executeSqlScript(conn, new ClassPathResource("db/init-data.sql"));
            }
            log.info("数据库初始化完成，耗时 {} ms", System.currentTimeMillis() - start);
        } catch (Exception e) {
            // 初始化失败不阻断启动：应用仍可访问，便于登录后台排查权限或网络问题
            log.error("数据库自动初始化失败，请手动导入 sql/campus_trade.sql：{}", e.getMessage(), e);
        }
    }
}
