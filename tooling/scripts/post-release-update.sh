#!/usr/bin/env bash
# 发版后回写主分支：changelog / update.json / module.prop / Pages zip / qscd / apk
# 环境变量：RAW CODE TAG DEFAULT_BRANCH PAGES_BASE ZIP（可选，默认按 RAW 推导）
# 可选：PUBLISH_ZIPS / PUBLISH_BINS_RUST / PUBLISH_BINS_C / PUBLISH_APK（默认 true）
set -euo pipefail

RAW="${RAW:?}"
CODE="${CODE:?}"
TAG="${TAG:?}"
DEFAULT_BRANCH="${DEFAULT_BRANCH:?}"
PAGES_BASE="${PAGES_BASE:-https://eikeitsu.github.io/QSC-Battery}"
PUBLISH_ZIPS="${PUBLISH_ZIPS:-true}"
PUBLISH_BINS_RUST="${PUBLISH_BINS_RUST:-true}"
PUBLISH_BINS_C="${PUBLISH_BINS_C:-true}"
PUBLISH_APK="${PUBLISH_APK:-true}"
# 兼容旧环境变量名
if [ -n "${PUBLISH_BINS:-}" ]; then
  PUBLISH_BINS_RUST="${PUBLISH_BINS}"
  PUBLISH_BINS_C="${PUBLISH_BINS}"
fi
# update.json 指向 full 变体（双守护 + WebUI；体积更大但开箱即用）
ZIP="${ZIP:-QSC-Battery_v${RAW}-full.zip}"
# 发布哪些变体的 zip 到 Pages（第一个即 update.json 指向的那个）
VARIANT_ZIPS=(
  "QSC-Battery_v${RAW}-full.zip"
  "QSC-Battery_v${RAW}-rust.zip"
  "QSC-Battery_v${RAW}-c.zip"
  "QSC-Battery_v${RAW}-sh.zip"
  "QSC-Battery_v${RAW}-lite.zip"
)

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git fetch origin "$DEFAULT_BRANCH"
git checkout -B "$DEFAULT_BRANCH" "origin/$DEFAULT_BRANCH"
git fetch --tags --force

python3 tooling/scripts/promote-changelog.py "$RAW" changelog.md

if grep -Fxq "## ${RAW}" changelog.md 2>/dev/null; then
  echo "changelog.md 已有 ${RAW}（含手写 Unreleased 提升），不再用 git log 覆盖"
  : >.release-notes.md
else
  PREV_TAG="$(git tag --sort=-v:refname | grep -Fxv "$TAG" | head -n 1 || true)"
  if [ -n "$PREV_TAG" ]; then
    RANGE="${PREV_TAG}..${TAG}"
  else
    RANGE="${TAG}"
  fi
  git log --pretty=format:'- %s' --no-merges "$RANGE" >.release-notes.md
  if [ ! -s .release-notes.md ]; then
    echo "- 发布 ${TAG}" >.release-notes.md
  fi
fi

# 无 zip 时仍可能用 notes 补 changelog；update.json / module.prop 仅在发布模块包时改
RAW="$RAW" CODE="$CODE" ZIP="$ZIP" PAGES_BASE="$PAGES_BASE" \
PUBLISH_ZIPS="$PUBLISH_ZIPS" python3 - <<'PY'
import json, os, pathlib

notes = pathlib.Path(".release-notes.md").read_text(encoding="utf-8").strip()
raw = os.environ["RAW"]
publish_zips = os.environ.get("PUBLISH_ZIPS", "true") == "true"
if publish_zips:
    code = int(os.environ["CODE"])
    zip_name = os.environ["ZIP"]
    pages = os.environ["PAGES_BASE"]
    data = {
        "version": raw,
        "versionCode": code,
        "zipUrl": f"{pages}/releases/{zip_name}",
        "changelog": f"{pages}/changelog.md",
    }
    text = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
    pathlib.Path("update.json").write_text(text, encoding="utf-8")
    pathlib.Path("docs/public").mkdir(parents=True, exist_ok=True)
    pathlib.Path("docs/public/update.json").write_text(text, encoding="utf-8")
    print(text)
else:
    print("skip update.json（发版未勾选 publish_zips）")

if notes:
    changelog_path = pathlib.Path("changelog.md")
    changelog = (
        changelog_path.read_text(encoding="utf-8").strip()
        if changelog_path.exists()
        else ""
    )
    section = f"## {raw}\n\n{notes}"
    if changelog.startswith("# Changelog"):
        header, _, rest = changelog.partition("\n")
        changelog = header + "\n\n" + section + ("\n\n" + rest.strip() if rest.strip() else "")
    else:
        changelog = section + ("\n\n" + changelog if changelog else "")
    changelog_path.write_text(changelog.rstrip() + "\n", encoding="utf-8")
PY
rm -f .release-notes.md

if [ "$PUBLISH_ZIPS" = "true" ]; then
  PROP="module/module.prop"
  sed -i "s/^version=.*/version=${RAW}/" "$PROP"
  sed -i "s/^versionCode=.*/versionCode=${CODE}/" "$PROP"
  if ! grep -q '^updateJson=' "$PROP"; then
    echo "updateJson=${PAGES_BASE}/update.json" >>"$PROP"
  else
    sed -i "s|^updateJson=.*|updateJson=${PAGES_BASE}/update.json|" "$PROP"
  fi
