# Render 部署指南（免费、无需信用卡）

> 适用：想有一个长期可访问的 `https://xxx.onrender.com` 地址，且不想花钱。
> 代价：免费实例 512MB 内存、15 分钟无访问休眠、重启后上传的图片丢失。

---

## 一、先看清这条路要付出什么

| 项目 | Render 免费层 | 影响 |
| --- | --- | --- |
| 内存 | **512 MB**（0.1 CPU） | Spring Boot 能跑，但要收紧 JVM 与连接池，本项目已配好 |
| 休眠 | 15 分钟无访问 → 休眠 | 下次访问要等 **30~60 秒**才出页面，答辩前先点开预热 |
| 时长 | 750 小时/月（单服务够用，一月 730 小时） | 开两个服务就不够了 |
| 磁盘 | **无持久盘** | 用户上传的商品图，重启后丢失（演示可接受） |
| 数据库 | 免费 Postgres **30 天后删除** | ❌ 不能用，必须外接 MySQL |
| 域名 | 自带 `onrender.com` + 免费 HTTPS | ✅ 够用 |

> 结论：**能用，但要额外准备一个免费 MySQL**。如果只是交作业让老师点开看，用内网穿透的临时地址更快；如果想长期挂着一个链接，这条路值得走。

---

## 二、准备数据库（TiDB Cloud，免费 5GB）

Render 不给 MySQL，用 TiDB Cloud Serverless——MySQL 协议兼容，免信用卡。

1. 打开 https://tidbcloud.com ，用 GitHub 账号登录
2. **Create Cluster** → 选 **Serverless** → Cloud 选 **AWS** → Region 选 **Singapore**（离 Render 新加坡机房近）→ Create
3. 等 1~2 分钟创建完成，点 **Connect**
4. 点 **Generate Password**，记下这四项：

```
Host     : gateway01.ap-southeast-1.prod.aws.tidbcloud.com
Port     : 4000
User     : xxxxxxxx.root
Password : 生成的密码（只显示一次）
```

5. 左侧菜单 **SQL Editor**（Chat2Query），新建查询，先建库：

```sql
CREATE DATABASE IF NOT EXISTS campus_trade DEFAULT CHARACTER SET utf8mb4;
```

6. 把项目 `sql/campus_trade.sql` 的**全部内容**粘贴进去执行。文件较大（22KB），若编辑器报长度超限，改用左侧 **Data → Import** 上传该文件，目标库选 `campus_trade`。

7. 验证：执行 `SELECT COUNT(*) FROM campus_trade.item;`，应返回 18。

---

## 三、把代码推到 GitHub

Render 从 GitHub 拉代码，仓库要有最新的 `Dockerfile`、`render.yaml`、`.dockerignore`（已放在项目根目录）。

```bash
cd campus-trade
git add Dockerfile .dockerignore render.yaml
git commit -m "chore: 增加 Docker 与 Render 部署配置"
git push
```

> 推送需要 GitHub 写权限。连接器当前是只读，得用你自己的 PAT，或者让我帮你推（把新令牌发我）。

---

## 四、在 Render 创建服务

### 方式 A：Blueprint（推荐，一次点完）

1. 打开 https://dashboard.render.com ，用 **GitHub 账号**登录
2. 点 **New +** → **Blueprint**
3. 选仓库 `Campus-second-hand-idle-trading-platform` → **Connect**
4. Render 自动读取 `render.yaml`，确认服务名 `campus-trade`、Region `Singapore` → **Apply**
5. 弹出环境变量填写框，把三个 `sync: false` 的变量填上（见下节）

### 方式 B：手动创建

1. **New +** → **Web Service** → 选仓库
2. 填写：

| 字段 | 值 |
| --- | --- |
| Name | `campus-trade` |
| Region | Singapore |
| Language | **Docker** |
| Branch | `oxxxxlin`（你仓库的默认分支） |
| Instance Type | **Free** |

3. 点 **Create Web Service**

---

## 五、填环境变量（关键）

