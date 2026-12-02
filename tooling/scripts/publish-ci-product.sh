#!/usr/bin/env bash
# Publish one CI product: artifacts on ci-dist + metadata on updates/ci.
#
# Usage:
#   publish-ci-product.sh module|app|daemon
#
# Env (by product):
#   module: MODULE_VERSION MODULE_CODE
#   app:    APP_VERSION APP_CODE
#   daemon: DAEMON_VERSION DAEMON_CODE (+ binaries in module/bin)
#   GITHUB_TOKEN GITHUB_REPOSITORY GITHUB_SHA
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"

PRODUCT="${1:?module|app|daemon}"
OWNER_REPO="${GITHUB_REPOSITORY:-Eikeitsu/QSC-Battery}"
# 设备侧 curl 常打不开 raw.githubusercontent.com；CI 元数据 URL 统一走 jsDelivr
CI_CDN="https://cdn.jsdelivr.net/gh/${OWNER_REPO}@ci-dist"
SHA="${GITHUB_SHA:-unknown}"

chmod +x tooling/scripts/publish-ci-dist.sh tooling/scripts/publish-updates.sh

case "$PRODUCT" in
  module)
    : "${MODULE_VERSION:?}" "${MODULE_CODE:?}"
    tooling/scripts/publish-ci-dist.sh --component module "$MODULE_VERSION"
    tooling/scripts/publish-updates.sh ci \
      --state-key module \
      --source-sha "$SHA" \
      --module-version "$MODULE_VERSION" \
      --module-code "$MODULE_CODE" \
      --module-zip-url "${CI_CDN}/module/QSC-Battery-full.zip" \
      --module-changelog "https://github.com/${OWNER_REPO}/commit/${SHA}"
    ;;
  app)
    : "${APP_VERSION:?}" "${APP_CODE:?}"
    tooling/scripts/publish-ci-dist.sh --component app "$APP_VERSION"
    tooling/scripts/publish-updates.sh ci \
      --state-key app \
      --source-sha "$SHA" \
      --app-version "$APP_VERSION" \
      --app-code "$APP_CODE" \
      --app-apk-url "${CI_CDN}/app/QSC-Battery.apk" \
      --app-changelog "https://github.com/${OWNER_REPO}/commit/${SHA}"
    ;;
  daemon)
    : "${DAEMON_VERSION:?}" "${DAEMON_CODE:?}"
    # 守护独立版本线：sidecar 供安装/打包读取，不碰 module.prop
    {
      echo "version=$DAEMON_VERSION"
      echo "versionCode=$DAEMON_CODE"
    } >module/bin/qscd.version
    export DAEMON_VERSION DAEMON_CODE
    tooling/scripts/publish-ci-dist.sh --component qscd "$DAEMON_VERSION"
    DDIR="$(mktemp -d)"
    cp module/bin/qscd-arm64 "$DDIR/qscd-rust-arm64"
    cp module/bin/qscd-arm "$DDIR/qscd-rust-arm"
    cp module/bin/qscdc-arm64 "$DDIR/qscd-c-arm64"
    cp module/bin/qscdc-arm "$DDIR/qscd-c-arm"
    cp -f module/bin/qscd.version "$DDIR/qscd.version" 2>/dev/null || true
    tooling/scripts/publish-updates.sh ci \
      --state-key daemon \
      --source-sha "$SHA" \
      --daemon-version "$DAEMON_VERSION" \
      --daemon-code "$DAEMON_CODE" \
      --daemon-base-url "${CI_CDN}/qscd" \
      --daemon-dir "$DDIR" \
      --daemon-rust-built "${RUST_BUILT:-1}" \
      --daemon-c-built "${C_BUILT:-1}"
    rm -rf "$DDIR"
    ;;
  *)
    echo "usage: publish-ci-product.sh module|app|daemon" >&2
    exit 1
    ;;
esac

echo "CI product publish done: $PRODUCT"
