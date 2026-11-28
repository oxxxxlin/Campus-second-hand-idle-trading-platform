#!/usr/bin/env bash
# =====================================================================
# 校园闲置集市 · 服务器一键部署脚本（Ubuntu / Debian / CentOS / 阿里云 Linux 通用）
#
# 作用：在一台全新的 Linux 服务器上，把项目从「只有 JDK」跑到「浏览器可访问」。
#       自动完成：装依赖 → 建库导数据 → 建系统用户 → 部署 jar → 配 Nginx → 配 systemd 开机自启
#
# 用法：
#   1) 把本脚本和 campus-trade.jar 一起传到服务器同一目录
#      scp campus-trade.jar deploy/install.sh root@你的IP:/root/
#   2) 服务器上执行
#      sudo bash install.sh
#   3) 可选：自定义数据库密码、域名
#      sudo DB_PASS='YourPass123' SERVER_NAME='shop.example.com' bash install.sh
#
# 特性：可重复执行（已装过的组件自动跳过，不会重复装、不会清数据）
# =====================================================================
set -euo pipefail

# ---------------- 可调参数（也可用环境变量覆盖） ----------------
APP_DIR=${APP_DIR:-/opt/campus-trade}          # 程序、配置、jar 存放位置
DATA_DIR=${DATA_DIR:-/data/campus-trade}       # 上传文件与日志（与 application-prod.yml 一致）
APP_USER=${APP_USER:-campus}                   # 运行 Java 进程的低权限账号
JAR_NAME=${JAR_NAME:-campus-trade.jar}
DB_NAME=${DB_NAME:-campus_trade}
DB_USER=${DB_USER:-campus}
DB_PASS=${DB_PASS:-}                           # 留空则自动生成 16 位随机密码
SERVER_NAME=${SERVER_NAME:-_}                  # 有域名就填域名，没有保持 _ 表示任意 IP 访问
HTTP_PORT=${HTTP_PORT:-80}
SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)

log()  { printf '\n\033[1;32m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m[!] %s\033[0m\n' "$*"; }
die()  { printf '\033[1;31m[x] %s\033[0m\n' "$*" >&2; exit 1; }

[ "$(id -u)" -eq 0 ] || die "请用 root 执行：sudo bash $0"

# ---------------- 0. 识别发行版与包管理器 ----------------
detect_pkg() {
  if command -v apt-get >/dev/null 2>&1; then
    PKG=apt
  elif command -v dnf >/dev/null 2>&1; then
    PKG=dnf
  elif command -v yum >/dev/null 2>&1; then
    PKG=yum
  else
    die "不认识的发行版，仅支持 apt / dnf / yum"
  fi
  . /etc/os-release 2>/dev/null || true
  log "系统：${PRETTY_NAME:-Unknown}，包管理器：$PKG"
}
detect_pkg

pkg_install() {
  case $PKG in
    apt) DEBIAN_FRONTEND=noninteractive apt-get -o DPkg::Lock::Timeout=600 install -y -q "$@" >/dev/null ;;
    dnf) dnf install -y -q "$@" >/dev/null ;;
    yum) yum install -y -q "$@" >/dev/null ;;
  esac
}

svc_enable_start() {
  systemctl enable --now "$1" >/dev/null 2>&1 || systemctl restart "$1" >/dev/null 2>&1 || true
}

# ---------------- 1. JDK ----------------
log "1/8 检查 JDK"
if java -version >/dev/null 2>&1; then
  echo "   已安装：$(java -version 2>&1 | head -1)"
else
  echo "   未检测到 Java，开始安装..."
  case $PKG in
    apt) pkg_install openjdk-17-jdk-headless || pkg_install openjdk-11-jdk-headless || pkg_install openjdk-8-jdk-headless ;;
    *)   pkg_install java-17-openjdk-headless || pkg_install java-11-openjdk-headless || pkg_install java-1.8.0-openjdk-headless ;;
  esac
  java -version 2>&1 | head -1
fi

# ---------------- 2. 数据库 ----------------
log "2/8 安装并启动数据库（MariaDB）"
if ! command -v mysql >/dev/null 2>&1; then
  case $PKG in
    apt) pkg_install mariadb-server mariadb-client ;;
    *)   pkg_install mariadb-server mariadb ;;
  esac
fi
svc_enable_start mariadb 2>/dev/null || svc_enable_start mysqld
for i in $(seq 1 30); do mysqladmin ping >/dev/null 2>&1 && break; sleep 1; done
mysqladmin ping >/dev/null 2>&1 || die "数据库启动失败，查看：journalctl -u mariadb -n 50"

# ---------------- 3. 建库建账号导数据 ----------------
log "3/8 初始化数据库 $DB_NAME"
if [ -z "$DB_PASS" ]; then
  DB_PASS=$(tr -dc 'A-Za-z0-9' </dev/urandom | head -c 16)
  echo "   已生成数据库密码（稍后写入 $APP_DIR/.env）"