在服务页 **Environment** → **Add Environment Variable**：

| Key | Value | 说明 |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | 激活生产配置 |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://gateway01.ap-southeast-1.prod.aws.tidbcloud.com:4000/campus_trade?sslMode=REQUIRED&useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai` | 覆盖 yml 里的连接串，**必须带 sslMode**，TiDB 强制 TLS |
| `SPRING_DATASOURCE_USERNAME` | `xxxxxxxx.root` | TiDB 用户名 |
| `SPRING_DATASOURCE_PASSWORD` | 你的密码 | TiDB 密码 |
| `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` | `5` | 默认 50，512MB 内存会崩 |
| `SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE` | `1` | 同上 |
| `SERVER_TOMCAT_THREADS_MAX` | `20` | 默认 200，降下来省内存 |
| `APP_MQ_ENABLED` | `false` | 没装 RabbitMQ，关掉 |
| `APP_MAIL_ENABLED` | `false` | 没配邮箱，关掉 |
| `UPLOAD_PATH` | `/tmp/uploads/` | 容器内可写目录 |
| `LOGGING_FILE_NAME` | `/tmp/logs/campus-trade.log` | 同上 |

保存后 Render 会自动重新部署。

---

## 六、等构建

首次构建 **4~8 分钟**（要下载 Maven 依赖）。日志出现：

```
==> Your service is live 🎉
```

就是好了。访问 `https://campus-trade-xxxx.onrender.com`，用 `admin / 123456` 登录。

---

## 七、排错表

| 现象 | 原因 | 解决 |
| --- | --- | --- |
| 构建失败，`Out of memory` | 构建机 512MB 不够 | Dockerfile 已设 `MAVEN_OPTS=-Xmx384m`；仍失败可去掉 `dependency:go-offline` 那行 |
| 构建失败，`no matching manifest` | 镜像 tag 不存在 | 把 `eclipse-temurin:17-jre` 换成 `eclipse-temurin:21-jre` |
| 部署成功但 502 / 502 Bad Gateway | 应用没在 `$PORT` 监听 | 确认 `render.yaml` 里的环境变量已生效，`-Dserver.port=${PORT}` 在 ENTRYPOINT 里 |
| 启动后立刻退出，日志 `Access denied` | 数据库账号密码错 | 检查 TiDB 用户名是否带 `.root` 后缀 |
| 日志 `Communications link failure` | TiDB 要求 TLS，JDBC 没开 | URL 里必须有 `sslMode=REQUIRED` |
| 页面能开但一片空白 | 数据库没数据 | 回到第二节第 6 步导入 SQL |
| 首屏等 40 秒 | 免费实例在休眠中 | 正常现象，用 UptimeRobot 每 10 分钟 ping 一次保活 |
| 上传图片后重启就没了 | 无持久盘 | 免费层无解，需要付费挂载 Disk（$0.25/GB/月） |

---

## 八、保活（可选）

免费实例 15 分钟没访问就睡。注册 https://uptimerobot.com （免费 50 个监控），新建 HTTP 监控，URL 填 `https://你的域名.onrender.com/`，间隔选 **10 分钟**。

这样一个月约 730 小时，刚好卡在 750 小时额度内。

---

## 九、和阿里云的对比

| | Render 免费 | 阿里云轻量 2C2G |
| --- | --- | --- |
| 费用 | 0 | 十几元/月（学生机更低） |
| 内存 | 512MB（勉强） | 2GB（宽裕） |
| 休眠 | 15 分钟 | 不休眠 |
| 国内访问速度 | 慢（新加坡/美国节点） | 快 |
| 上传文件 | 重启丢失 | 持久保存 |
| 数据库 | 要外接，自己配 | 本机装，一条脚本搞定 |
| 备案 | 不需要 | 用域名访问 80 端口需要备案（用 IP 不需要） |

**如果是答辩/交作业**：Render 够了。
**如果想当作品集长期挂着、或要给同学用**：阿里云更省心，一条 `install.sh` 就完事。
