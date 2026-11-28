# 校园二手闲置交易平台 · Linux 部署说明

> 适用环境：CentOS 7/8、Ubuntu 20.04/22.04、openEuler 等主流发行版
> 部署架构：`浏览器 → Nginx(80) → Spring Boot(8080) → MySQL(3306) / Redis(6379) / RabbitMQ(5672，可选)`
> 目标：Linux + JDK + Nginx 部署（第 10 章 高阶级要求）

---

## 零、最快路径：一条命令部署（推荐）

不想逐步敲命令的话，用仓库里的 `deploy/install.sh`。它把下面第二章的 9 个小节全部自动化了，并且可重复执行（已装的跳过、已有数据的库不会被清空）。

```bash
# 1) 服务器上准备两个文件：campus-trade.jar、install.sh（放在同一目录，如 /root）
# 2) 执行
sudo bash install.sh

# 需要自定义数据库密码 / 域名时
sudo DB_PASS='YourPass123' SERVER_NAME='shop.example.com' bash install.sh
```

脚本会自动完成：

| 步骤 | 内容 |
| --- | --- |
| 1 | 检测发行版（apt / dnf / yum），自动选择安装命令 |
| 2 | 安装 JDK（17 优先，回落 11 / 8） |
| 3 | 安装并启动 MariaDB，建库 `campus_trade`、建账号、导入建表脚本 |
| 4 | 安装并启动 Redis（失败不阻断，应用自动降级查库） |
| 5 | 创建 `campus` 低权限账号、`/opt/campus-trade` 与 `/data/campus-trade` 目录 |
| 6 | 生成 `.env`（权限 600，数据库密码写在这里），写入 systemd 单元 |
| 7 | 配置 Nginx 反代，并从 jar 中提取静态资源交给 Nginx 直接返回 |
| 8 | 放行防火墙端口，等待应用就绪后输出访问地址与账号 |

部署完成后输出：

```
访问地址 : http://服务器IP/
管理员   : admin / 123456
测试用户 : user01 / 123456
常用命令 : systemctl status campus-trade / journalctl -u campus-trade -f
```

> 若服务器在国内且拉取 GitHub 较慢，建议本地 `mvn clean package -DskipTests` 打包后再 `scp` 上传 jar，不要在服务器上编译。

---

## 一、环境要求

| 组件 | 版本 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| Linux | CentOS 7+ / Ubuntu 20.04+ | 必须 | 建议 2 核 4G 以上 |
| JDK | 1.8（或 11） | 必须 | 项目 `java.version=1.8` |
| MySQL | 8.0 | 必须 | 字符集 utf8mb4 |
| Nginx | 1.18+ | 必须 | 反向代理 + 静态资源 |
| Redis | 5.0+ | 建议 | 不启动时程序自动降级查库 |
| RabbitMQ | 3.8+ | 可选 | 仅当 `app.mq.enabled=true` 时需要 |
| Maven | 3.6+ | 打包机需要 | 也可在本地打包后上传 jar |

服务器规划（单机部署示例）：

| 服务 | 端口 | 备注 |
| --- | --- | --- |
| Nginx | 80 / 443 | 对外入口 |
| Spring Boot | 8080 | 只监听内网/本机 |
| MySQL | 3306 | 建议只允许本机访问 |
| Redis | 6379 | 设置密码并限制访问来源 |

---

## 二、部署步骤

### 2.1 安装基础软件

**CentOS / openEuler：**

```bash
# JDK 8
sudo yum install -y java-1.8.0-openjdk java-1.8.0-openjdk-devel
# Nginx
sudo yum install -y epel-release && sudo yum install -y nginx
# MySQL 8（官方源）
sudo rpm -Uvh https://dev.mysql.com/get/mysql80-community-release-el7-7.noarch.rpm
sudo yum install -y mysql-community-server
# Redis
sudo yum install -y redis

java -version && nginx -v && mysql --version && redis-server --version
```

**Ubuntu / Debian：**

```bash
sudo apt update
sudo apt install -y openjdk-8-jdk nginx mysql-server redis-server
java -version && nginx -v && mysql --version && redis-server --version
```

### 2.2 启动并初始化数据库

```bash
sudo systemctl enable --now mysqld      # Ubuntu: mysql
# 获取初始随机密码（MySQL 8）
sudo grep 'temporary password' /var/log/mysqld.log

mysql -u root -p
```