fi

mysql -u root <<SQL
CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER IF NOT EXISTS '${DB_USER}'@'127.0.0.1' IDENTIFIED BY '${DB_PASS}';
CREATE USER IF NOT EXISTS '${DB_USER}'@'localhost' IDENTIFIED BY '${DB_PASS}';
GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'127.0.0.1';
GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'localhost';
FLUSH PRIVILEGES;
SQL

# 表已存在则跳过，避免重跑把线上数据清空
TABLE_CNT=$(mysql -u root -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';")
if [ "${TABLE_CNT:-0}" -eq 0 ]; then
  SQL_FILE=""
  for cand in "$SCRIPT_DIR/campus_trade.sql" "$SCRIPT_DIR/sql/campus_trade.sql" "$APP_DIR/sql/campus_trade.sql"; do
    [ -f "$cand" ] && SQL_FILE=$cand && break
  done
  if [ -n "$SQL_FILE" ]; then
    mysql -u root "$DB_NAME" < "$SQL_FILE"
    echo "   已导入建表脚本：$(basename "$SQL_FILE")"
  else
    warn "未找到 campus_trade.sql，请稍后手动导入"
  fi
else
  echo "   检测到已有 ${TABLE_CNT} 张表，跳过导入（保留现有数据）"
fi

# ---------------- 4. Redis ----------------
log "4/8 安装并启动 Redis（缓存，可选但推荐）"
if ! command -v redis-server >/dev/null 2>&1; then
  pkg_install redis-server 2>/dev/null || pkg_install redis
fi
svc_enable_start redis-server 2>/dev/null || svc_enable_start redis
redis-cli ping >/dev/null 2>&1 && echo "   Redis 正常" || warn "Redis 未就绪，应用会自动降级为直连数据库"

# ---------------- 5. 目录与账号 ----------------
log "5/8 创建运行账号与目录"
id -u "$APP_USER" >/dev/null 2>&1 || useradd -r -s /sbin/nologin -d "$APP_DIR" "$APP_USER"
mkdir -p "$APP_DIR" "$DATA_DIR/uploads" "$DATA_DIR/logs"
chown -R "$APP_USER:$APP_USER" "$DATA_DIR"
chmod 755 "$APP_DIR"

if [ -f "$SCRIPT_DIR/$JAR_NAME" ]; then
  cp -f "$SCRIPT_DIR/$JAR_NAME" "$APP_DIR/$JAR_NAME"
  echo "   已部署 jar：$APP_DIR/$JAR_NAME"
elif [ -f "$APP_DIR/$JAR_NAME" ]; then
  echo "   使用已有 jar：$APP_DIR/$JAR_NAME"
else
  die "未找到 $JAR_NAME。请先在本机执行 mvn clean package -DskipTests，
     再 scp target/campus-trade.jar root@服务器IP:$APP_DIR/"
fi

# 生产配置：敏感信息只放环境变量文件，权限 600
cat > "$APP_DIR/.env" <<EOF
SPRING_PROFILES_ACTIVE=prod
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=${DB_NAME}
DB_USER=${DB_USER}
DB_PASSWORD=${DB_PASS}
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
UPLOAD_PATH=${DATA_DIR}/uploads/
EOF
chmod 600 "$APP_DIR/.env"
echo "   已写入 $APP_DIR/.env（权限 600，数据库密码在此）"

# ---------------- 6. Nginx ----------------
log "6/8 配置 Nginx 反向代理"
command -v nginx >/dev/null 2>&1 || pkg_install nginx
NGINX_CONF=""
for d in /etc/nginx/conf.d /etc/nginx/sites-enabled; do
  [ -d "$d" ] && NGINX_CONF="$d/campus-trade.conf" && break
done
[ -n "$NGINX_CONF" ] || die "找不到 Nginx 配置目录"

cat > "$NGINX_CONF" <<EOF
upstream campus_trade_backend {
    server 127.0.0.1:8080;
    keepalive 32;
}

server {
    listen ${HTTP_PORT};
    server_name ${SERVER_NAME};
    charset utf-8;
    client_max_body_size 25m;

    access_log /var/log/nginx/campus-trade.access.log;
    error_log  /var/log/nginx/campus-trade.error.log;

    # 静态资源由 Nginx 直接返回，不占用 Java 线程
    location ~* ^/(css|js|images)/ {
        root ${APP_DIR}/static;
        expires 7d;
        add_header Cache-Control "public";
        access_log off;
    }

    # 用户上传的图片直接读磁盘
    location /uploads/ {
        alias ${DATA_DIR}/uploads/;
        expires 30d;
        add_header Cache-Control "public";
    }

    location / {
        proxy_pass http://campus_trade_backend;
        proxy_http_version 1.1;
        proxy_set_header Host              \$host;
        proxy_set_header X-Real-IP         \$remote_addr;
        proxy_set_header X-Forwarded-For   \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto \$scheme;
        proxy_set_header Connection        "";
        proxy_connect_timeout 5s;
        proxy_read_timeout    60s;
    }
}
EOF

# 静态资源需要真实文件，从 jar 里解出来（幂等）
if [ ! -d "$APP_DIR/static/css" ]; then
  command -v unzip >/dev/null 2>&1 || pkg_install unzip
  TMP_W=$(mktemp -d)
  (cd "$TMP_W" && unzip -q "$APP_DIR/$JAR_NAME" 'BOOT-INF/classes/static/*' >/dev/null 2>&1 || true)
  if [ -d "$TMP_W/BOOT-INF/classes/static" ]; then
    cp -r "$TMP_W/BOOT-INF/classes/static" "$APP_DIR/static"
    chmod -R a+r "$APP_DIR/static"
  fi
  rm -rf "$TMP_W"
fi

# Ubuntu 默认站点会抢占 80 端口，先让位
[ -f /etc/nginx/sites-enabled/default ] && rm -f /etc/nginx/sites-enabled/default

nginx -t >/dev/null 2>&1 || die "Nginx 配置校验失败，执行 nginx -t 查看详情"
systemctl enable --now nginx >/dev/null 2>&1 || true
systemctl reload nginx 2>/dev/null || systemctl restart nginx
echo "   反向代理已生效：${HTTP_PORT} → 127.0.0.1:8080"

# ---------------- 7. systemd 开机自启 ----------------
log "7/8 注册 systemd 服务（崩溃自动重启 + 开机自启）"
cat > /etc/systemd/system/campus-trade.service <<EOF
[Unit]
Description=Campus Trade (Spring Boot 校园二手闲置交易平台)
After=network.target mariadb.service redis-server.service
Wants=network-online.target

[Service]
Type=simple
User=${APP_USER}
Group=${APP_USER}
WorkingDirectory=${APP_DIR}
EnvironmentFile=${APP_DIR}/.env
Environment="JAVA_OPTS=-Xms512m -Xmx1024m -XX:+UseG1GC -Duser.timezone=Asia/Shanghai -Dfile.encoding=UTF-8"
ExecStart=/usr/bin/java \$JAVA_OPTS -jar ${APP_DIR}/${JAR_NAME}
SuccessExitStatus=143
Restart=on-failure
RestartSec=10
StandardOutput=journal
StandardError=journal
NoNewPrivileges=true
PrivateTmp=true
ReadWritePaths=${DATA_DIR}

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable campus-trade >/dev/null 2>&1
systemctl restart campus-trade

echo "   等待应用启动..."
for i in $(seq 1 60); do
  if curl -fsS -o /dev/null "http://127.0.0.1:8080/" 2>/dev/null; then
    echo "   应用已就绪（${i}s）"
    break
  fi
  if systemctl is-failed --quiet campus-trade; then
    die "应用启动失败，排查：journalctl -u campus-trade -n 80 --no-pager"
  fi
  sleep 1
done

# ---------------- 8. 防火墙 ----------------
log "8/8 放行端口"
if command -v firewall-cmd >/dev/null 2>&1 && systemctl is-active --quiet firewalld; then
  firewall-cmd --permanent --add-service=http >/dev/null 2>&1 || firewall-cmd --permanent --add-port=${HTTP_PORT}/tcp >/dev/null 2>&1
  firewall-cmd --reload >/dev/null 2>&1
  echo "   firewalld 已放行 ${HTTP_PORT}"
elif command -v ufw >/dev/null 2>&1 && ufw status | grep -q "Status: active"; then
  ufw allow ${HTTP_PORT}/tcp >/dev/null 2>&1
  echo "   ufw 已放行 ${HTTP_PORT}"
else
  echo "   未启用本机防火墙，跳过（云服务器记得在安全组放行 ${HTTP_PORT}）"
fi

# 8080 / 3306 / 6379 不对公网暴露，只走 Nginx
# ---------------- 完成 ----------------
IP=$(hostname -I 2>/dev/null | awk '{print $1}')
IP=${IP:-127.0.0.1}
log "部署完成"
cat <<EOF

  访问地址 : http://${IP}$([ "$HTTP_PORT" = "80" ] || echo ":$HTTP_PORT")/
  管理员   : admin / 123456
  测试用户 : user01 / 123456

  程序目录 : ${APP_DIR}
  数据目录 : ${DATA_DIR}（uploads 上传文件 / logs 日志）
  环境变量 : ${APP_DIR}/.env  （数据库密码: ${DB_PASS}）

  常用命令 :
    systemctl status campus-trade      # 查看状态
    systemctl restart campus-trade     # 重启
    journalctl -u campus-trade -f      # 实时日志
    tail -f ${DATA_DIR}/logs/campus-trade.log

  升级新版本 :
    本机 mvn clean package -DskipTests
    scp target/campus-trade.jar root@${IP}:${APP_DIR}/
    ssh root@${IP} "systemctl restart campus-trade"

EOF
