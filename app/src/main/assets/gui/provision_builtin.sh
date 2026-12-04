if __CHECKS__; then
  __MISSING_LINE__
  echo "UIN: installing graphical packages"

  echo "UIN: creating new apt sources.list with mirror mirrors.ustc.edu.cn"
  echo "deb http://mirrors.ustc.edu.cn/debian/ trixie main contrib non-free non-free-firmware" > /etc/apt/sources.list
  echo "deb http://mirrors.ustc.edu.cn/debian/ trixie-updates main contrib non-free non-free-firmware" >> /etc/apt/sources.list
  echo "deb http://mirrors.ustc.edu.cn/debian/ trixie-backports main contrib non-free non-free-firmware" >> /etc/apt/sources.list
  echo "deb http://mirrors.ustc.edu.cn/debian-security/ trixie-security main contrib non-free non-free-firmware" >> /etc/apt/sources.list

  echo "UIN: running apt-get update"
  export DEBIAN_FRONTEND=noninteractive
  apt-get -o Acquire::Retries=3 update || { echo "UIN: initial apt-get update failed"; exit 20; }

  echo "UIN: Starting pre-installation cleanup and state-fix..."
  
  echo "UIN: [1/5] Force removing apt/dpkg locks"
  rm -f /var/lib/dpkg/lock* /var/cache/apt/archives/lock

  echo "UIN: [2/5] Removing stale dpkg journal and broken status backup"
  rm -rf /var/lib/dpkg/updates/* 2>/dev/null || true
  rm -f /var/lib/dpkg/status-old 2>/dev/null || true

  echo "UIN: [3/5] Verifying hardlink emulation (link2symlink)"
  # Android 私有目录 link(2) 返回 EPERM；proot 必须带 -l 才能让 dpkg 生成 status-old。
  # 这里用临时文件自检，避免 status 本身缺失时误报。
  : > /var/lib/dpkg/.uin_linktest_src
  if ln /var/lib/dpkg/.uin_linktest_src /var/lib/dpkg/.uin_linktest 2>/dev/null; then
    echo "UIN: hardlink OK (native or emulated)"
  else
    echo "UIN: WARNING: hardlink failed; proot link2symlink may be disabled"
  fi
  rm -f /var/lib/dpkg/.uin_linktest /var/lib/dpkg/.uin_linktest_src

  echo "UIN: [4/5] Forcing dpkg reconfiguration"
  dpkg --configure -a || echo "UIN: dpkg --configure -a returned non-zero"

  echo "UIN: [5/5] Forcing dependency fix"
  apt-get -f install -y || echo "UIN: apt-get -f install returned non-zero"

  echo "UIN: Pre-installation steps finished. Attempting main installation..."

  install_gui_pkgs() {
    apt-get install -y --no-install-recommends \
      -o Acquire::Retries=3 \
      -o Dpkg::Options::=--force-confdef \
      -o Dpkg::Options::=--force-confold \
      xvfb x11vnc xdotool xterm xfonts-base x11-xserver-utils fonts-dejavu-core fonts-wqy-microhei__DESKTOP_DEB_PKGS__
  }

  if ! install_gui_pkgs; then
    echo "UIN: main installation failed, running one more repair + retry..."
    rm -f /var/lib/dpkg/lock* /var/cache/apt/archives/lock
    dpkg --configure -a || true
    apt-get -f install -y || true
    install_gui_pkgs || { echo "UIN: Main installation failed even after retry. See logs for details."; exit 21; }
  fi
  
  echo "UIN: graphical packages ready"
else
  echo "UIN: graphical packages already installed"
fi

# 老容器可能只装了 xterm 而没装 X11 基础字体，xterm 会报 cannot load font 后直接退出。
# 这里单独补一次，避免用户必须先删容器重装。
if [ ! -d /usr/share/fonts/X11/misc ] || [ -z "$(ls -A /usr/share/fonts/X11/misc 2>/dev/null)" ]; then
  echo "UIN: installing X11 base fonts for xterm"
  DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends xfonts-base \
    || echo "UIN: xfonts-base install failed"
fi