```sql
ALTER USER 'root'@'localhost' IDENTIFIED BY '请改成强密码';
CREATE DATABASE IF NOT EXISTS campus_trade DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
-- 建议为应用单独建账号，而不是直接用 root
CREATE USER 'campus'@'localhost' IDENTIFIED BY 'Campus@2026';
GRANT ALL PRIVILEGES ON campus_trade.* TO 'campus'@'localhost';
FLUSH PRIVILEGES;
```

导入建表脚本与测试数据（脚本内含 `CREATE DATABASE`，直接执行即可）：

```bash
mysql -u root -p < /opt/campus-trade/sql/campus_trade.sql
# 验证
mysql -u campus -p -e "USE campus_trade; SELECT COUNT(*) AS items FROM item;"
```

### 2.3 启动 Redis（可选但推荐）

```bash
sudo systemctl enable --now redis
# 建议设置密码
sudo sed -i 's/^# requirepass .*/requirepass Redis@2026/' /etc/redis.conf   # Ubuntu: /etc/redis/redis.conf
sudo systemctl restart redis
redis-cli -a Redis@2026 ping    # 返回 PONG
```

> 不安装 Redis 也能跑：程序对缓存做了异常降级，只是首页/分类每次都会查库。

### 2.4 打包应用

**方式一：服务器上打包**

```bash
cd /opt/campus-trade
mvn clean package -DskipTests
ls -lh target/campus-trade.jar
```

**方式二：本地打包后上传**

```bash
scp target/campus-trade.jar root@服务器IP:/opt/campus-trade/
```

### 2.5 生产环境配置

编辑 `src/main/resources/application-prod.yml`（或打包后在外部用 `--spring.config.additional-location` 覆盖），至少确认以下项：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/campus_trade?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: campus
    password: Campus@2026
  redis:
    host: 127.0.0.1
    port: 6379
    password: Redis@2026
  thymeleaf:
    cache: true          # 生产必须开启模板缓存

app:
  upload-path: /data/campus-trade/uploads/    # 生产上传目录，需提前建好并授权
  mail:
    enabled: true       # 需要真实发信时改为 true 并配置 SMTP
  mq:
    enabled: false      # 有 RabbitMQ 时改为 true

logging:
  level:
    com.campus.trade: info
```

```bash
sudo mkdir -p /data/campus-trade/uploads
sudo chown -R appuser:appuser /data/campus-trade
```

> 📌 仓库内 `deploy/` 目录提供了可直接使用的成品文件：`deploy/nginx.conf`、`deploy/campus-trade.service`、`deploy/deploy.sh`（本地打包 → scp → 重启）。下文为逐条讲解，实际部署可直接拷贝这三个文件。

### 2.6 创建系统用户并注册 systemd 服务

```bash
# 专用低权限用户运行应用，避免 root 跑 Java 进程
sudo useradd -r -s /sbin/nologin appuser
sudo chown -R appuser:appuser /opt/campus-trade
```

`/etc/systemd/system/campus-trade.service`：

```ini
[Unit]
Description=Campus Trade Spring Boot Application
After=network.target mysqld.service redis.service
Wants=mysqld.service

[Service]
Type=simple
User=appuser
WorkingDirectory=/opt/campus-trade
ExecStart=/usr/bin/java -Xms256m -Xmx512m -Duser.timezone=Asia/Shanghai \
          -jar /opt/campus-trade/campus-trade.jar \
          --spring.profiles.active=prod
SuccessExitStatus=143
Restart=on-failure
RestartSec=5
StandardOutput=append:/var/log/campus-trade/stdout.log
StandardError=append:/var/log/campus-trade/stderr.log

[Install]
WantedBy=multi-user.target
```

> 说明：`WorkingDirectory` 决定了相对路径 `./uploads/` 的位置；本项目生产环境已把 `app.upload-path` 配成绝对路径 `/data/campus-trade/uploads/`，两者不冲突。

```bash
sudo mkdir -p /var/log/campus-trade && sudo chown appuser:appuser /var/log/campus-trade
sudo systemctl daemon-reload
sudo systemctl enable --now campus-trade
sudo systemctl status campus-trade
sudo journalctl -u campus-trade -f
```

启动成功标志（日志）：

```text
Started CampusTradeApplication in 8.3 seconds
校园闲置集市启动成功  →  http://localhost:8080
```

### 2.7 配置 Nginx 反向代理

`/etc/nginx/conf.d/campus-trade.conf`：

```nginx
upstream campus_trade_app {
    server 127.0.0.1:8080;
    keepalive 32;
}

