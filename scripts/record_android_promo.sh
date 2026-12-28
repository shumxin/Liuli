#!/usr/bin/env bash
# Liuli Android 60fps 宣传视频一键录制脚本
# 功能：自动开启/恢复 System UI Demo Mode -> scrcpy 24M 60fps 真机采集 -> ffmpeg 转 CFR 60fps 剪辑母片（可选输出 GitHub 轻量版）

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

# 默认参数
SERIAL=""
OUTPUT_DIR="${REPO_ROOT}/captures"
CLIP_NAME="liuli_$(date +%Y%m%d_%H%M%S)"
BITRATE="24M"
FPS="60"
CODEC="h264"
SHOW_TOUCHES=0
DEMO_MODE=1
KEEP_RAW=0
EXPORT_GITHUB=0
BENCHMARK_CASE=""
CLOCK_TIME="1030"

usage() {
  cat <<'EOF'
用法: ./scripts/record_android_promo.sh [选项] [片段名称]

选项:
  -s, --serial <id>       指定 Android 设备序列号（仅连接一台设备时自动检测）
  -o, --out-dir <dir>     输出目录（默认: captures/，已在 .gitignore 中忽略）
  -n, --name <name>       输出文件名前缀（默认: liuli_YYYYMMDD_HHMMSS）
  -b, --bitrate <rate>    scrcpy 录制码率（默认: 24M）
  -f, --fps <fps>         目标帧率与 CFR 输出帧率（默认: 60）
      --codec <codec>     scrcpy 编码器: h264 | h265（默认: h264）
      --touches           开启系统触控小白点（默认关闭，建议仅在拖拽演示镜头开启）
      --no-demo           不启用 System UI Demo Mode（保留真实状态栏）
      --clock <HHMM>      Demo Mode 状态栏时间（默认: 1030）
      --benchmark <case>  录制前直达 LiuliBenchmarkLab 压测场景
                          （如 scrolling_glass_list / heavy_frost / interactive_lens / glass_matrix）
      --github            额外导出一份适合嵌入 GitHub README 的轻量版（720p 60fps）
      --keep-raw          保留原始 scrcpy VFR 录屏文件
  -h, --help              显示此帮助信息

示例:
  ./scripts/record_android_promo.sh nav_lens_closeup
  ./scripts/record_android_promo.sh --touches button_drag
  ./scripts/record_android_promo.sh --benchmark scrolling_glass_list --github bench_scroll
EOF
}

log() {
  printf '\033[1;36m[liuli-rec]\033[0m %s\n' "$*"
}

warn() {
  printf '\033[1;33m[liuli-rec]\033[0m %s\n' "$*" >&2
}

err() {
  printf '\033[1;31m[liuli-rec]\033[0m %s\n' "$*" >&2
  exit 1
}

# 解析参数
while [[ $# -gt 0 ]]; do
  case "$1" in
    -s|--serial)
      SERIAL="${2:-}"
      shift 2
      ;;
    -o|--out-dir)
      OUTPUT_DIR="${2:-}"
      shift 2
      ;;
    -n|--name)
      CLIP_NAME="${2:-}"
      shift 2
      ;;
    -b|--bitrate)
      BITRATE="${2:-}"
      shift 2
      ;;
    -f|--fps)
      FPS="${2:-}"
      shift 2
      ;;
    --codec)
      CODEC="${2:-}"
      shift 2
      ;;
    --touches)
      SHOW_TOUCHES=1
      shift
      ;;
    --no-demo)
      DEMO_MODE=0
      shift
      ;;
    --clock)
      CLOCK_TIME="${2:-1030}"
      shift 2
      ;;
    --benchmark)
      BENCHMARK_CASE="${2:-}"
      shift 2
      ;;
    --github)
      EXPORT_GITHUB=1
      shift
      ;;
    --keep-raw)
      KEEP_RAW=1
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    -*)
      err "未知参数: $1（使用 -h 查看帮助）"
      ;;
    *)
      CLIP_NAME="$1"
      shift
      ;;
  esac
done

# 检查依赖
command -v adb >/dev/null 2>&1 || err "未找到 adb，请先安装 Android Platform Tools。"
command -v scrcpy >/dev/null 2>&1 || err "未找到 scrcpy，请运行: brew install scrcpy"
HAS_FFMPEG=1
if ! command -v ffmpeg >/dev/null 2>&1; then
  HAS_FFMPEG=0
  warn "未找到 ffmpeg，将跳过 CFR 60fps 转码，仅保留原始录屏（建议运行: brew install ffmpeg）。"
fi

