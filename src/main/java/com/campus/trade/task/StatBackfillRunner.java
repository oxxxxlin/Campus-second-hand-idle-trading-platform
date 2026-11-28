package com.campus.trade.task;

import com.campus.trade.service.StatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 启动时补齐最近 7 天的日统计数据
 *
 * <p>仅用于演示环境：让学生第一次启动项目就能在后台看板看到完整趋势图；
 * 正式环境可将 {@code app.stat.backfill} 置为 false 关闭。</p>
 */
@Slf4j
@Component
public class StatBackfillRunner implements ApplicationRunner {

    private static final int BACKFILL_DAYS = 7;

    private final StatService statService;

    public StatBackfillRunner(StatService statService) {
        this.statService = statService;
    }

    @Override
    public void run(ApplicationArguments args) {
        int success = 0;
        for (int i = BACKFILL_DAYS; i >= 1; i--) {
            try {
                statService.generateDailyStat(LocalDate.now().minusDays(i));
                success++;
            } catch (Exception e) {
                log.warn("补齐 {} 统计数据失败：{}", LocalDate.now().minusDays(i), e.getMessage());
            }
        }
        log.info("历史统计数据补齐完成，共 {} 天", success);
    }
}