server {
    listen 80;
    server_name trade.example.edu.cn;      # 没有域名就写服务器公网 IP

    # 上传大小与 Spring Boot 的 5MB/25MB 限制保持一致
    client_max_body_size 25m;

    # 上传的图片与静态资源直接由 Nginx 返回，减轻 Java 进程压力
    location /uploads/ {
        alias /data/campus-trade/uploads/;
        expires 7d;
        access_log off;
    }

    location ~* ^/(css|js|images)/ {
        proxy_pass http://campus_trade_app;
        expires 7d;
        access_log off;
    }

    location / {
        proxy_pass http://campus_trade_app;
        proxy_http_version 1.1;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header Connection        "";
        proxy_read_timeout 60s;
        proxy_send_timeout 60s;
    }

    # 关闭目录列表、隐藏版本号
    autoindex off;
    server_tokens off;
}
```

```bash
sudo nginx -t                 # 配置语法检查
sudo systemctl enable --now nginx
sudo systemctl reload nginx
```

### 2.8 防火墙与 SELinux

```bash
# firewalld（CentOS）
sudo firewall-cmd --permanent --add-service=http
sudo firewall-cmd --permanent --add-service=https
sudo firewall-cmd --reload
# 不要对外开放 8080/3306/6379，只走 Nginx 入口

# SELinux 允许 Nginx 反向代理（CentOS）
sudo setsebool -P httpd_can_network_connect 1
```

### 2.9 验证部署

```bash
curl -I http://127.0.0.1:8080/            # 应用是否活着（返回 200 或 302）
curl -I http://服务器IP/                   # 经过 Nginx 是否正常
ss -lntp | grep -E '80|8080|3306|6379'
```

浏览器访问 `http://服务器IP/`，用测试账号登录：

| 账号 | 密码 | 角色 |
| --- | --- | --- |
| admin | 123456 | 管理员（登录后自动进入 /admin 看板） |
| seller01 | 123456 | 认证卖家 |
| user01 / user02 / user03 | 123456 | 普通用户 |

> **首次上线务必修改演示账号密码**：登录个人中心修改，或在数据库执行
> `UPDATE user SET password='<新的 BCrypt 密文>' WHERE username='admin';`
> 也可先把 `DemoAccountInitializer` 的演示重置逻辑关闭，再改密码。

---

## 三、日常运维

### 3.1 常用命令

```bash
sudo systemctl restart campus-trade     # 重启应用
sudo systemctl stop campus-trade        # 停止
sudo systemctl status campus-trade      # 状态
sudo journalctl -u campus-trade --since "10 min ago"   # 最近日志
tail -f /var/log/campus-trade/stdout.log               # 应用日志
ls -lh /opt/campus-trade/logs/                          # Logback 滚动日志目录
```

### 3.2 日志与清理

* Logback 配置了按天 + 按大小滚动，保留 30 天，路径见 `logback-spring.xml`；
* 上传目录建议纳入定时备份：`tar -czf /backup/uploads-$(date +%F).tar.gz /data/campus-trade/uploads`；
* 数据库每日备份：

```bash
# /etc/cron.daily/backup-campus-trade
mysqldump -u campus -p'Campus@2026' --single-transaction campus_trade \
  | gzip > /backup/campus_trade_$(date +%F).sql.gz
find /backup -name 'campus_trade_*.sql.gz' -mtime +14 -delete
```

### 3.3 版本升级

```bash
sudo systemctl stop campus-trade
sudo cp /opt/campus-trade/campus-trade.jar /opt/campus-trade/campus-trade.jar.bak
sudo cp ~/campus-trade.jar /opt/campus-trade/campus-trade.jar
sudo chown appuser:appuser /opt/campus-trade/campus-trade.jar
sudo systemctl start campus-trade
curl -I http://127.0.0.1:8080/
```

---

## 四、常见问题排查

