__PROVISION_SCRIPT__

export DISPLAY=:__DISPLAY__
# Qt 程序不会读 Xft.dpi，单独用 QT_FONT_DPI 跟随分辨率，避免高分辨率下字变小。
export QT_FONT_DPI=__DPI__

# Termux 用 $TMPDIR（$PREFIX/tmp），Debian/proot 用 /tmp；两边都清一遍
for d in /tmp "$TMPDIR"; do
  [ -n "$d" ] || continue
  mkdir -p "$d/.X11-unix" 2>/dev/null
  chmod 1777 "$d/.X11-unix" 2>/dev/null
  rm -f "$d/.X11-unix/X__DISPLAY__" "$d/.X__DISPLAY__-lock" 2>/dev/null
done

export XDG_RUNTIME_DIR="${TMPDIR:-/tmp}/runtime-root"
mkdir -p "$XDG_RUNTIME_DIR" 2>/dev/null
chmod 700 "$XDG_RUNTIME_DIR" 2>/dev/null

# 会话环境快照：程序面板里再起的程序通过它拿到同一个 DISPLAY 和 XDG_RUNTIME_DIR。
# 完整桌面还会把 DBUS_SESSION_BUS_ADDRESS 等追加进来，避免 GTK / XFCE 程序
# 因为找不到会话总线而启动后立即退出（表现就是「点了没反应」）。
uin_env_file="${TMPDIR:-/tmp}/.uin-session-env-__DISPLAY__"
{
  echo "export DISPLAY=:__DISPLAY__"
  echo "export XDG_RUNTIME_DIR='${XDG_RUNTIME_DIR}'"
  echo "export QT_FONT_DPI=__DPI__"
} >"$uin_env_file" 2>/dev/null

# Termux 没有 /tmp，日志落到 $TMPDIR；proot 里 /tmp 可写就仍用 /tmp
logdir=/tmp
if [ ! -d /tmp ] || [ ! -w /tmp ]; then logdir="${TMPDIR:-/data/local/tmp}"; fi

echo "UIN: starting Xvfb on :__DISPLAY__ (__WIDTH__x__HEIGHT__)"
Xvfb :__DISPLAY__ -screen 0 __WIDTH__x__HEIGHT__x24 -dpi __DPI__ -nolisten tcp >"$logdir/uin-xvfb.log" 2>&1 &
xvfb=$!

start_vnc() {
  x11vnc -display :__DISPLAY__ -localhost -rfbport __PORT__ -nopw -forever -shared \
    -noxdamage -norc -quiet -wait 10 -defer 10 -logfile "$logdir/uin-x11vnc.log" "$@" &
  vnc=$!
}

# Xvfb 在 proot 里可能要 1-2 秒才接连接；x11vnc 起不来就重试，
# 第 5 次起带 -noshm（部分设备 /dev/shm 不可用）。
attempt=0
while [ $attempt -lt 10 ]; do
  echo "UIN: starting x11vnc on port __PORT__ (attempt $((attempt + 1)))"
  if [ $attempt -ge 5 ]; then start_vnc -noshm; else start_vnc; fi
  sleep 1
  if kill -0 $vnc 2>/dev/null; then break; fi
  attempt=$((attempt + 1))
done

if ! kill -0 $vnc 2>/dev/null; then
  echo "UIN: x11vnc failed"
  tail -5 "$logdir/uin-x11vnc.log" 2>/dev/null
  kill $xvfb 2>/dev/null
  exit 23
fi

# 让 GTK / Qt 按与分辨率匹配的 DPI 渲染：换到更高分辨率时窗口和文字保持
# 同样的物理大小，只是像素更多、更清晰，而不是整块界面越换越小。
if command -v xrdb >/dev/null 2>&1; then
  printf 'Xft.dpi: __DPI__\n' | xrdb -merge >/dev/null 2>&1 || true
fi

echo "UIN: session ready display=:__DISPLAY__ port=__PORT__"

__MAIN_COMMAND_BLOCK__

kill $vnc $xvfb 2>/dev/null
rm -f "$uin_env_file" 2>/dev/null
wait 2>/dev/null
exit $rc
