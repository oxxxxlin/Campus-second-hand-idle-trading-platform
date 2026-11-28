#!/usr/bin/env bash
# ===================================================================
# 一键部署脚本：本地打包 → 上传 → 重启 systemd 服务
# 用法：./deploy/post-deploy/deploy.sh  或  bash deploy/deploy.sh
# 前置：本机已配置 SSH 免密登录目标服务器；服务器已按 docs/Linux部署说明.md 初始化
# ===================================================================
set -euo pipefail

SERVER="${SERVER:-root@your-server-ip}"
REMOTE_DIR="${REMOTE_DIR:-/opt/campus-trade}"
JAR="target/campus-trade.jar"

echo "==> 1/4 打包"
mvn clean package -DskipTests

echo "==> 2/4 创建远程目录"
ssh "$SERVER" "mkdir -p ${REMOTE_DIR}/uploads ${REMOTE_DIR}/logs ${REMOTE_DIR}/docs"

echo "==> 3/4 上传 jar 与部署配置"
scp "$JAR" "$SERVER:${REMOTE_DIR}/campus-trade.jar"
scp deploy/nginx.conf deploy/campus-trade.service "$SERVER:${REMOTE_DIR}/"

echo "==> 4/4 重启服务"
ssh "$SERVER" "sudo systemctl restart campus-trade && sudo systemctl --no-pager status campus-trade | head -n 15"

echo "完成：http://$(echo "$SERVER" | cut -d@ -f2)/"