# 自动检测设备序列号
if [[ -z "${SERIAL}" ]]; then
  DEVICES=()
  while IFS= read -r dev; do
    [[ -n "${dev}" ]] && DEVICES+=("${dev}")
  done < <(adb devices | awk 'NR>1 && $2=="device" {print $1}')
  if [[ ${#DEVICES[@]} -eq 0 ]]; then
    err "未检测到已授权的 Android 设备，请检查 USB 调试连接。"
  elif [[ ${#DEVICES[@]} -gt 1 ]]; then
    warn "检测到多台 Android 设备，请使用 -s <serial> 指定："
    printf '  - %s\n' "${DEVICES[@]}" >&2
    exit 1
  fi
  SERIAL="${DEVICES[0]}"
fi

ADB=(adb -s "${SERIAL}")
DEMO_ENTERED=0

cleanup() {
  if [[ "${DEMO_ENTERED}" -eq 1 ]]; then
    log "恢复正常系统状态栏（退出 Demo Mode）..."
    "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null 2>&1 || true
    DEMO_ENTERED=0
  fi
}
trap cleanup EXIT

enable_demo_mode() {
  log "开启 System UI Demo Mode（时间 ${CLOCK_TIME} / 满电 / 满格 Wi-Fi / 隐藏通知）..."
  "${ADB[@]}" shell settings put global sysui_demo_allowed 1
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
  DEMO_ENTERED=1
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm "${CLOCK_TIME}" >/dev/null
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command network -e mobile hide >/dev/null
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command status -e volume hide >/dev/null
  "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
}

mkdir -p "${OUTPUT_DIR}"
RAW_FILE="${OUTPUT_DIR}/${CLIP_NAME}_raw.mp4"
CFR_FILE="${OUTPUT_DIR}/${CLIP_NAME}_cfr${FPS}.mp4"
GH_FILE="${OUTPUT_DIR}/${CLIP_NAME}_github.mp4"

log "目标设备: ${SERIAL}"
if [[ "${DEMO_MODE}" -eq 1 ]]; then
  enable_demo_mode
fi

if [[ -n "${BENCHMARK_CASE}" ]]; then
  log "拉起 Benchmark 场景: ${BENCHMARK_CASE}"
  "${ADB[@]}" shell am start -n io.github.shumxin.liuli.catalog/.MainActivity \
    --es benchmark_case "${BENCHMARK_CASE}" >/dev/null
  sleep 1
fi

SCRCPY_ARGS=(
  -s "${SERIAL}"
  --video-codec="${CODEC}"
  --video-bit-rate="${BITRATE}"
  --max-fps="${FPS}"
  --no-audio
  --record="${RAW_FILE}"
  --window-title="Liuli Promo Recorder (${SERIAL})"
)
if [[ "${SHOW_TOUCHES}" -eq 1 ]]; then
  SCRCPY_ARGS+=(--show-touches)
fi

log "开始录制（${BITRATE} / ${FPS}fps / ${CODEC}）..."
log "操作完成后，请关闭 scrcpy 窗口或按 Ctrl+C 结束录制并自动转码。"

# 允许 Ctrl+C 正常通知 scrcpy 写入 MP4 文件尾并继续执行后续转码
set +e
trap '' INT
scrcpy "${SCRCPY_ARGS[@]}"
SCRCPY_EXIT=$?
trap - INT
set -e

if [[ ! -s "${RAW_FILE}" ]]; then
  err "录制文件为空或未生成（scrcpy 退出码: ${SCRCPY_EXIT}）。"
fi

log "原始录屏已保存: ${RAW_FILE}"

if [[ "${HAS_FFMPEG}" -eq 1 ]]; then
  log "正在转换为固定帧率 CFR ${FPS}fps 剪辑母片（CRF 16 / yuv420p）..."
  ffmpeg -y -loglevel warning -stats \
    -i "${RAW_FILE}" \
    -vf "fps=${FPS}" \
    -r "${FPS}" \
    -c:v libx264 -preset slow -crf 16 -pix_fmt yuv420p \
    -movflags +faststart \
    -an \
    "${CFR_FILE}"

  CFR_SIZE="$(du -h "${CFR_FILE}" | awk '{print $1}')"
  log "CFR ${FPS}fps 母片已生成: ${CFR_FILE}（${CFR_SIZE}）"

  if [[ "${EXPORT_GITHUB}" -eq 1 ]]; then
    log "正在导出 GitHub README 轻量版（720p ${FPS}fps / CRF 23）..."
    ffmpeg -y -loglevel warning -stats \
      -i "${CFR_FILE}" \
      -vf "scale='min(720,iw)':-2,fps=${FPS}" \
      -r "${FPS}" \
      -c:v libx264 -preset slow -crf 23 -pix_fmt yuv420p \
      -movflags +faststart \
      -an \
      "${GH_FILE}"
    GH_SIZE="$(du -h "${GH_FILE}" | awk '{print $1}')"
    log "GitHub 轻量版已生成: ${GH_FILE}（${GH_SIZE}）"
  fi

  if [[ "${KEEP_RAW}" -eq 0 ]]; then
    rm -f "${RAW_FILE}"
  fi
fi

log "全部完成！"
