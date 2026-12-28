#!/usr/bin/env bash
# Liuli Android 全自动分镜批量录制脚本
# 一键驱动 PromoDirector 依次演绎 5 个分镜，自动监听 SCENE_DONE 优雅停录并转 CFR 60fps 母片

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

SERIAL=""
OUTPUT_DIR="${REPO_ROOT}/captures/promo"
BITRATE="24M"
FPS="60"
CODEC="h264"
DEMO_MODE=1
KEEP_RAW=0
EXPORT_GITHUB=0
CLOCK_TIME="1030"
SCENE_TIMEOUT_SEC=65

ALL_SCENES=(
  "scene_01_intro"
  "scene_02_buttons"
  "scene_03_lens"
  "scene_04_overlays"
  "scene_05_sweep"
)
SELECTED_SCENES=()

usage() {
  cat <<'EOF'
用法: ./scripts/record_all_promo_scenes.sh [选项] [分镜ID ...]

默认按顺序自动录制全部 5 个高密度交互分镜（或直接传 promo_reel 录一镜到底融合转场全片）:
  scene_01_intro      (首页滚动 + 深浅色切换 + LiuliNavBar 晶体透镜搓动)
  scene_02_buttons    (Aurora 极光底 LiuliButton 按压光晕/拖拽形变 -> LiuliActionButton 水滴融合)
  scene_03_lens       (LiuliTabs 游走透镜 -> LiuliSwitch 1.55× 放大镜跨轨 -> LiuliSlider 宽域折射滑块)
  scene_04_overlays   (LiuliSelect 拉伸展开 -> LiuliDialog 弹窗 -> LiuliToast 堆叠展开 -> LiuliCarousel 轮播)
  scene_05_sweep      (压轴 LiuliSweep：Pay now 全屏绿色畸变光环 + Play 全屏极光方向光浪)
  promo_reel          (一镜到底：全部核心控件交互 + 无缝融合转场 + Sweep 压轴收尾)

选项:
  -s, --serial <id>     指定 Android 设备序列号（单设备自动检测）
  -o, --out-dir <dir>   输出目录（默认: captures/promo）
  -b, --bitrate <rate>  scrcpy 码率（默认: 24M）
  -f, --fps <fps>       采集与 CFR 目标帧率（默认: 60）
      --codec <codec>   scrcpy 编码器: h264 | h265（默认: h264）
      --no-demo         不启用 System UI Demo Mode
      --clock <HHMM>    Demo Mode 时间（默认: 1030）
      --github          每个分镜额外导出 720p 60fps GitHub 轻量版
      --keep-raw        保留原始 VFR MKV 录屏文件
  -h, --help            显示帮助

示例:
  ./scripts/record_all_promo_scenes.sh
  ./scripts/record_all_promo_scenes.sh scene_03_lens scene_05_sweep
  ./scripts/record_all_promo_scenes.sh promo_reel
EOF
}

log() {
  printf '\033[1;36m[liuli-promo]\033[0m %s\n' "$*"
}

warn() {
  printf '\033[1;33m[liuli-promo]\033[0m %s\n' "$*" >&2
}

err() {
  printf '\033[1;31m[liuli-promo]\033[0m %s\n' "$*" >&2
  exit 1
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    -s|--serial) SERIAL="${2:-}"; shift 2 ;;
    -o|--out-dir) OUTPUT_DIR="${2:-}"; shift 2 ;;
    -b|--bitrate) BITRATE="${2:-}"; shift 2 ;;
    -f|--fps) FPS="${2:-}"; shift 2 ;;
    --codec) CODEC="${2:-}"; shift 2 ;;
    --no-demo) DEMO_MODE=0; shift ;;
    --clock) CLOCK_TIME="${2:-1030}"; shift 2 ;;
    --github) EXPORT_GITHUB=1; shift ;;
    --keep-raw) KEEP_RAW=1; shift ;;
    -h|--help) usage; exit 0 ;;
    -*) err "未知参数: $1（使用 -h 查看帮助）" ;;
    *) SELECTED_SCENES+=("$1"); shift ;;
  esac
done

