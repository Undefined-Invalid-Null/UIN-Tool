if __CHECKS__; then
  __MISSING_LINE__
  echo "UIN: installing graphical packages"
  pkg install -y x11-repo || { echo "UIN: pkg install x11-repo failed"; exit 20; }
  echo "UIN: pkg install xorg-server-xvfb x11vnc__DESKTOP_TERMUX_PKGS__"
  pkg install -y xorg-server-xvfb x11vnc__DESKTOP_TERMUX_PKGS__ \
    || { echo "UIN: pkg install failed"; exit 21; }
  echo "UIN: graphical packages ready"
else
  echo "UIN: graphical packages already installed"
fi

if ! command -v xdotool >/dev/null 2>&1; then
  echo "UIN: pkg install xdotool"
  pkg install -y xdotool >/dev/null 2>&1 || echo "UIN: xdotool unavailable"
fi

# xrdb 用于按分辨率写入 Xft.dpi；x11-repo 里有对应包，装不上就跳过。
if ! command -v xrdb >/dev/null 2>&1 && [ ! -f "${TMPDIR:-/tmp}/.uin-xrdb-tried" ]; then
  : > "${TMPDIR:-/tmp}/.uin-xrdb-tried" 2>/dev/null
  pkg install -y xorg-xrdb >/dev/null 2>&1 || echo "UIN: xorg-xrdb unavailable; high-DPI text may be smaller"
fi

__XTERM_TERMUX_INSTALL__
