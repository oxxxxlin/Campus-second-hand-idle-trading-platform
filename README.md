# 校园二手闲置交易平台 · campus-trade

> 《Spring Boot 企业级项目开发》期末综合大作业 · **选题一** · 完成档位：**高阶级**（基础级 + 进阶级 + 高阶级考点全部落地）

面向校内用户的二手闲置交易系统：**发布 → 审核 → 检索 → 留言咨询 → 下单 → 支付（模拟）→ 完成/取消**，全流程闭环。
前台用户端与后台管理端分离，**全部页面使用 Thymeleaf 服务端渲染**（未使用 Vue / React 替代模板引擎考点）。

![首页](docs/screenshots/01-home.png)

---

## 一、技术栈与考点映射

| 层次 | 选型 | 章节 | 关键落地 |
| --- | --- | --- | --- |
| 核心框架 | Spring Boot 2.7.18（JDK 8 / 11 / 17 均可） | 1、2 | yml 多环境 `dev/test/prod`、`@ConfigurationProperties` 绑定 |
| Web | Spring MVC | 3 | 参数绑定、`@Valid` 校验、多文件上传、`@ControllerAdvice` 全局异常 |
| 模板引擎 | Thymeleaf | 4 | 24 个页面、`th:fragment` 片段复用、`th:field` 表单回显、`#temporals` |
| 持久层 | MyBatis-Plus 3.5.3.1 | 5 | BaseMapper 单表 CRUD、XML 多表关联、动态 SQL、分页插件、逻辑删除 |
| 数据库 | MySQL 8.0 | 5 | 7 张表 + 索引 + 字段注释 + 测试数据（每表 ≥ 5 条） |
| 缓存 | Redis | 6 | 分类/热门/详情 Cache Aside、**穿透/击穿/雪崩三防**、异常降级、变更清缓存 |
| 安全 | Spring Security | 7 | 三级角色、BCrypt、URL 级 + `@PreAuthorize` 方法级双重校验、自定义登录页 |
| 消息 | RabbitMQ | 8 | TTL + 死信延迟队列，实现下单 30 分钟未支付自动取消（可开关） |
| 任务/邮件 | Spring Task + JavaMailSender | 9 | 3 个定时任务、`@Async` 线程池异步发信 |
| 部署 | Linux + systemd + Nginx | 10 | jar + systemd 开机自启、Nginx 反向代理与静态资源缓存、日志按天切割 |

---

## 二、快速开始

### 方式一：Docker 拉起中间件（推荐）

```bash
# MySQL(3306) + Redis(6379) + RabbitMQ(5672/15672)
docker compose up -d

# 导入建表与测试数据
mysql -h127.0.0.1 -uroot -p123456 < sql/campus_trade.sql

# 启动应用
mvn spring-boot:run
```

### 方式二：已有本地环境

```bash
mysql -u root -p < sql/campus_trade.sql          # 建库建表 + 测试数据
# 修改 src/main/resources/application-dev.yml 中的数据库账号密码
# Redis 可选：未启动时程序自动降级查库，不影响功能
mvn spring-boot:run
```

打包部署：

```bash
mvn clean package -DskipTests
java -jar target/campus-trade.jar --spring.profiles.active=prod
```

访问 <http://localhost:8080>（或经 Nginx `http://localhost`）

### 测试账号（密码均为 `123456`）

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| `admin` | 超级管理员 | 登录后进入后台数据看板 |
| `seller01` | 认证卖家 | 有在售物品与成交记录 |
| `user01` / `user02` / `user03` | 普通用户 | 可下单、留言、发布 |
| `user04` | 普通用户（已禁用） | 演示禁用账号无法登录 |

> 首次启动时 `DemoAccountInitializer` 会校验演示账号密码，不一致则重置为 `123456`，避免导入脚本后登录不上。

---

## 三、功能清单

**前台（用户端）**

* 首页：分类导航（带在售数量）、平台数据、热门闲置、最新上架
* 检索：关键词模糊搜索、分类筛选、价格区间、四种排序、分页
* 详情：多图画廊、成色/交易地点/卖家信息、实时浏览量、两级留言与回复、收藏
* 发布：分类、标题、描述、价格、原价、成色、交易地点、多图上传（首图自动做封面）、违规词拦截
* 我的发布：状态徽标、编辑（重新进审核）、下架、重新上架、删除
* 我的订单：我买到的 / 我卖出的、状态筛选、模拟支付、取消、确认收货
* 个人中心：资料修改、密码修改、头像上传、四项统计、最近浏览
* 我的收藏 / 最近浏览：数据存 Redis，不建表

**后台（管理端）**

* 数据看板：注册用户 / 在售物品 / 累计订单 / 成交额 + ECharts 趋势图与分类占比 + 日统计表
* 物品审核：通过 / 驳回（驳回原因邮件通知卖家）
* 全部物品：多条件筛选、违规下架
* 分类管理：增删改、启停用、有物品时禁止删除
* 订单管理：全平台查询、状态筛选
* 用户管理：查询、启用禁用、重置密码、角色调整

<table>
<tr>
<td><img src="docs/screenshots/02-list.png" alt="列表"></td>
<td><img src="docs/screenshots/03-detail.png" alt="详情"></td>
</tr>
<tr>
<td><img src="docs/screenshots/04-admin-dashboard.png" alt="后台看板"></td>
<td><img src="docs/screenshots/06-user-center.png" alt="个人中心"></td>
</tr>
</table>

---

## 四、关键设计

### 4.1 下单幂等 + 防超卖 + 超时取消