if [[ ${#SELECTED_SCENES[@]} -eq 0 ]]; then
  SELECTED_SCENES=("${ALL_SCENES[@]}")
fi

command -v adb >/dev/null 2>&1 || err "未找到 adb。"
command -v scrcpy >/dev/null 2>&1 || err "未找到 scrcpy，请运行: brew install scrcpy"
HAS_FFMPEG=1
if ! command -v ffmpeg >/dev/null 2>&1; then
  HAS_FFMPEG=0
  warn "未找到 ffmpeg，将跳过 CFR 60fps 转码（建议运行: brew install ffmpeg）。"
fi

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
CURRENT_SCRCPY_PID=""

stop_scrcpy_gracefully() {
  local pid="$1"
  if [[ -z "${pid}" ]] || ! kill -0 "${pid}" 2>/dev/null; then
    return 0
  fi
  # 配合 set -m 启动，scrcpy 会正常接收 SIGINT 并写入文件尾后优雅退出
  kill -INT "${pid}" 2>/dev/null || true
  local waited=0
  while kill -0 "${pid}" 2>/dev/null && [[ ${waited} -lt 16 ]]; do
    sleep 0.25
    waited=$((waited + 1))
  done
  if kill -0 "${pid}" 2>/dev/null; then
    kill -TERM "${pid}" 2>/dev/null || true
    waited=0
    while kill -0 "${pid}" 2>/dev/null && [[ ${waited} -lt 8 ]]; do
      sleep 0.25
      waited=$((waited + 1))
    done
  fi
  if kill -0 "${pid}" 2>/dev/null; then
    warn "scrcpy 未在预期时间内退出，强制结束进程（MKV 容器仍可安全转码）..."
    kill -KILL "${pid}" 2>/dev/null || true
  fi
  wait "${pid}" 2>/dev/null || true
}

cleanup() {
  if [[ -n "${CURRENT_SCRCPY_PID}" ]]; then
    stop_scrcpy_gracefully "${CURRENT_SCRCPY_PID}"
    CURRENT_SCRCPY_PID=""
  fi
  if [[ "${DEMO_ENTERED}" -eq 1 ]]; then
    log "恢复正常系统状态栏（退出 Demo Mode）..."
    "${ADB[@]}" shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null 2>&1 || true
    DEMO_ENTERED=0
  fi
}
trap cleanup EXIT

enable_demo_mode() {
  log "开启 System UI Demo Mode（${CLOCK_TIME} / 满电 / 满格 Wi-Fi / 隐藏通知）..."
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

wait_for_scene_done() {
  local scene_id="$1"
  local start_ts
  start_ts="$(date +%s)"
  local started_logged=0

  while true; do
    local log_out
    log_out="$("${ADB[@]}" logcat -d -s LiuliPromo:I 2>/dev/null || true)"
    if [[ "${started_logged}" -eq 0 && "${log_out}" == *"SCENE_START:${scene_id}"* ]]; then
      log "  -> 检测到动作开始 (SCENE_START:${scene_id})，等待自动演绎完成..."
      started_logged=1
    fi
    if [[ "${log_out}" == *"SCENE_DONE:${scene_id}"* ]]; then
      log "  -> 检测到动作完成 (SCENE_DONE:${scene_id})"
      return 0
    fi
    local now_ts
    now_ts="$(date +%s)"
    if [[ $((now_ts - start_ts)) -ge ${SCENE_TIMEOUT_SEC} ]]; then
      warn "  -> 等待 SCENE_DONE:${scene_id} 超时（${SCENE_TIMEOUT_SEC}s），继续收尾当前分镜。"
      if [[ "${started_logged}" -eq 0 ]]; then
        warn "  -> 未收到 SCENE_START，请确认设备已安装最新版 Catalog APK 且处于亮屏解锁状态。"
      fi
      return 0
    fi
    sleep 0.5
  done
}

mkdir -p "${OUTPUT_DIR}"
log "目标设备: ${SERIAL}"
log "准备依次自动录制 ${#SELECTED_SCENES[@]} 个分镜 -> ${OUTPUT_DIR}"

if [[ "${DEMO_MODE}" -eq 1 ]]; then
  enable_demo_mode
fi

for scene in "${SELECTED_SCENES[@]}"; do
  log "========================================"
  log "开始录制分镜: ${scene}"

  # 使用 MKV 作为原始采集容器，流式写入帧簇，彻底避免 MP4 缺少 moov atom 的风险
  RAW_FILE="${OUTPUT_DIR}/${scene}_raw.mkv"
  CFR_FILE="${OUTPUT_DIR}/${scene}_cfr${FPS}.mp4"
  GH_FILE="${OUTPUT_DIR}/${scene}_github.mp4"
  SCRCPY_LOG="${OUTPUT_DIR}/.${scene}_scrcpy.log"

  rm -f "${RAW_FILE}" "${SCRCPY_LOG}"
  "${ADB[@]}" logcat -c >/dev/null 2>&1 || true

  SCRCPY_ARGS=(
    -s "${SERIAL}"
    --video-codec="${CODEC}"
    --video-bit-rate="${BITRATE}"
    --max-fps="${FPS}"
    --no-audio
    --no-playback
    --record="${RAW_FILE}"
  )
  # 按钮拖拽物理镜头默认显示触控点，透镜特写关闭触控点避免遮挡折射中心
  if [[ "${scene}" == "scene_02_buttons" ]]; then
    SCRCPY_ARGS+=(--show-touches)
  fi

  log "  -> 启动 scrcpy 后台录屏（${BITRATE} / ${FPS}fps / MKV）..."
  set -m
  scrcpy "${SCRCPY_ARGS[@]}" >"${SCRCPY_LOG}" 2>&1 &
  CURRENT_SCRCPY_PID=$!
  set +m
  sleep 0.8

  if ! kill -0 "${CURRENT_SCRCPY_PID}" 2>/dev/null; then
    warn "scrcpy 启动失败，日志如下："
    cat "${SCRCPY_LOG}" >&2 || true
    CURRENT_SCRCPY_PID=""
    continue
  fi

  log "  -> 拉起 MainActivity（promo_scene=${scene}）..."
  "${ADB[@]}" shell am start -W -S \
    -n io.github.shumxin.liuli.catalog/.MainActivity \
    --es promo_scene "${scene}" >/dev/null

  wait_for_scene_done "${scene}"
  sleep 0.3

  log "  -> 停止 scrcpy 并封装录制文件..."
  stop_scrcpy_gracefully "${CURRENT_SCRCPY_PID}"
  CURRENT_SCRCPY_PID=""
  rm -f "${SCRCPY_LOG}"

  if [[ ! -s "${RAW_FILE}" ]]; then
    warn "分镜 ${scene} 未生成有效录屏文件，跳过转码。"
    continue
  fi

  if [[ "${HAS_FFMPEG}" -eq 1 ]]; then
    log "  -> 转码 CFR ${FPS}fps 母片: ${CFR_FILE}"
    ffmpeg -y -loglevel error \
      -i "${RAW_FILE}" \
      -vf "fps=${FPS}" \
      -r "${FPS}" \
      -c:v libx264 -preset slow -crf 16 -pix_fmt yuv420p \
      -movflags +faststart \
      -an \
      "${CFR_FILE}"

    CFR_SIZE="$(du -h "${CFR_FILE}" | awk '{print $1}')"
    log "完成: ${CFR_FILE}（${CFR_SIZE}）"

    if [[ "${EXPORT_GITHUB}" -eq 1 ]]; then
      ffmpeg -y -loglevel error \
        -i "${CFR_FILE}" \
        -vf "scale='min(720,iw)':-2,fps=${FPS}" \
        -r "${FPS}" \
        -c:v libx264 -preset slow -crf 23 -pix_fmt yuv420p \
        -movflags +faststart \
        -an \
        "${GH_FILE}"
      GH_SIZE="$(du -h "${GH_FILE}" | awk '{print $1}')"
      log "GitHub 轻量版: ${GH_FILE}（${GH_SIZE}）"
    fi

    if [[ "${KEEP_RAW}" -eq 0 ]]; then
      rm -f "${RAW_FILE}"
    fi
  fi
done

log "========================================"
log "全部所选分镜录制完成！输出目录: ${OUTPUT_DIR}"