| 现象 | 可能原因 | 处理方式 |
| --- | --- | --- |
| 启动报 `Access denied for user` | 数据库账号/密码不对，或未授权 | 检查 `application-prod.yml`，`SHOW GRANTS FOR 'campus'@'localhost';` |
| 启动报 `Unknown database 'campus_trade'` | 未执行建库脚本 | 重新导入 `sql/campus_trade.sql` |
| 页面中文乱码 | 数据库或连接字符集不是 utf8mb4 | 库表 `utf8mb4`，JDBC URL 带 `characterEncoding=utf8` |
| 图片上传后 404 | `upload-path` 目录不存在或无权限，或 Nginx `alias` 路径不一致 | 建目录并 `chown appuser`，核对 `app.upload-path` 与 Nginx `alias` 完全一致 |
| 上传大图报错 | Nginx 与 Spring 限制不一致 | 同时调整 `client_max_body_size` 与 `max-file-size` |
| 首页加载慢、日志大量 Redis 连接异常 | Redis 未启动或密码错误 | 启动 Redis / 修正密码；程序会自动降级，不影响功能 |
| 定时任务没执行 | 服务器时区不是 Asia/Shanghai | `timedatectl set-timezone Asia/Shanghai`，并在启动参数加 `-Duser.timezone` |
| 403 页面打不开后台 | 登录账号不是 ADMIN | 数据库中把 `role` 改为 `ADMIN` 后重新登录 |
| 端口被占用 | 8080 已被其他进程使用 | `ss -lntp \| grep 8080`，或改 `server.port` |
| 502 Bad Gateway | 应用没起来 / Nginx 代理地址错 | `systemctl status campus-trade`，`curl 127.0.0.1:8080` |

---

## 五、可选：启用 RabbitMQ（高阶演示）

```bash
sudo yum install -y erlang
sudo rpm -Uvh https://github.com/rabbitmq/rabbitmq-server/releases/download/v3.12.0/rabbitmq-server-3.12.0-1.el8.noarch.rpm
sudo systemctl enable --now rabbitmq-server
sudo rabbitmq-plugins enable rabbitmq_management
# 创建业务账号
sudo rabbitmqctl add_user campus 'Campus@2026'
sudo rabbitmqctl set_permissions -p / campus ".*" ".*" ".*"
```

`application-prod.yml`：

```yaml
spring:
  rabbitmq:
    host: 127.0.0.1
    port: 5672
    username: campus
    password: Campus@2026
app:
  mq:
    enabled: true      # 开启后自动声明交换机/队列，下单投递延迟消息
```

开启后可在管理台 <http://服务器IP:15672> 查看 `campus.order.delay.queue` 与 `campus.order.queue`，演示"下单 30 分钟未支付自动取消"的异步流程；不开启时由每 5 分钟的定时任务兜底，业务结果一致。

---

## 六、访问地址汇总

| 用途 | 地址 |
| --- | --- |
| 前台首页 | `http://服务器IP/` |
| 登录 / 注册 | `http://服务器IP/auth/login`、`/auth/register` |
| 后台数据看板 | `http://服务器IP/admin`（需 admin 登录） |
| RabbitMQ 管理台（可选） | `http://服务器IP:15672` |
| 应用直连（仅内网调试） | `http://127.0.0.1:8080/` |


---

## 七、部署自测记录（实测结果）

本节记录本项目在 Ubuntu 22.04 环境按上述步骤实际验证的结果，可作为答辩演示依据。

| 验证项 | 命令 / 方式 | 结果 |
| --- | --- | --- |
| 应用启动 | `java -jar campus-trade.jar` | 6~15 秒启动完成，日志输出「校园闲置集市启动成功」 |
| MySQL 连接 | 导入 `sql/campus_trade.sql` 后访问首页 | 7 张表、6 用户 / 18 物品 / 8 订单数据正常渲染 |
| Redis 缓存 | `redis-cli keys 'campus:*'` | 见到 `campus:all:categories`、`campus:hot:items`、`campus:item:detail:{id}`、`campus:user:history:{id}` 等键，TTL 符合配置 |
| RabbitMQ 队列 | `rabbitmqctl list_queues` | `campus.order.queue`、`campus.order.delay.queue` 自动声明成功 |
| 延迟取消 | 下单后观察 8 秒（测试用 `--app.mq.order-delay-ms=8000`） | 消费日志「订单已自动取消并恢复库存」，订单状态 → 3，物品状态 → 1 |
| Nginx 配置 | `nginx -t` | syntax is ok / test is successful |
| Nginx 反向代理 | `curl http://localhost/` | 200，返回首页 HTML（标题「首页 · 校园闲置集市」） |
| 静态资源 | `curl http://localhost/css/app.css` | 200，`text/css`，由 Nginx 直接返回（未经过 Java） |
| 上传文件 | `curl http://localhost/uploads/avatar/...jpg` | 200，`image/jpeg`，`alias` 指向磁盘目录生效 |
| 权限拦截 | 普通用户访问 `/admin` | 403（`/error/403` 页面） |

> 提示：若服务器启用 SELinux（CentOS/openEuler），Nginx 读取 `/opt/campus-trade/uploads` 与代理 8080 端口需执行 `setsebool -P httpd_can_network_connect 1` 并给目录打上 `httpd_sys_content_t` 标签，详见 2.8 节。
