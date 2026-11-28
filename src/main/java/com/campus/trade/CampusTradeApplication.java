package com.campus.trade;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 校园二手闲置交易平台 启动类
 *
 * <p>课程：《Spring Boot 企业级项目开发》期末综合大作业 - 选题一</p>
 *
 * @author 项目组
 */
@SpringBootApplication
@MapperScan("com.campus.trade.mapper")
@EnableScheduling          // 开启定时任务（第9章）
@EnableAsync               // 开启异步任务（邮件发送不阻塞主流程）
@EnableTransactionManagement
public class CampusTradeApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusTradeApplication.class, args);
        System.out.println("\n  校园闲置集市启动成功  →  http://localhost:8080\n");
    }
}