else
  echo "skip module.prop bump（发版未勾选 publish_zips）"
fi

mkdir -p docs/guide docs/public/qscd

# 守护二进制不入库（Pages 构建时从 GitHub Release 拉取）；这里只更新 manifest.json 供版本与 sha256 校验
# Rust / C 可分开发布：仅刷新勾选的一套 sha256，保留另一套已有记录
if [ "$PUBLISH_BINS_RUST" = "true" ] || [ "$PUBLISH_BINS_C" = "true" ]; then
  if [ "$PUBLISH_BINS_RUST" = "true" ]; then
    for f in module/bin/qscd-arm64 module/bin/qscd-arm; do
      [ -f "$f" ] || { echo "missing $f" >&2; exit 1; }
    done
  fi
  if [ "$PUBLISH_BINS_C" = "true" ]; then
    for f in module/bin/qscdc-arm64 module/bin/qscdc-arm; do
      [ -f "$f" ] || { echo "missing $f" >&2; exit 1; }
    done
  fi
  RAW="$RAW" CODE="$CODE" \
  PUBLISH_BINS_RUST="$PUBLISH_BINS_RUST" PUBLISH_BINS_C="$PUBLISH_BINS_C" \
  python3 - <<'PY'
import hashlib, json, os, pathlib

manifest_path = pathlib.Path("docs/public/qscd/manifest.json")
data = {}
if manifest_path.exists():
    try:
        data = json.loads(manifest_path.read_text(encoding="utf-8"))
    except Exception:
        data = {}

data["version"] = os.environ["RAW"]
data["versionCode"] = int(os.environ.get("CODE") or "0")

pairs = []
if os.environ.get("PUBLISH_BINS_RUST") == "true":
    pairs += [
        ("qscd-rust-arm64", pathlib.Path("module/bin/qscd-arm64")),
        ("qscd-rust-arm", pathlib.Path("module/bin/qscd-arm")),
    ]
if os.environ.get("PUBLISH_BINS_C") == "true":
    pairs += [
        ("qscd-c-arm64", pathlib.Path("module/bin/qscdc-arm64")),
        ("qscd-c-arm", pathlib.Path("module/bin/qscdc-arm")),
    ]

for key, src in pairs:
    data[key] = hashlib.sha256(src.read_bytes()).hexdigest()

manifest_path.write_text(
    json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
)
print(json.dumps(data, ensure_ascii=False, indent=2))
PY
else
  echo "skip Pages qscd manifest（发版未勾选 Rust/C 二进制）"
fi

if [ "$PUBLISH_APK" = "true" ]; then
  APK_NAME="QSC-Battery_v${RAW}.apk"
  RAW="$RAW" CODE="$CODE" PAGES_BASE="$PAGES_BASE" APK_NAME="$APK_NAME" python3 - <<'PY'
import json, os, pathlib

raw = os.environ["RAW"]
code = int(os.environ["CODE"])
pages = os.environ["PAGES_BASE"]
apk_name = os.environ["APK_NAME"]
apk_url = f"{pages}/releases/{apk_name}"
data = {
    "version": raw,
    "versionCode": code,
    "apkUrl": apk_url,
    "changelog": f"{pages}/changelog.md",
}
text = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
pathlib.Path("app-update.json").write_text(text, encoding="utf-8")
pathlib.Path("docs/public").mkdir(parents=True, exist_ok=True)
pathlib.Path("docs/public/app-update.json").write_text(text, encoding="utf-8")
print(text)
PY
else
  echo "skip Pages apk / app-update.json（发版未勾选 publish_apk）"
fi

# 文档站与 Pages 更新日志：public 保留双语全量（供管理器 update.json）；中英文文档站各只导出对应语言
python3 tooling/scripts/promote-changelog.py --export-docs changelog.md \
  docs/public/changelog.md
python3 tooling/scripts/promote-changelog.py --export-docs --lang zh changelog.md \
  docs/content/zh-cn/3.reference/2.changelog.md
python3 tooling/scripts/promote-changelog.py --export-docs --lang en changelog.md \
  docs/content/en/3.reference/2.changelog.md

git add docs/public/changelog.md docs/content/zh-cn/3.reference/2.changelog.md docs/content/en/3.reference/2.changelog.md changelog.md
if [ "$PUBLISH_ZIPS" = "true" ]; then
  git add update.json docs/public/update.json module/module.prop
fi
if [ "$PUBLISH_BINS_RUST" = "true" ] || [ "$PUBLISH_BINS_C" = "true" ]; then
  git add docs/public/qscd/manifest.json
fi
if [ "$PUBLISH_APK" = "true" ]; then
  git add app-update.json docs/public/app-update.json
fi
if git diff --cached --quiet; then
  echo "No changes to commit"
  exit 0
fi
git commit -m "chore: bump update.json to ${TAG} (versionCode ${CODE})"
git push origin "HEAD:${DEFAULT_BRANCH}"
# GITHUB_TOKEN 推送不会触发其它工作流，需显式拉起文档构建
gh workflow run build-docs.yml --ref "$DEFAULT_BRANCH"