```text
GET  /order/confirm/{itemId}  →  Redis 生成一次性 token（10 分钟）
POST /order/create            →  token 0→1 原子校验（重复提交直接拒绝）
                              →  UPDATE item SET status=3 WHERE id=? AND status=1
                                 （影响行数=0 说明已被抢走，提示「手慢了」）
                              →  INSERT orders（order_no 唯一索引兜底）
                              →  RabbitMQ 延迟消息（30 分钟 TTL + 死信）
消费者 / 定时任务              →  仍未支付则取消订单并恢复物品为在售
```

MQ 关闭时由 `@Scheduled` 每 5 分钟兜底扫描，形成「实时消息 + 定时兜底」双保险。

### 4.2 缓存三防（高阶级考点）

| 问题 | 做法 |
| --- | --- |
| 穿透 | 查不到的 id 写入 `__NULL__` 标记，TTL 60s，重复请求不再打库 |
| 击穿 | `SETNX` 互斥锁（5s），仅一个线程回源，其余等待 50ms 后重读缓存 |
| 雪崩 | TTL 叠加 0~60s 随机抖动，打散过期时间 |

浏览量不参与缓存一致性：数据库原子自增 + Redis 计数器，页面读计数器，数字实时。

### 4.3 权限三层防护

1. **URL 级**：`SecurityConfig` 白名单 + `/admin/**` 仅 `ROLE_ADMIN`；
2. **方法级**：后台 5 个 Controller 类级 `@PreAuthorize("hasRole('ADMIN')")`；
3. **数据级**：Service 校验属主（编辑/下架/取消订单都判断 `userId`），防水平越权。

---

## 五、目录结构

```
campus-trade/
├── pom.xml
├── docker-compose.yml                 本地中间件（MySQL / Redis / RabbitMQ）
├── sql/campus_trade.sql               建库建表 + 索引 + 测试数据（7 张表）
├── deploy/
│   ├── nginx.conf                     反向代理 + 静态资源 + 上传目录直读
│   ├── campus-trade.service           systemd 开机自启单元
│   └── deploy.sh                      一键打包上传重启脚本
├── docs/
│   ├── 开发文档.md                     需求分析 / E-R / 表结构 / 系统设计 / 测试 / 分工 / 答辩
│   ├── Linux部署说明.md                环境安装 / systemd / Nginx / 运维 / 排错
│   ├── 答辩PPT.pptx                   8 页答辩用
│   └── screenshots/                   系统运行截图
└── src/main/
    ├── java/com/campus/trade/         67 个类 / 约 5300 行
    │   ├── common/                    统一返回、分页、异常、常量
    │   ├── config/                    Security、MyBatis-Plus、Redis、MVC、异步、MQ
    │   ├── controller/ + controller/admin/
    │   ├── service/ mapper/ entity/ dto/ vo/
    │   └── task/ listener/ util/ security/
    └── resources/
        ├── templates/                 24 个页面 + 3 个 fragment
        ├── static/                    app.css / app.js / 演示图片
        ├── mapper/*.xml               6 个 XML（多表关联、动态 SQL）
        └── application*.yml           dev / test / prod 三套环境
```

---

## 六、本地验证记录

提交前已在 Ubuntu 22.04 + JDK 20 + MariaDB 10.6（兼容 MySQL 8 语法）+ Redis 7 + RabbitMQ 3.12 + Nginx 1.24 上完整跑通：

| 验证项 | 结果 |
| --- | --- |
| `mvn clean package` | 通过，产出 43 MB 可执行 jar |
| 注册 / 登录 / 改资料 / 改密码 / 头像上传 | 通过（旧密码失效、头像落盘回显） |
| 发布多图 + 违规词拦截 + 后台审核 + 邮件日志 | 通过 |
| 关键词 / 分类 / 价格区间 / 排序 / 分页 | 通过 |
| 留言与两级回复、收藏、最近浏览 | 通过（Redis List / Set 验证） |
| 下单幂等（重复 token 拒绝）、支付、取消、完成 | 通过 |
| RabbitMQ 延迟队列自动取消 + 库存恢复 | 通过（延迟 8s 实测，订单转「已取消」、物品回到在售） |
| 缓存穿透（空值标记）、浏览量计数器 | 通过 |
| 普通用户访问后台 | 403；管理员正常 |
| Nginx 反代 + 静态资源 + 上传文件 | 通过（`/`、`/css/app.css`、`/uploads/**`） |

---

## 七、文档索引

* 需求分析、数据库设计、系统设计、测试用例、组员分工、答辩要点 → [`docs/开发文档.md`](docs/开发文档.md)
* Linux + Nginx 部署、systemd、备份、排错 → [`docs/Linux部署说明.md`](docs/Linux部署说明.md)
* 现场答辩（8 页） → [`docs/答辩PPT.pptx`](docs/答辩PPT.pptx)

---

## 八、常见问题

| 问题 | 处理 |
| --- | --- |
| 启动报数据库连接失败 | 检查 `application-dev.yml` 的账号密码，确认已导入 `sql/campus_trade.sql` |
| Redis 未安装能否运行 | 能，缓存异常自动降级查库（日志 warn），只是首页每次查库 |
| 图片上传后不显示 | 确认项目运行目录下已生成 `uploads/`，静态映射见 `WebMvcConfig` |
| 想演示 RabbitMQ | `app.mq.enabled` 改为 `true` 并启动 RabbitMQ，见部署文档 |
| 登录后进不了后台 | 只有 `role=ADMIN` 可访问 `/admin/**`，其余 403 |
| 端口 8080 被占用 | `--server.port=8081` 启动，同时改 Nginx `proxy_pass` |
