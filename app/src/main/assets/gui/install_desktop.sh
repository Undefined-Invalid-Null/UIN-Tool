#!/bin/sh
# 安装「完整桌面」：由 GuiScripts.installDesktop() 填充包名后在容器里执行。
# 与首次安装图形组件共用同一套 dpkg 修复步骤，避免中断的 dpkg 状态卡住安装。

echo "UIN: installing desktop profile __PROFILE__"

export DEBIAN_FRONTEND=noninteractive

if [ "__BACKEND__" != "termux" ]; then
  if ! command -v apt-get >/dev/null 2>&1; then
    echo "UIN: this proot distro has no apt; full desktops need a Debian / Ubuntu based rootfs"
    exit 33
  fi
  echo "UIN: apt-get update"
  apt-get -o Acquire::Retries=3 update || echo "UIN: apt-get update failed; continuing"

  # 上一次安装被打断时，dpkg 会留下锁和半配置状态。
  rm -f /var/lib/dpkg/lock* /var/cache/apt/archives/lock 2>/dev/null
  dpkg --configure -a || true
  apt-get -f install -y || true

  echo "UIN: apt-get install __DEB_PACKAGES__"
  if ! apt-get install -y --no-install-recommends \
      -o Acquire::Retries=3 \
      -o Dpkg::Options::=--force-confdef \
      -o Dpkg::Options::=--force-confold \
      __DEB_PACKAGES__; then
    echo "UIN: desktop installation failed"
    exit 31
  fi
else
  # Termux 本机：桌面环境在 x11-repo 里。
  echo "UIN: pkg install x11-repo"
  pkg install -y x11-repo >/dev/null 2>&1 || true
  # 图标主题缺失时 xfce4-panel 会 abort（表现为黑屏），单独尽力装，失败不影响主安装。
  pkg install -y adwaita-icon-theme >/dev/null 2>&1 || true
  echo "UIN: pkg install __TERMUX_PACKAGES__"
  if ! pkg install -y __TERMUX_PACKAGES__; then
    echo "UIN: desktop installation failed"
    exit 32
  fi
fi

# 重建图标 / mime 缓存；缺 loaders.cache 时 GTK 会把所有 PNG 图标当成未知格式。
if [ "__BACKEND__" != "termux" ]; then
  if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -f -t /usr/share/icons/Adwaita >/dev/null 2>&1 || true
  fi
  if command -v gdk-pixbuf-query-loaders >/dev/null 2>&1; then
    gdk-pixbuf-query-loaders --update-cache >/dev/null 2>&1 || true
    for d in /usr/lib/*/gdk-pixbuf-2.0/2.10.0; do
      [ -d "$d" ] || continue
      gdk-pixbuf-query-loaders > "$d/loaders.cache" 2>/dev/null || true
    done
  fi
  command -v update-mime-database >/dev/null 2>&1 && \
    update-mime-database /usr/share/mime >/dev/null 2>&1 || true
else
  if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -f -t "$PREFIX/share/icons/Adwaita" >/dev/null 2>&1 || true
  fi
  if command -v gdk-pixbuf-query-loaders >/dev/null 2>&1; then
    for d in "$PREFIX"/lib/gdk-pixbuf-2.0/2.10.0; do
      [ -d "$d" ] || continue
      gdk-pixbuf-query-loaders > "$d/loaders.cache" 2>/dev/null || true
    done
  fi
fi

echo "UIN: desktop profile __PROFILE__ ready"
exit 0
