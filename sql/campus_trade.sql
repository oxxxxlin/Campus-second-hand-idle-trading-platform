-- =====================================================================
--  校园二手闲置交易平台（选题一）数据库初始化脚本
--  数据库：MySQL 8.0    字符集：utf8mb4    引擎：InnoDB
--  执行方式：mysql -u root -p < campus_trade.sql
--  包含：建库建表、索引、字段注释、测试数据（每表 >= 5 条）
--  演示账号（密码均为 123456，BCrypt 密文存储）：
--      admin    / 123456   管理员
--      seller01 / 123456   认证卖家
--      user01   / 123456   普通用户
--      user02   / 123456   普通用户
--      user03   / 123456   普通用户
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `campus_trade`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `campus_trade`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `daily_stat`;
DROP TABLE IF EXISTS `orders`;
DROP TABLE IF EXISTS `item_message`;
DROP TABLE IF EXISTS `item_image`;
DROP TABLE IF EXISTS `item`;
DROP TABLE IF EXISTS `category`;
DROP TABLE IF EXISTS `user`;

-- ---------------------------------------------------------------------
-- 1. 用户表
-- ---------------------------------------------------------------------
CREATE TABLE `user`
(
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`     VARCHAR(32)  NOT NULL COMMENT '登录账号',
    `password`     VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密密码',
    `nickname`     VARCHAR(32)  NOT NULL COMMENT '昵称',
    `phone`        VARCHAR(20)           DEFAULT NULL COMMENT '手机号',
    `email`        VARCHAR(64)           DEFAULT NULL COMMENT '邮箱（接收留言/审核通知）',
    `avatar`       VARCHAR(255)          DEFAULT NULL COMMENT '头像地址',
    `role`         VARCHAR(16)  NOT NULL DEFAULT 'USER' COMMENT '角色：USER 普通用户 / SELLER 认证卖家 / ADMIN 管理员',
    `status`       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1 正常 / 0 禁用',
    `sold_count`   INT          NOT NULL DEFAULT 0 COMMENT '累计完成交易笔数',
    `credit_score` INT          NOT NULL DEFAULT 100 COMMENT '信用分，违规下架扣分',
    `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_role` (`role`),
    KEY `idx_status` (`status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

-- ---------------------------------------------------------------------
-- 2. 物品分类表
-- ---------------------------------------------------------------------
CREATE TABLE `category`
(
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`        VARCHAR(32) NOT NULL COMMENT '分类名称',
    `icon`        VARCHAR(16)          DEFAULT '📦' COMMENT '图标（emoji）',
    `sort`        INT         NOT NULL DEFAULT 0 COMMENT '排序号，越小越靠前',
    `status`      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态：1 启用 / 0 停用',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='物品分类表';

-- ---------------------------------------------------------------------
-- 3. 闲置物品表
-- ---------------------------------------------------------------------
CREATE TABLE `item`
(
    `id`              BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`         BIGINT         NOT NULL COMMENT '发布者 ID',
    `category_id`     BIGINT         NOT NULL COMMENT '分类 ID',
    `title`           VARCHAR(64)    NOT NULL COMMENT '标题',
    `description`     VARCHAR(1000)  NOT NULL COMMENT '详细描述',
    `price`           DECIMAL(10, 2) NOT NULL COMMENT '出售价格',
    `original_price`  DECIMAL(10, 2)          DEFAULT NULL COMMENT '原价',
    `cover_img`       VARCHAR(255)            DEFAULT NULL COMMENT '封面图',
    `condition_level` VARCHAR(20)             DEFAULT NULL COMMENT '成色',
    `trade_place`     VARCHAR(64)             DEFAULT NULL COMMENT '交易地点',
    `status`          TINYINT        NOT NULL DEFAULT 0 COMMENT '状态：0 待审核 / 1 在售 / 2 已下架 / 3 已售出 / 4 审核不通过',
    `view_count`      INT            NOT NULL DEFAULT 0 COMMENT '浏览量',
    `audit_remark`    VARCHAR(255)            DEFAULT NULL COMMENT '审核意见/下架原因',
    `create_time`     DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
    `update_time`     DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`         TINYINT        NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    KEY `idx_user` (`user_id`),
    KEY `idx_category` (`category_id`),
    KEY `idx_status_category` (`status`, `category_id`),
    KEY `idx_price` (`price`),
    KEY `idx_create_time` (`create_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='闲置物品表';

-- ---------------------------------------------------------------------
-- 4. 物品图片表（一物多图）
-- ---------------------------------------------------------------------
CREATE TABLE `item_image`
(
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `item_id`     BIGINT       NOT NULL COMMENT '物品 ID',
    `url`         VARCHAR(255) NOT NULL COMMENT '图片地址',
    `sort`        INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (`id`),
    KEY `idx_item` (`item_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='物品图片表';

-- ---------------------------------------------------------------------
-- 5. 物品留言表
-- ---------------------------------------------------------------------
CREATE TABLE `item_message`
(
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `item_id`     BIGINT       NOT NULL COMMENT '物品 ID',
    `user_id`     BIGINT       NOT NULL COMMENT '留言人 ID',
    `parent_id`   BIGINT                DEFAULT NULL COMMENT '回复的目标留言 ID，NULL 表示直接留言',
    `content`     VARCHAR(300) NOT NULL COMMENT '留言内容',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '留言时间',
    `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    KEY `idx_item` (`item_id`),
    KEY `idx_user` (`user_id`),
    KEY `idx_parent` (`parent_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='物品留言表';

-- ---------------------------------------------------------------------
-- 6. 订单表
-- ---------------------------------------------------------------------
CREATE TABLE `orders`
(
    `id`            BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    `order_no`      VARCHAR(32)    NOT NULL COMMENT '业务订单号（唯一，幂等控制）',
    `item_id`       BIGINT         NOT NULL COMMENT '物品 ID',
    `buyer_id`      BIGINT         NOT NULL COMMENT '买家 ID',
    `seller_id`     BIGINT         NOT NULL COMMENT '卖家 ID',
    `amount`        DECIMAL(10, 2) NOT NULL COMMENT '成交金额',
    `status`        TINYINT        NOT NULL DEFAULT 0 COMMENT '状态：0 待支付 / 1 待交付 / 2 已完成 / 3 已取消',
    `pay_time`      DATETIME                DEFAULT NULL COMMENT '支付时间',
    `finish_time`   DATETIME                DEFAULT NULL COMMENT '交易完成时间',
    `cancel_reason` VARCHAR(100)            DEFAULT NULL COMMENT '取消原因',
    `remark`        VARCHAR(100)            DEFAULT NULL COMMENT '买家备注',
    `create_time`   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    `update_time`   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_buyer` (`buyer_id`),
    KEY `idx_seller` (`seller_id`),
    KEY `idx_item` (`item_id`),
    KEY `idx_status` (`status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='订单表';

-- ---------------------------------------------------------------------
-- 7. 平台日统计表
-- ---------------------------------------------------------------------
CREATE TABLE `daily_stat`
(
    `id`             BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    `stat_date`      DATE           NOT NULL COMMENT '统计日期',
    `new_user_count` INT            NOT NULL DEFAULT 0 COMMENT '新增用户数',
    `new_item_count` INT            NOT NULL DEFAULT 0 COMMENT '新增物品数',
    `order_count`    INT            NOT NULL DEFAULT 0 COMMENT '订单数（不含已取消）',
    `trade_amount`   DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '成交金额',
    `create_time`    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_stat_date` (`stat_date`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='平台日交易统计表';

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
--  初始化测试数据
-- =====================================================================

-- 用户（密码均为 123456 的 BCrypt 密文）
INSERT INTO `user` (`id`, `username`, `password`, `nickname`, `phone`, `email`, `avatar`, `role`, `status`,
                    `sold_count`, `credit_score`, `create_time`)
VALUES (1, 'admin', '$2a$10$MXPEDoK0cINnt9W3YVLd6eXHN4svhrmaYQ48gbzSLkaqcSM7vD1YC', '平台管理员', '13800000000',
        'admin@campus.edu.cn', '/images/avatar/admin.svg', 'ADMIN', 1, 0, 100, DATE_SUB(NOW(), INTERVAL 60 DAY)),
       (2, 'seller01', '$2a$10$MXPEDoK0cINnt9W3YVLd6eXHN4svhrmaYQ48gbzSLkaqcSM7vD1YC', '爱整理的学长', '13800000001',
        'seller01@campus.edu.cn', '/images/avatar/seller.svg', 'SELLER', 1, 8, 100, DATE_SUB(NOW(), INTERVAL 45 DAY)),
       (3, 'user01', '$2a$10$MXPEDoK0cINnt9W3YVLd6eXHN4svhrmaYQ48gbzSLkaqcSM7vD1YC', '大一新生小林', '13800000002',
        'user01@campus.edu.cn', '/images/avatar/user1.svg', 'USER', 1, 1, 100, DATE_SUB(NOW(), INTERVAL 20 DAY)),
       (4, 'user02', '$2a$10$MXPEDoK0cINnt9W3YVLd6eXHN4svhrmaYQ48gbzSLkaqcSM7vD1YC', '计科阿杰', '13800000003',
        'user02@campus.edu.cn', '/images/avatar/user2.svg', 'USER', 1, 0, 95, DATE_SUB(NOW(), INTERVAL 10 DAY)),
       (5, 'user03', '$2a$10$MXPEDoK0cINnt9W3YVLd6eXHN4svhrmaYQ48gbzSLkaqcSM7vD1YC', '考研二战阿May', '13800000004',
        'user03@campus.edu.cn', '/images/avatar/user3.svg', 'USER', 1, 0, 100, DATE_SUB(NOW(), INTERVAL 3 DAY)),
       (6, 'user04', '$2a$10$MXPEDoK0cINnt9W3YVLd6eXHN4svhrmaYQ48gbzSLkaqcSM7vD1YC', '被禁言的阿强', '13800000005',
        'user04@campus.edu.cn', '/images/avatar/user1.svg', 'USER', 0, 0, 60, DATE_SUB(NOW(), INTERVAL 30 DAY));

-- 分类
INSERT INTO `category` (`id`, `name`, `icon`, `sort`, `status`)
VALUES (1, '教材书籍', '📚', 1, 1),
       (2, '数码电子', '💻', 2, 1),
       (3, '生活用品', '🧺', 3, 1),
       (4, '运动户外', '🏀', 4, 1),
       (5, '服饰美妆', '👕', 5, 1),
       (6, '代步工具', '🚲', 6, 1),
       (7, '其他闲置', '📦', 7, 1);

-- 物品
INSERT INTO `item` (`id`, `user_id`, `category_id`, `title`, `description`, `price`, `original_price`, `cover_img`,
                    `condition_level`, `trade_place`, `status`, `view_count`, `audit_remark`, `create_time`)
VALUES (1, 2, 1, '《数据结构与算法分析》C语言版 第二版', '课本九成新，仅前三章有少量铅笔笔记，无缺页。考研复习用过，配套习题答案可一起送。',
        18.00, 45.00, '/images/demo/book1.svg', '轻微使用痕迹', '图书馆一楼大厅', 1, 236, NULL, DATE_SUB(NOW(), INTERVAL 5 DAY)),
       (2, 2, 2, 'ThinkPad E14 笔记本 16G+512G', '大二买的办公本，跑 IDEA 和虚拟机都很流畅。因换了新电脑出手，电池健康度 89%，送原装电源和包。',
        2380.00, 4999.00, '/images/demo/laptop.svg', '轻微使用痕迹', '三食堂门口', 1, 512, NULL, DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (3, 3, 2, 'AirPods 2 代 无线耳机', '自用一年，左右耳声音正常，充电盒有轻微划痕，已用酒精棉片清洁消毒。',
        260.00, 999.00, '/images/demo/earphone.svg', '明显使用痕迹', '6 号宿舍楼下', 3, 178, NULL, DATE_SUB(NOW(), INTERVAL 8 DAY)),
       (4, 4, 3, '宿舍小冰箱 42L 静音款', '用了两个学期，制冷正常，无噪音。毕业清仓，需要自提，可以帮忙搬到楼下。',
        180.00, 399.00, '/images/demo/fridge.svg', '轻微使用痕迹', '8 号宿舍楼下', 3, 96, NULL, DATE_SUB(NOW(), INTERVAL 10 DAY)),
       (5, 5, 1, '考研英语一 黄皮书真题 2010-2023', '全套真题，只做了 2019 年一套，其余全新。含解析册，字迹干净。',
        35.00, 128.00, '/images/demo/book2.svg', '几乎全新', '教学楼 B 座自习室', 3, 143, NULL, DATE_SUB(NOW(), INTERVAL 6 DAY)),
       (6, 2, 4, '捷安特 ATX 山地车 27 速', '骑了一年半，刚换过刹车皮和链条，车况良好，送车锁和打气筒。仅限校内自提。',
        560.00, 1680.00, '/images/demo/bike.svg', '轻微使用痕迹', '南门自行车棚', 1, 321, NULL, DATE_SUB(NOW(), INTERVAL 8 DAY)),
       (7, 3, 5, '优衣库 男士羽绒服 L 码 藏青色', '去年冬天买的，穿过五六次，无破损无污渍，已干洗。',
        120.00, 499.00, '/images/demo/cloth.svg', '几乎全新', '二食堂门口', 3, 64, NULL, DATE_SUB(NOW(), INTERVAL 5 DAY)),
       (8, 4, 3, '宜家 台灯 + 护眼灯泡', '宿舍书桌用，三档调光，灯泡是后配的护眼款。搬宿舍不方便带走。',
        45.00, 129.00, '/images/demo/lamp.svg', '轻微使用痕迹', '8 号宿舍楼下', 1, 38, NULL, DATE_SUB(NOW(), INTERVAL 3 DAY)),
       (9, 5, 1, '《计算机网络 自顶向下方法》第 7 版', '正版书，封皮有点折角，内页干净。网络技术专业必备教材。',
        28.00, 89.00, '/images/demo/book3.svg', '轻微使用痕迹', '图书馆三楼', 1, 87, NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
       (10, 3, 2, '罗技 M185 无线鼠标', '换了游戏鼠标后闲置，功能正常，含 USB 接收器。',
        30.00, 89.00, '/images/demo/mouse.svg', '明显使用痕迹', '6 号宿舍楼下', 1, 22, NULL, DATE_SUB(NOW(), INTERVAL 11 DAY)),
       (11, 4, 3, '闲置电热水壶（待审核）', '1.5L 容量，自动断电，宿舍可用。', 25.00, 79.00, '/images/demo/kettle.svg',
        '轻微使用痕迹', '8 号宿舍楼下', 0, 5, NULL, DATE_SUB(NOW(), INTERVAL 1 HOUR)),
       (12, 2, 2, '机械键盘 87 键 青轴（审核不通过）', '青轴声音较大，宿舍使用可能影响室友。', 150.00, 359.00,
        '/images/demo/keyboard.svg', '明显使用痕迹', '三食堂门口', 4, 12, '该类物品易引发宿舍矛盾投诉，暂不上架，建议改为静音红轴后重新提交',
        DATE_SUB(NOW(), INTERVAL 12 DAY)),
       (13, 2, 1, '《Java 编程思想》第 4 版（已售出）', '经典教材，已成交。', 40.00, 108.00, '/images/demo/book4.svg',
        '轻微使用痕迹', '图书馆一楼大厅', 3, 210, NULL, DATE_SUB(NOW(), INTERVAL 15 DAY)),
       (14, 3, 6, '二手电动车 48V（已下架）', '电池老化，续航约 20 公里。', 480.00, 2200.00, '/images/demo/scooter.svg',
        '明显使用痕迹', '南门', 2, 156, '应校园交通管理规定，电动车需登记备案后交易', DATE_SUB(NOW(), INTERVAL 40 DAY)),
       (15, 2, 2, 'iPad 第 9 代 64G 深空灰', '上网课和看 PDF 用，屏幕无划痕，附赠磁吸保护壳与钢化膜一张。',
        1450.00, 2499.00, '/images/demo/tablet.svg', '轻微使用痕迹', '图书馆二楼', 1, 402, NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),
       (16, 4, 4, '尤尼克斯 NF800 羽毛球拍 一对', '打了半年，拍框无磕碰，已重新穿线 24 磅，送拍套。',
        320.00, 680.00, '/images/demo/racket.svg', '轻微使用痕迹', '体育馆羽毛球场', 1, 88, NULL, DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (17, 5, 3, '桌面收纳盒三件套 白色', '买重复了，全新未拆封，可叠放，适合宿舍书桌。',
        15.00, 59.00, '/images/demo/storage.svg', '全新', '6 号宿舍楼下', 3, 41, NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
       (18, 2, 1, '《操作系统概念》第九版 恐龙书', '网络技术专业考研参考书，内页干净，仅书脊有轻微磨损。',
        22.00, 79.00, '/images/demo/book5.svg', '轻微使用痕迹', '图书馆一楼大厅', 1, 55, NULL, DATE_SUB(NOW(), INTERVAL 4 HOUR));

-- 物品图片（一物多图）
INSERT INTO `item_image` (`item_id`, `url`, `sort`)
VALUES (1, '/images/demo/book1.svg', 0),
       (1, '/images/demo/book2.svg', 1),
       (2, '/images/demo/laptop.svg', 0),
       (2, '/images/demo/mouse.svg', 1),
       (3, '/images/demo/earphone.svg', 0),
       (4, '/images/demo/fridge.svg', 0),
       (5, '/images/demo/book2.svg', 0),
       (5, '/images/demo/book3.svg', 1),
       (6, '/images/demo/bike.svg', 0),
       (7, '/images/demo/cloth.svg', 0),
       (8, '/images/demo/lamp.svg', 0),
       (9, '/images/demo/book3.svg', 0),
       (10, '/images/demo/mouse.svg', 0),
       (11, '/images/demo/kettle.svg', 0),
       (12, '/images/demo/keyboard.svg', 0),
       (13, '/images/demo/book4.svg', 0),
       (14, '/images/demo/scooter.svg', 0),
       (15, '/images/demo/tablet.svg', 0),
       (15, '/images/demo/laptop.svg', 1),
       (16, '/images/demo/racket.svg', 0),
       (17, '/images/demo/storage.svg', 0),
       (18, '/images/demo/book5.svg', 0);

-- 留言（含卖家回复）
INSERT INTO `item_message` (`id`, `item_id`, `user_id`, `parent_id`, `content`, `create_time`)
VALUES (1, 1, 3, NULL, '同学你好，这本书的习题答案也是纸质的吗？', DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (2, 1, 2, 1, '是的，答案册是纸质版，一起送，不影响使用。', DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (3, 1, 3, NULL, '好的，那我明天下午去图书馆找你，可以吗？', DATE_SUB(NOW(), INTERVAL 3 DAY)),
       (4, 2, 4, NULL, '这台机器能跑 Docker 吗？内存是板载还是可扩展？', DATE_SUB(NOW(), INTERVAL 3 DAY)),
       (5, 2, 2, 4, '可以跑，内存是板载 16G 不可扩展，日常开发够用。', DATE_SUB(NOW(), INTERVAL 3 DAY)),
       (6, 6, 5, NULL, '车子有没有被雨淋过？链条生锈吗？', DATE_SUB(NOW(), INTERVAL 2 DAY)),
       (7, 9, 3, NULL, '请问是第 7 版还是第 8 版？', DATE_SUB(NOW(), INTERVAL 1 DAY));

-- 订单（覆盖各状态，时间分散便于看板展示趋势）
INSERT INTO `orders` (`id`, `order_no`, `item_id`, `buyer_id`, `seller_id`, `amount`, `status`, `pay_time`,
                      `finish_time`, `cancel_reason`, `remark`, `create_time`)
VALUES (1, 'CT202611010001', 13, 3, 2, 40.00, 2, DATE_SUB(NOW(), INTERVAL 15 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY), NULL,
        '图书馆当面交易', DATE_SUB(NOW(), INTERVAL 15 DAY)),
       (2, 'CT202611080002', 4, 5, 4, 180.00, 2, DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY), NULL,
        '晚上 7 点后都在宿舍', DATE_SUB(NOW(), INTERVAL 8 DAY)),
       (3, 'CT202611100003', 3, 4, 3, 260.00, 1, DATE_SUB(NOW(), INTERVAL 6 DAY), NULL, NULL, '周末交易',
        DATE_SUB(NOW(), INTERVAL 6 DAY)),
       (4, 'CT202611120004', 5, 4, 5, 35.00, 1, DATE_SUB(NOW(), INTERVAL 4 DAY), NULL, NULL, '自习室交易',
        DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (5, 'CT202611130005', 7, 5, 3, 120.00, 2, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), NULL,
        '需要试穿一下', DATE_SUB(NOW(), INTERVAL 3 DAY)),
       (6, 'CT202611140006', 10, 5, 3, 30.00, 3, NULL, NULL, '买家临时不需要了', '晚上交易',
        DATE_SUB(NOW(), INTERVAL 2 DAY)),
       (7, 'CT202611150007', 8, 3, 4, 45.00, 3, NULL, NULL, '临时有事，双方协商取消', '希望今天能拿到', DATE_SUB(NOW(), INTERVAL 1 DAY)),
       (8, 'CT202611160008', 17, 4, 5, 15.00, 0, NULL, NULL, NULL, '明天中午图书馆', NOW());

-- 平台日统计（最近 7 天，模拟定时任务产出）
INSERT INTO `daily_stat` (`stat_date`, `new_user_count`, `new_item_count`, `order_count`, `trade_amount`)
VALUES (DATE_SUB(CURDATE(), INTERVAL 6 DAY), 3, 6, 4, 320.00),
       (DATE_SUB(CURDATE(), INTERVAL 5 DAY), 2, 5, 3, 265.00),
       (DATE_SUB(CURDATE(), INTERVAL 4 DAY), 4, 8, 6, 512.00),
       (DATE_SUB(CURDATE(), INTERVAL 3 DAY), 1, 4, 5, 430.00),
       (DATE_SUB(CURDATE(), INTERVAL 2 DAY), 5, 7, 7, 688.50),
       (DATE_SUB(CURDATE(), INTERVAL 1 DAY), 2, 3, 4, 356.00),
       (CURDATE(), 1, 2, 2, 63.00);

-- 验证
SELECT '用户' AS 表名, COUNT(*) AS 记录数 FROM `user`
UNION ALL SELECT '分类', COUNT(*) FROM `category`
UNION ALL SELECT '物品', COUNT(*) FROM `item`
UNION ALL SELECT '物品图片', COUNT(*) FROM `item_image`
UNION ALL SELECT '留言', COUNT(*) FROM `item_message`
UNION ALL SELECT '订单', COUNT(*) FROM `orders`
UNION ALL SELECT '日统计', COUNT(*) FROM `daily_stat`;
