#!/usr/bin/env bash
# =====================================================================
# 校园闲置集市 · 服务器一条命令部署
#
# 用法（root 身份）：
#   git clone --depth 1 https://github.com/oxxxxlin/Campus-second-hand-idle-trading-platform.git
#   cd Campus-second-hand-idle-trading-platform && bash server-deploy.sh
#
# 作用：装依赖 → 编译 → 建库导数据 → 配 Nginx → 开机自启
# 特点：可重复执行；已装的组件自动跳过；不改动已有数据
# =====================================================================
set -uo pipefail

SRC=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

say()  { printf '\n\033[1;32m==> %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m[!] %s\033[0m\n' "$*"; }
die()  { printf '\033[1;31m[x] %s\033[0m\n' "$*" >&2; exit 1; }

[ "$(id -u)" -eq 0 ] || die "请用 root 执行：sudo bash server-deploy.sh"

# ---------- 0. 环境准备 ----------
say "0/5 释放 apt 锁 / 准备 swap"
systemctl stop unattended-upgrades unattended-upgrades.service apt-daily.timer apt-daily-upgrade.timer 2>/dev/null
pkill -f unattended-upgr 2>/dev/null
sleep 3
dpkg --configure -a >/dev/null 2>&1 || true

if ! swapon --show 2>/dev/null | grep -q swap; then
  (fallocate -l 2G /swapfile 2>/dev/null || dd if=/dev/zero of=/swapfile bs=1M count=2048 status=none) 2>/dev/null
  chmod 600 /swapfile 2>/dev/null
  mkswap -q /swapfile >/dev/null 2>&1 && swapon /swapfile 2>/dev/null && echo "   已添加 2G swap"
else
  echo "   swap 已存在，跳过"
fi

# ---------- 1. 依赖 ----------
say "1/5 检查 JDK17 / Maven / unzip"
need=0
for c in java mvn unzip curl; do
  command -v "$c" >/dev/null 2>&1 || need=1
done
if [ "$need" = "1" ]; then
  echo "   缺少组件，开始安装（1-2 分钟）..."
  export DEBIAN_FRONTEND=noninteractive
  apt-get -o DPkg::Lock::Timeout=600 update -qq
  apt-get -o DPkg::Lock::Timeout=600 install -y -qq \
    openjdk-17-jdk-headless maven curl ca-certificates unzip || die "依赖安装失败"
else
  echo "   全部已安装：$(java -version 2>&1 | head -1)"
fi

# ---------- 2. Maven 国内镜像 ----------
say "2/5 配置阿里云 Maven 镜像"
mkdir -p /root/.m2
cat > /root/.m2/settings.xml <<'XML'
<?xml version="1.0" encoding="UTF-8"?>
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0">
  <mirrors>
    <mirror>
      <id>aliyun-central</id>
      <name>Aliyun Central</name>
      <url>https://maven.aliyun.com/repository/public</url>
      <mirrorOf>central</mirrorOf>
    </mirror>
  </mirrors>
</settings>
XML

# ---------- 3. 编译 ----------
say "3/5 编译打包（3-6 分钟，滚动日志属正常）"
cd "$SRC" || die "进入项目目录失败"
[ -f pom.xml ] || die "当前目录不是项目根目录（缺 pom.xml）"
MAVEN_OPTS="-Xmx700m" mvn -B -DskipTests package 2>&1 | tail -25
[ -f target/campus-trade.jar ] || die "编译失败：未生成 jar"
echo "   jar 大小：$(du -h target/campus-trade.jar | cut -f1)"

cp -f target/campus-trade.jar /root/campus-trade.jar || die "复制 jar 失败"
cp -f deploy/install.sh /root/install.sh || die "缺少 deploy/install.sh"
cp -f sql/campus_trade.sql /root/campus_trade.sql 2>/dev/null || warn "未找到 sql/campus_trade.sql"

# ---------- 4. 部署 ----------
say "4/5 安装数据库 / Redis / Nginx，启动应用"
cd /root && bash install.sh

# ---------- 5. 完成 ----------
say "5/5 部署完成"
IP=$(hostname -I 2>/dev/null | awk '{print $1}')
cat <<EOF

  访问地址 : http://${IP:-服务器公网IP}/
  管理员   : admin / 123456
  测试用户 : user01 / 123456

  查看状态 : systemctl status campus-trade
  实时日志 : journalctl -u campus-trade -f

EOF
