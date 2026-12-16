# UIN Tool User Guide

## Version Information

| Item | Info |
|------|------|
| Document Version | 8.3.0 |
| Corresponding App Version | v8.3.0 (Build 32) |
| Last Updated | December 13, 2026 |

---

## 📑 Table of Contents

### I. App Overview
- [1.1 Core Features](#11-core-features)
- [1.2 Plugin Type Comparison](#12-plugin-type-comparison)

### II. First Launch
- [2.1 Startup Flow](#21-startup-flow)
- [2.2 Permission Requests](#22-permission-requests)
- [2.3 Onboarding](#23-onboarding)

### III. Interface Navigation
- [3.1 Bottom Navigation Bar](#31-bottom-navigation-bar)
- [3.2 Development Page](#32-development-page)
- [3.3 Tools Page](#33-tools-page)
- [3.4 Repository Page](#34-repository-page)
- [3.5 Management Page](#35-management-page)

### IV. App Shortcuts
- [4.1 Shortcut List](#41-shortcut-list)
- [4.2 Usage](#42-usage)
- [4.3 Plugin Desktop Shortcuts](#43-plugin-desktop-shortcuts)

### V. Terminal Features (Based on PRoot)
- [5.1 Access Method](#51-access-method)
- [5.2 Terminal Features](#52-terminal-features)
- [5.3 Common Commands](#53-common-commands)
- [5.4 Terminal Settings](#54-terminal-settings)

### VI. Graphical Desktop (Xvfb + VNC)
- [6.1 Entry and Requirements](#61-entry-and-requirements)
- [6.2 First Launch and Installation](#62-first-launch-and-installation)
- [6.3 Two Modes](#63-two-modes)
- [6.4 Viewer Toolbar](#64-viewer-toolbar)
- [6.5 Gestures and Keyboard](#65-gestures-and-keyboard)
- [6.6 Installing a Full Desktop](#66-installing-a-full-desktop)
- [6.7 FAQ](#67-faq)

### VII. Auto Update
- [7.1 Startup Auto Detection](#71-startup-auto-detection)
- [7.2 Force Update Mechanism](#72-force-update-mechanism)
- [7.3 Update Options](#73-update-options)

### VIII. GitHub Acceleration
- [8.1 Access Method](#81-access-method)
- [8.2 Mirror Site Management](#82-mirror-site-management)
- [8.3 CDN Acceleration](#83-cdn-acceleration)
- [8.4 Save Settings](#84-save-settings)

### IX. Documentation Center
- [9.1 Access Method](#91-access-method)
- [9.2 Available Documents](#92-available-documents)

### X. Plugin Repository
- [10.1 Browse Plugins](#101-browse-plugins)
- [10.2 Search Plugins](#102-search-plugins)
- [10.3 Install Plugins](#103-install-plugins)

### XI. Plugin Management
- [11.1 Plugin Format](#111-plugin-format)
- [11.2 plugin.json Configuration](#112-pluginjson-configuration)
- [11.3 Import Plugins](#113-import-plugins)
- [11.4 Export Plugins](#114-export-plugins)
- [11.5 Uninstall Plugins](#115-uninstall-plugins)
- [11.6 Plugin Category Filtering](#116-plugin-category-filtering)
- [11.7 Add Desktop Shortcut (v5.4.0)](#117-add-desktop-shortcut-v540)

### XII. Plugin Development
- [12.1 Create Plugin](#121-create-plugin)
- [12.2 Wizard Step Description](#122-wizard-step-description)
- [12.3 Plugin Notice Feature](#123-plugin-notice-feature)
- [12.4 Web Plugin JavaScript API](#124-web-plugin-javascript-api)
- [12.5 Graphical Session API (x11)](#125-graphical-session-api-x11)
- [12.6 Plugin Data Persistent Storage](#126-plugin-data-persistent-storage)

### XIII. Plugin Runtime
- [13.1 Run Plugin](#131-run-plugin)
- [13.2 View Mode](#132-view-mode)
- [13.3 Search Plugins](#133-search-plugins)
- [13.4 Long Press Actions](#134-long-press-actions)
- [13.5 Backend Runtime Settings (Web + Backend / CUI Plugins)](#135-backend-runtime-settings-web--backend--cui-plugins)
- [13.6 Plugin Receives External Content (openWith Relay)](#136-plugin-receives-external-content-openwith-relay-new-in-v540)
- [13.7 Plugin Multi-Instance](#137-plugin-multi-instance-new-in-v540)

### XIV. Permission Management
- [14.1 App Permissions](#141-app-permissions)
- [14.2 App Permission List](#142-app-permission-list)
- [14.3 Plugin Security Model](#143-plugin-security-model-since-710)
- [14.4 Integrity Check](#144-integrity-check)
- [14.5 Shizuku/Dhizuku Permissions](#145-shizukudhizuku-permissions)

### XV. Backup & Restore
- [15.1 Create Backup](#151-create-backup)
- [15.2 Restore Backup](#152-restore-backup)
- [15.3 Manage Backup Files](#153-manage-backup-files)

### XVI. Runtime Logs & Development Tools
- [16.1 Entry Point](#161-entry-point)
- [16.2 Log Content](#162-log-content)
- [16.3 Log Location](#163-log-location)
- [16.4 Log Operations](#164-log-operations)
- [16.5 Developer Options](#165-developer-options)

### XVII. Desktop Widgets
- [17.1 3x3 List Widget](#171-3x3-list-widget)
- [17.2 1x1 Shortcut](#172-1x1-shortcut)

### XVIII. UI Personalization
- [18.1 Color Configuration (38+ Color Items)](#181-color-configuration-38-color-items)
- [18.2 Color Picker](#182-color-picker)
- [18.3 Shape Configuration](#183-shape-configuration)
- [18.4 Size Configuration](#184-size-configuration)
- [18.5 Font Configuration](#185-font-configuration)
- [18.6 Effects and Skin Configuration](#186-effects-and-skin-configuration)
- [18.7 Icon Tint Toggle](#187-icon-tint-toggle)
- [18.8 Configuration Operations](#188-configuration-operations)

### XIX. Code Editor
- [19.1 How to Open](#191-how-to-open)
- [19.2 Layout](#192-layout)
- [19.3 File Tree & Tabs](#193-file-tree--tabs)
- [19.4 Saving & File Access](#194-saving--file-access)
- [19.5 Find & Replace](#195-find--replace)
- [19.6 More Actions Menu](#196-more-actions-menu)
- [19.7 Hardware Keyboard Shortcuts](#197-hardware-keyboard-shortcuts)
- [19.8 Editor Settings](#198-editor-settings)
- [19.9 Syntax Highlighting](#199-syntax-highlighting)
- [19.10 Code Formatting](#1910-code-formatting)
- [19.11 Known Limitations](#1911-known-limitations)
- [19.12 Windowed Mode (Very Large Files)](#1912-windowed-mode-very-large-files)
- [19.13 Selection Menu: Open Link & Translate](#1913-selection-menu-open-link--translate)

### XX. Files
- [20.1 Layout](#201-layout)
- [20.2 Selection & Actions](#202-selection--actions)
- [20.3 Bookmarks & History](#203-bookmarks--history)
- [20.4 Left Sidebar](#204-left-sidebar)
- [20.5 Search](#205-search)
- [20.6 Archives](#206-archives)
- [20.7 Image Viewer](#207-image-viewer)
- [20.8 APK Info](#208-apk-info)
- [20.9 File Settings](#209-file-settings)
- [20.10 Open With](#2010-open-with)
- [20.11 Side-by-Side Compare](#2011-side-by-side-compare)

### XXI. FAQ
- [21.1 FAQ (Q1-Q35)](#211-faq-q1-q35)

### XXII. Contact Support
- [22.1 Contact Information](#221-contact-information)

---

## I. App Overview

UIN Tool is a lightweight plugin framework that lets you dynamically load and run third-party plugins on Android. It supports both **native plugins** (Java/Kotlin) and **Web plugins** (HTML/CSS/JS), with a built-in Linux terminal, backend runtime, and app permission management.

### 1.1 Core Features

| Feature Module | Description |
|----------------|-------------|
| Plugin System | Native (Java/Kotlin) and Web (HTML/CSS/JS) plugins |
| Data Persistence | Independent data/ directory per plugin, preserved on update |
| Terminal | Built-in Linux terminal powered by PRoot |
| Graphical Desktop | Xvfb + x11vnc inside the container, operated through the built-in VNC viewer; optional full XFCE / LXDE desktop |
| Backend Integration | Unified startup command mode, built-in Debian container/real Termux globally selectable |
| Container Runtime | Proot shared Debian container, backend and host isolated |
| Container Management | PRoot container install / import / export / rename / reset, default container switch, shared storage binding (entry inside "Backend Runtime Settings") |
| Plugin Repository | Browse, search, install from GitHub sources |
| Source Management | Add / remove third-party plugin sources; repository data is pulled and aggregated from each source's `source.json` index |
| Runtime Logs | View, export and clear logs from two sources (app log / logcat), including crash logs |
| Development Tools | Creation wizard, code editor (Sora Editor), template export |
| Permission Management | View and request Android permissions for the host app itself |
| Backup & Restore | Backup/restore plugins and configurations |
| UI Personalization | 38+ colors, gradient background, neumorphism style, glass effects |
| Multilingual Support | In-app language switching (Chinese/English) |
| Desktop Widgets | List widget (3x3) and 1x1 shortcut |
| External Content | System share/open-with relay (openWith); the file manager's "Open with" can also hand a local file straight to a plugin |
| File Manager | Dual-pane browsing, in-place archive browse/extract/compress, recursive search, bookmarks and history, image viewer, APK info, side-by-side compare, type-coloured file icons |
| Open With | One default opener per suffix; built-in capabilities (collapsible grid) / plugins / Linux apps / system suggestions / all five tiers, with independent plugin and Linux app search |
| Multi-Instance | Multiple independent plugin instances simultaneously |

### 1.2 Plugin Type Comparison

| Feature | Native Plugin | Web Plugin |
|---------|---------------|------------|
| Development Language | Kotlin/Java | HTML/CSS/JS |
| Performance | Best | Good |
| Hot Update | Requires recompilation | No compilation needed |
| Development Barrier | Higher | Lower |
| System API Access | Full access | Via JS interface (170+ APIs) |
| Data Storage | PluginContext API | UINPlugin Storage API |
| Backend Support | None | Unified startup command mode |

---

## II. First Launch

### 2.1 Startup Flow

User clicks icon → permission check → SplashActivity (splash screen) → check first launch

```
├── Yes → OnboardingActivity (onboarding) → MainActivity
└── No → MainActivity
```

### 2.2 Permission Requests

On first launch, the app requests storage permissions:

1. Displays permission description dialog
2. Click "Go to Authorize": on Android 11 and above this opens the "All files access" settings page; on Android 10 and below it shows the runtime storage permission prompt
3. Automatically returns to the app after granting permissions
4. If permissions are denied, the app will exit

### 2.3 Onboarding

On first install or version update, the onboarding page is automatically displayed:

| Page | Content |
|------|---------|
| Page 1 | Welcome message / version update notes |
| Page 2 | Plugin management features introduction |
| Page 3 | Plugin development tools introduction |
| Page 4 | Web plugin support introduction |
| Page 5 | Ready to go, start experiencing |

How to use:
- Click "Next" to turn the page
- Click "Skip" to go directly to the main interface
- On the last page, click "Start Experiencing"

---

## III. Interface Navigation

### 3.1 Bottom Navigation Bar

The bottom navigation is a **floating capsule** tinted with the theme `surfaceVariant`. In Liquid Glass with the glass effect enabled it samples the page content behind it (blur on Android 12+); other modes keep their existing fill and Neumorphism treatment. Non-neumorphic styles add a 1dp theme border and no shadow. It overlays content; clicking has press-to-scale feedback, the selected icon enlarges, and there is no ripple.

| Tab | Page | Function |
|-----|------|----------|
| Dev | Dev | Terminal, plugin creation wizard, template export |
| Tools | Tools | Run installed plugins |
| Repo | Repo | Browse and install plugins |
| Manage | Manage | Plugin management, app permissions, settings |

### 3.2 Development Page

| Function | Description |
|----------|-------------|
| Open Terminal | Launch terminal environment |
| Graphical Desktop | Open the graphical desktop launcher: desktop / single app, resolution, backend and full-desktop install |
| Terminal Settings | Opens the "Backend Runtime Settings" page (backend environment, idle timeout, container management entry) |
| Create Plugin | Unified entry, select frontend type and fill in backend startup command |
| Export Template | Export built-in packaged plugin templates (with README.txt description) |

> 💡 **Tip**: When creating plugins, you can choose from four modes: "Native UI", "Pure WebView", "WebView + Backend", "CUI Terminal". The backend runtime environment (built-in Debian container / real Termux) for WebView + Backend plugins is globally configured in "Backend Runtime Settings" on the "Manage" page.

### 3.3 Tools Page

| Function | Description |
|----------|-------------|
| Category Browsing | Browse plugins by category |
| Search Plugins | Search by name, ID, author, description |
| View Toggle | List view / grid view toggle |
| Run Plugin | Click plugin icon to run |
| Long Press Menu | Long press to show plugin details |

### 3.4 Repository Page

| Function | Description |
|----------|-------------|
| Browse Plugins | Browse all available plugins from the official GitHub repository |
| Search Plugins | Supports keyword search |
| Install Plugins | One-click download and install plugins |
| Open Plugin | Installed plugins can be opened directly |
| Mirror Acceleration | Auto-select fastest mirror for accelerated downloads |

### 3.5 Management Page

| Function | Description |
|----------|-------------|
| Plugin Management | Import, export, uninstall plugins |
| Source Management | Add / remove third-party plugin sources (GitHub user / repo / branch) |
| Permission Management | View and request Android permissions for the host app itself |
| Documentation Center | User guide, development docs, etc. |
| GitHub Acceleration | Configure mirror sites and CDN acceleration |
| Runtime Logs | View, export and clear runtime logs (app log / logcat sources; auto-jumped to here after a crash) |
| Development Tools | Developer option toggles: native plugin multi-instance, keep session on close, ignore signature verification |
| Backend Runtime Settings | Globally switch built-in Debian container / real Termux, idle timeout, plus the **container management** entry |
| Backup & Restore | Backup/restore plugins and configurations |
| UI Personalization | Customize theme colors and corner radius |
| Widget Configuration | Widget configuration and usage guide |
| Check for Updates | Check for new app versions |

---

## IV. App Shortcuts

Long-pressing the app icon brings up a shortcut menu (Android 7.1+) for quick access to commonly used features.

### 4.1 Shortcut List

| Shortcut | Function |
|----------|----------|
| Docs | Open documentation browser (DocBrowserActivity) |
| Terminal | Open built-in terminal |
| Backend Settings | Open backend runtime settings page (BackendSettingsActivity) |
| Code Editor | Open the code editor (CodeEditorActivity), restoring the same session cache as a normal cold start (unsaved edits and last tabs; shows the "no file open" empty state when there is none); can be turned off via "Restore last opened files" in the editor settings (see 19.8) |

### 4.2 Usage

1. Long press the UIN Tool icon on the desktop
2. Select the desired function from the popup menu
3. The app automatically jumps to the corresponding page

### 4.3 Plugin Desktop Shortcuts

You can create desktop icon shortcuts for individual plugins via "Manage" > "Plugin Management" by clicking the **`+`** button on the right side of the plugin list item (see "10.7 Add Desktop Shortcut").

---

## V. Terminal Features (Based on PRoot)

> 🔥 **New in v4.0.0**: UIN Tool includes a complete terminal environment.

### 5.1 Access Method

1. Click the "Dev" tab at the bottom
2. Click the "Open Terminal" button
3. The bundled rootfs is unpacked and ready on first use (shipped inside the app, completed offline — no download required)

### 5.2 Terminal Features

| Feature | Description |
|---------|-------------|
| Shell Support | bash, zsh, fish, and other mainstream shells |
| Package Manager | APT (Debian/Ubuntu software sources) |
| Development Tools | gcc, clang, make, git, etc. |
| Script Languages | Python, Node.js, Ruby, Perl, etc. |
| Text Editors | vim, nano, emacs, etc. |
| Network Tools | curl, wget, openssh, etc. |
| Multi-Session | Multiple terminal sessions running simultaneously |

### 5.3 Common Commands

```bash
# Update package sources
apt update

# Install Python
apt install python3

# Install Node.js
apt install nodejs

# Install git
apt install git

# SSH to server
ssh user@hostname
```

### 5.4 Terminal Settings

The "Terminal Settings" button actually opens the **"Backend Runtime Settings" page** (the same page as "Manage" > "Backend Runtime Settings"), where you can configure:

   · Global backend runtime selection (built-in Debian container / real Termux)
   · Backend policies such as idle reclamation timeout
   · **Container management**: PRoot container install / import / export / rename / reset, default container switch, shared storage binding

> The terminal itself has no separate font / color scheme / shortcut settings page; the in-terminal toolbar provides a fixed row of function keys (Ctrl, Tab, arrows, ...).

The terminal follows the app theme: the canvas uses the current app background, the default text and cursor switch to the theme foreground and primary colour, and bright ANSI colours are darkened in light mode so text never turns white on white. The session drawer uses the same unified cards, icon buttons and text field as the rest of the app; it has rounded right corners, fills the full content height and uses more compact session rows. Tap a session card to switch, long press to rename, and use the close icon on the right to close it.

Swipe the bottom key bar to the left to open a command input field, type a command and press Enter to send it to the current session. The field uses the normal system keyboard; long commands wrap and show up to 5 lines (then scroll inside the field), which makes pasting or editing long commands easier. Swipe the key bar right, or tap the × on the right of the field, to hide it.

---

## VI. Graphical Desktop (Xvfb + VNC)

The graphical desktop starts a virtual X server (Xvfb) inside the container, turns its output into VNC with x11vnc, and shows it in the built-in viewer. It needs no root and no external VNC client on the phone.

### 6.1 Entry and Requirements

There are three entries:

- The "Graphical desktop" button on the Dev page
- The "Graphical desktop" entry on the container management page
- The graphical desktop launcher (switch resolution and backend there)

You need a working runtime first:

| Backend | Requirement |
|---------|-------------|
| Built-in container | A created and initialised Debian container |
| Termux local | Termux installed and the `RUN_COMMAND` permission granted |
| Termux proot | A container created with proot-distro; full desktop installs work like the other backends, provided the distro is Debian / Ubuntu based (installs use apt) |

### 6.2 First Launch and Installation

The first launch installs Xvfb, x11vnc, xdotool, xterm, openbox and base fonts through apt / pkg. Output appears live in the launcher's progress panel and can be scrolled when it is long. After tapping "Start desktop" or any program, the page scrolls back to the progress area at the top, so it never looks stuck.

- You can leave the page during installation: the session continues in the background and the notification can stop it.
- Slow networks no longer hit a total timeout; it only fails after three minutes without any output.
- If dpkg was interrupted, a "Fix dpkg and retry" button appears.
- When startup fails or the session exits, the viewer shows the exit code and log in place and offers a restart.

### 6.3 Two Modes

| Mode | Description |
|------|-------------|
| Desktop | Starts a window manager (openbox by default) and a terminal; you can open more programs from there |
| Single app | Runs only the selected program; the list comes from `.desktop` files in the container and always includes Debian Terminal (xterm), with search by name or command; filter by All / Favorites / Recent and tap the star on an app to favorite it |

Pick a resolution and backend before starting. A single-app session starts a placement-only openbox: a normal program window is centered at about 90% of the screen, keeps black margins around it, and can be moved freely by dragging its title bar; double-tap the title bar to maximize or restore it. It no longer sticks to the top-left corner of a mostly black screen, and it does not fill the whole screen so completely that it cannot be moved. Presets keep a few common sizes (1024 x 768, 1280 x 800, 1920 x 1080, 2560 x 1600); tap Custom to enter any width × height for another aspect ratio. **The resolution you pick is remembered** and reused the next time the launcher opens. Until you pick one, the default is the preset closest to the device's physical resolution — on a 1080p phone that is usually 1920×1080, where the landscape height is exactly 1080, so the desktop can be shown 1:1 with the sharpest text. If it looks too small, tap 1:1 in the toolbar and zoom in, or choose a lower preset. DPI scales with the resolution height, so moving to a higher preset keeps windows and text at the same physical size and only makes them sharper. Higher resolutions make x11vnc send more pixels, so on slower devices 2560×1600 may feel less smooth than 1920×1080. Only one session is kept at a time, and starting a new one replaces the old one; tapping another app while a session is preparing asks for confirmation instead of silently killing an in-progress install.

### 6.4 Viewer Toolbar

The toolbar stays visible and never hides itself. Tap the minus button to collapse it; the small handle can be dragged anywhere and tapped to bring the toolbar back. The expanded toolbar starts docked to the screen edge: a horizontal strip along the top in portrait, a vertical strip along the left in landscape. Drag the handle to the left of its title to move the panel; it only snaps when it actually reaches an edge — the top/bottom edge gives a horizontal strip, the left/right edge a vertical strip — and stays a floating grid in the middle; the grid has a fixed width so it keeps the same columns in portrait and landscape instead of stretching into one long strip. The vertical strip shrinks to its content (roughly 60–75dp), showing only the handle, the input-mode chips and the icons, so neither side is left with a wide blank strip; the Touch/Trackpad chips stack with a gap in the narrow column.

| Button | Action |
|--------|--------|
| Minus | Collapse the toolbar, leaving one draggable handle |
| Close | Leave the viewer; the session keeps running in the background |
| Power | End the whole session (asks for confirmation) |
| Keyboard | Opens the system keyboard and expands the bottom special-key bar |
| Right click | Toggles right-click mode |
| Programs | Opens another program in the current session, with search; on a full desktop it reuses the same DISPLAY and dbus session bus |
| Paste | Sends this device's clipboard to the remote and pastes; long press types it as text |
| Fit / 1:1 / Zoom in / Zoom out | Changes the view zoom; the percentage is shown on the right |
| Landscape | Locks landscape; tap again to follow the system orientation |
| Touch / Trackpad | Switches the input mode |

### 6.5 Gestures and Keyboard

**Touch mode**: a press only syncs the pointer and does not press a button, so a tap is never mistaken for a drag; once movement passes about 1.25× the system threshold the left button is held and dragging begins, and the press happens where the finger landed so dragging title bars and scrollbars starts at the right point; lifting after a tap is a left click, and the button is held for about one frame before release so remote games and custom-drawn windows no longer swallow fast taps. A long press of about 0.5 s gives haptic feedback: lift right away for a right click, or keep moving to drag with the left button held. A two-finger tap sends a right click and a three-finger tap sends a middle click; pinch zooms around the two-finger centre; two fingers scroll vertically and horizontally; three or two fingers pan the view. At the fit scale, three fingers shift the whole picture within the surrounding black margin so a program stuck at an edge can be moved somewhere comfortable; zoomed in, a movement margin is still kept so panning does not suddenly lock right after passing the fit scale. Zoom versus scroll is decided from cumulative movement since both fingers landed, so a slow pinch is not mistaken for a scroll by one noisy frame. Tapping the black border does not click, but moves the pointer to the nearest edge so auto-hide panels can be revealed.

**Trackpad mode**: moving a finger moves the pointer — normal speed stays 1:1, very slow movement is damped to about 0.32× so small targets are easy to hit, and fast flicks accelerate up to about 3.2×, with speed smoothed using pointer-event timestamps so batched events no longer make it jump; tap for left click; after a long press of about 0.5 s with haptics, lifting sends a right click and moving starts a left-button drag (window title bars and scrollbars drag 1:1 without acceleration); a second tap within 300 ms that moves without lifting also starts a left-button drag, with double-tap timing measured from the second press; a two-finger tap is a right click and a three-finger tap is a middle click; two fingers scroll vertically and horizontally; three fingers pan the view (at the fit scale they shift the whole picture within the black margin too); pinch zooms; the view auto-pans when the pointer nears the visible edge, recalculated against the current viewport after rotation or split screen. When a two-finger gesture ends with one finger still down, that finger only moves the pointer and never adds a left click; if a gesture is interrupted by rotation or a mode switch the button is released so the remote never stays stuck in a drag.

The bottom key bar contains arrows, Home/End/PgUp/PgDn, Del/Enter/Backspace, Esc/Tab, Ctrl/Alt/Shift/Super and F1–F12. Long-press Ctrl/Alt/Shift to lock them; a short tap applies them to the next key only.

Chinese text is injected through xdotool; ASCII characters go through VNC keys.

### 6.6 Installing a Full Desktop

Only openbox (a window manager) is built in, so the default desktop is a solid background with one terminal. For a panel, file manager, desktop icons and a start menu, install XFCE or LXDE from the "Full desktop environment" card on the graphical desktop page:

- It is a one-time install of a few hundred MB; Wi-Fi is recommended.
- Once installed the install buttons disappear and the card becomes an Openbox / XFCE / LXDE switcher; the selected one is used by the next desktop session.
- With only one desktop installed you can still add the other through "Install another desktop". The selected desktop and installed records are per backend: installing XFCE in the built-in container does not make a Termux proot that lacks it appear installed.
- Desktops installed by older builds are detected automatically; no reinstall is needed after upgrading.
- You can leave the page during installation; it continues in the background and progress is shown in the card.
- Every backend (built-in container, Termux local, Termux proot) offers full desktop installs and switching. Inside proot the install uses that distro's apt, so a Debian / Ubuntu based rootfs is required; other distros fail with a log message and the desktop session keeps using Openbox.

### 6.7 FAQ

**The desktop is just a solid colour and one terminal?** That is the default openbox setup, not a fault; install XFCE / LXDE for a full desktop.

**Black screen or stuck on "Connecting"?** The port usually becomes ready within seconds; the viewer reconnects automatically and also offers "Reconnect now". If the container was reclaimed by the system, start the session again from the launcher.

**Black screen after installing XFCE / LXDE?** Older builds lacked the icon theme and pixbuf loaders, so the panel process crashed. Starting a desktop session now installs those packages automatically and provides a dbus session bus plus the XDG desktop variables; if the desktop still fails to start, the session falls back to Openbox and prints the tail of uin-desktop.log instead of leaving a black screen.

**Tapping a program on a full desktop does nothing?** Programs now start with the session's DISPLAY and dbus bus, and the launcher checks whether they exit immediately within 1.5 s; a failure shows the reason from the output at the bottom instead of failing silently. If there is still no window, tap Refresh in the program panel to confirm the program is really installed.

**Switching to Termux local / proot takes a long time?** The first switch wakes the supervisor to read the app list, which can take a dozen seconds; the result is cached, so later switches are instant. The Start desktop button stays usable while the list loads.

**Chinese input does nothing?** It depends on xdotool inside the container, which the first install includes; reinstall `xdotool` if you trimmed the container manually.

**Clipboard does not sync?** Remote copies are written to this device automatically; use the toolbar's paste button to send this device's clipboard to the remote.

---

## VII. Auto Update

### 7.1 Startup Auto Detection

Each time the app starts, the system automatically checks for the latest version on GitHub.

### 7.2 Force Update Mechanism

When the Release Tag format is {version code}-{version name}-1, users are forced to update:

| Tag Format | Example | Force Update |
|---|---|---|
| x-y-z and z=1 | 2-1.0.1-1 | Yes |
| x-y-z and z=0 | 2-1.0.1-0 | No |
| x-y | 2-1.0.1 | No |

Force update characteristics:

· The "Skip Update" button is hidden in the dialog
· Users must choose "Auto Download" or "Manual Download"

### 7.3 Update Options

| Option | Description |
|---|---|
| Auto Download | Download the APK in-app **via a foreground service** (persistent notification shows progress, survives backgrounding), capped at 1 GiB; install directly when complete |
| Manual Download | Open browser to GitHub Releases page |
| Skip Update | Close dialog (available for normal updates) |
| Ignore This Version | Record the ignored version, no longer prompt next time |

> **Signing key change (from 7.0.0)**: this release uses a new signing key. Installing over an older build will be rejected ("App not installed" or a signature mismatch); uninstall the old version first. Uninstalling clears app data, so back it up beforehand.

---

## VIII. GitHub Acceleration

### 8.1 Access Method

1. Click the "Manage" tab at the bottom
2. Click the "GitHub Acceleration" card

### 8.2 Mirror Site Management

Built-in mirror sites:

| Mirror Site Name | URL |
|---|---|
| FastGit | https://hub.fastgit.xyz |
| GhProxy | https://ghproxy.net |
| Mirror GhProxy | https://mirror.ghproxy.com |
| Moeyy | https://github.moeyy.xyz |
| GitClone | https://gitclone.com |
| GhApi | https://gh.api.99988866.xyz |

Enable/disable mirror sites:

1. Check the mirror sites you want to enable in the mirror site list
2. The system will select the fastest available mirror

Add custom mirror sites:

1. Click the "Add" button
2. Fill in the mirror site name and URL
3. Click "Add" to save

Import/export mirror site list:

· Import: Click "Import" and select a TXT format file
· Export: Click "Export" to save the current list

Test availability:
Click the "Test Availability" button, and the system will test each mirror site one by one.

### 8.3 CDN Acceleration

| Status | Effect |
|---|---|
| Enabled | Use CDN proxy to accelerate downloads |
| Disabled | Use original GitHub address for downloads |

### 8.4 Save Settings

After configuration is complete, click the "Save Settings" button to save all configurations.

---

## IX. Documentation Center

### 9.1 Access Method

1. Click the "Manage" tab at the bottom
2. Click the "Documentation Center" card

### 9.2 Available Documents

| Document | Content |
|---|---|
| User Guide | This document, usage guide |
| Development Docs | Plugin development guide, API reference |
| Changelog | Version update history |
| About | App information, version, credits |
| Contributors | Contributors list |

---

## X. Plugin Repository

### 10.1 Browse Plugins

1. Click the "Repo" tab at the bottom
2. The system automatically loads available plugins
3. Each plugin card displays:
   · Plugin name
   · Plugin ID
   · Version number
   · File size
   · Update date

> Third-party plugin sources are added under "Manage" > "Source Management" (GitHub user / repo / branch, etc.); the repository page pulls each source's `source.json` index and aggregates the results (about a 5-minute cache), with official / community trust-level badges on each entry.

### 10.2 Search Plugins

1. Click the search box on the repository page
2. Enter keywords (supports name, ID, description, author)
3. Search results are displayed in real-time

### 10.3 Install Plugins

1. Find the plugin you want to install in the repository list
2. Click the "Install" button
3. The system automatically downloads and installs
4. Download progress is displayed in real-time
5. After installation, the button changes to "Open"

---

## XI. Plugin Management

### 11.1 Plugin Format

Plugin files have the extension .tpk, which is essentially a ZIP archive.

Native plugin structure:

```
plugin.tpk
├── plugin.json      # Plugin configuration file
├── icon.png         # Plugin icon (recommended 128x128)
├── plugin.dex       # Compiled DEX file
├── src/             # Source directory
└── res/             # Resource files directory
```

Web plugin structure:

```
plugin.tpk
├── plugin.json      # Plugin configuration file
├── icon.png         # Plugin icon
├── web/             # Web resource directory
│   ├── index.html   # Entry page (required)
│   ├── style.css    # Style file (optional)
│   └── script.js    # JavaScript file (optional)
├── data/            # Plugin data directory (created at runtime)
└── cache/           # Plugin cache directory (created at runtime)
```

### 11.2 plugin.json Configuration

```json
{
    "pluginId": "com.example.myplugin",
    "version": 1,
    "versionName": "1.0.0",
    "minHostVersion": 1,
    "name": "My Plugin",
    "author": "Developer",
    "description": "Plugin description",
    "notice": "Welcome! This notice will be shown on first open",
    "icon": "icon.png",
    "apiLevel": 21,
    "uiType": "web",
    "entry": "web/index.html",
    "backend": "other",
    "backendStartCommand": "sh scripts/start.sh",
    "backendStartEntry": "scripts/start.sh",
    "backendAutoStart": true,
    "backendTimeout": 30,
    "backendHealthCheck": "/health"
}
```

> Note: Native plugins with `uiType: "native"` use `mainClass` to specify the entry class, and do not need `entry` or backend fields; the above example is a Web + Backend plugin (`uiType: "web"`, `entry` points to an HTML page, backend uses the unified `backendStartCommand` startup command). For complete field descriptions, see the development documentation README 12.3.

### 11.3 Import Plugins

| Method | Description |
|---|---|
| Single File Import | Select a single .tpk file |
| Batch Import | Select multiple .tpk files |
| Plugin Set Import | Select a ZIP package containing multiple .tpk files |

### 11.4 Export Plugins

1. Check the plugins to export (supports multi-select)
2. Click the "Export" button
3. Plugins are packaged as ZIP files

### 11.5 Uninstall Plugins

1. Check the plugins to uninstall
2. Click the "Uninstall" button
3. Confirm uninstallation

### 11.6 Plugin Category Filtering

Plugin categories come from the `category` field in plugin.json (default "Uncategorized"). The wizard Configuration page provides a category field, so manual editing of plugin.json is not required. The category bar at the top of the "Tools" page can filter the plugin list by category. When there are many categories, **you can swipe left and right horizontally** to view all categories without truncation.

Since v5.3.0, supports **changing categories** within the app:

- Plugin details popup adds "Change Category" entry (accessible from both plugin management page and tools page long press), can directly modify individual plugin categories
- "Plugin Management" export/delete action bar adds "Change Category" button, supports **batch category modification**
- Category popup supports **selecting existing categories** or **custom new categories**
- Plugin details popup adds "**Uninstall**" button (can uninstall directly from both management and tools pages, with confirmation dialog before uninstalling)

### 11.7 Add Desktop Shortcut (v5.4.0)

The **`+` button** on the right side of each plugin list item in the "Plugin Management" page is used to quickly **create a desktop shortcut** for that plugin:

1. Go to "Manage" > "Plugin Management"
2. Find the target plugin, click the **`+`** button on the right side of the list item
3. A system desktop shortcut confirmation appears (Android 8.0+) or is created directly (older versions), clicking confirm creates the plugin shortcut on the desktop
4. Click the desktop shortcut to open the plugin directly; for more shortcut creation methods, see "IV. App Shortcuts"

> Since v5.4.0, this button has been changed from "Launch" to "Add Shortcut"; to run a plugin, click the plugin list item itself or the "Run" button in the details popup.

---

## XII. Plugin Development

### 12.1 Create Plugin

1. Click the "Dev" tab at the bottom
2. Click "Create Plugin"
3. Select frontend type:
   · Native UI: Android View native interface
   · Pure WebView: HTML/CSS/JS only, no backend
   · WebView + Backend: HTML/CSS/JS + backend service
   · CUI Terminal: Full-screen terminal running scripts (new in v4.5.0)
4. If selecting WebView + Backend, fill in the **backend startup command** (default `sh scripts/start.sh`, customizable); the backend runtime environment (built-in Debian container / real Termux) is globally configured in "Backend Runtime Settings" on the "Manage" page
5. Fill in plugin information according to the wizard
6. Click "Finish" to generate project files

### 12.2 Wizard Step Description

| Type | Steps | Step Content |
|------|-------|--------------|
| Native UI | 5 steps | Config → Icon → Code → Resources → Package |
| Pure WebView | 4 steps | Config → Icon → Web Code → Package |
| Web + Backend | 4 steps | Config → Icon → Web Code → Package (auto-generates scripts/start.sh + server.py) |
| CUI Terminal | 4 steps | Config → Terminal Script → Generate Project Files → Package |

> Wizard "Config" page fields (streamlined from v5.5.0): Plugin ID / Name / Author / Description / **Plugin Notice (notice)** / Version / Version Name / Main Class Name (native) / Entry File (Web) / Minimum Host Version / Category / Update URL; Web+Backend additionally provides "Backend Startup Command / Backend Timeout / Health Check Path"; openWith (receive external content) toggle and reception configuration are optional. **No longer provided**: Max Memory / Max CPU Time / Max Concurrent Tasks (resource limits), Dependencies, API Level, Backend Keep-Alive (these fields are not written to wizard-generated plugin.json, but can still be retained when manually writing, see 13.3).

### 12.3 Plugin Notice Feature

Add the notice field in plugin.json:

```json
{
    "notice": "Welcome to my plugin!\n\nFeature Description:\n1. Click buttons to execute operations\n2. Data is automatically saved\n\nNotes:\n- Storage permission required\n- Please configure first on initial use"
}
```

On first opening the plugin, the notice dialog is automatically displayed. Users can choose:

· "Got it": Close dialog, do not show again (for this session)
· "Don't show again": Permanently close this plugin's notice
· "Remind later": Close dialog, show again next time the plugin is opened

### 12.4 Web Plugin JavaScript API

```javascript
// Call host features
UINPlugin.callHost('toast', 'Message');
UINPlugin.callHost('finish', '');
UINPlugin.callHost('vibrate', '200');

// HTTP requests
UINPlugin.httpGet(url, callbackId);
UINPlugin.httpPost(url, data, callbackId);

// File system
UINPlugin.writeFile('test.txt', 'content');
UINPlugin.readFile('test.txt');
UINPlugin.listFiles('');

// Storage
UINPlugin.setStorage('key', 'value');
UINPlugin.getStorage('key');
UINPlugin.clearStorage();

// Get information
UINPlugin.getPluginInfo();
UINPlugin.getDeviceInfo();
UINPlugin.getAppVersion();
UINPlugin.getBackendStatus();
```

### 12.5 Graphical Session API (x11)

New in 8.0.0. Web plugins can ask the host to run an X11 program inside the container and show it with the built-in VNC viewer:

```javascript
UINPlugin.callHost('x11', JSON.stringify({
    action: 'open',                  // open | attach | stop | list | install
    mode: 'app',                     // app | desktop
    command: 'gimp $1',              // $1 is replaced with the quoted file path
    file: '/storage/emulated/0/a.png',
    title: 'GIMP',
    width: 1920, height: 1080,
    callbackId: 'x11-1'
}));

window.UINPluginCallbacks = window.UINPluginCallbacks || {};
window.UINPluginCallbacks['x11-1'] = function (json) {
    const r = JSON.parse(json);
    if (r.event === 'exited') { /* r.code, r.logTail */ }
};
```

- `open`: start a session and open the viewer. First callback: `{ ok, sessionId, port, display, mode, backend }`.
- `attach`: show the current session if one exists.
- `stop`: stop the current session.
- `list`: return `{ ok, apps: [{ name, exec, comment }] }` from .desktop files.
- `install`: only install graphical packages (both modes install the same set, including openbox and xterm).
- The same `callbackId` later receives `{ event: 'exited', sessionId, code }`, `{ event: 'failed', sessionId, error }` or `{ event: 'stopped', sessionId }`.
- The first launch installs Xvfb, x11vnc, xdotool, xterm, openbox and fonts from the container package manager, so it needs network access.
- A plugin may ship its own programs or .deb packages: put them in the plugin folder and let the plugin start script install them, for example `apt-get install -y /storage/emulated/0/UIN_Tool/plugins/<id>/pkg/app.deb`. Shared storage is visible in all three environments; inside a proot-distro container the plugin folder is mounted at `/plugins/<id>/...` instead.
- Binaries cannot run directly from shared storage because it is mounted noexec. Copy them into the container (for example `/opt/<id>/`) and run `chmod +x` there. Shell scripts can run in place with `sh <path>`.
- The host does not check the architecture, signature or license of packages that a plugin brings. Use arm64 packages and keep the distribution risk on the plugin side.
- There is no separate graphical plugin type. X11 is a host capability, so any web plugin or backend plugin can call `callHost('x11', ...)`.
- Optional `backend`: `builtin` (built-in container, otherwise follows the global setting), `termux` (real Termux local environment) or `termux_proot` (a proot-distro container inside Termux). `list` and `install` accept the same field.
- The two Termux backends require Termux installed and the `com.termux.permission.RUN_COMMAND` permission; `termux_proot` also needs a container created with `proot-distro`.
- Graphical session output (Xvfb, x11vnc, apt or pkg) is written to the app log and can be checked on the log page. Termux backends additionally keep `/storage/emulated/0/UIN_Tool/.uin/logs/backend_<key>.log`.
- Leaving the graphical page does not end the session: the first install and the desktop keep running in the background, with a Graphical desktop is running notification. Tap the notification body or Open to return to the same session. To end it, tap the power button in the viewer toolbar or Stop in the notification.

For end-user instructions (entry points, gestures, toolbar, full desktop install), see [VI. Graphical Desktop](#vi-graphical-desktop-xvfb--vnc).

### 12.6 Plugin Data Persistent Storage

New feature in v4.4.0

Each plugin has an independent data storage space, and data is automatically preserved when the plugin is updated.

Web plugin storage API:

```javascript
// KV storage
UINPlugin.setStorage('username', 'JohnDoe');
const name = UINPlugin.getStorage('username');
UINPlugin.setStorageInt('score', 100);
UINPlugin.setStorageBool('isLoggedIn', true);
UINPlugin.setStorageJSON('config', JSON.stringify({theme: 'dark'}));

// Batch operations
UINPlugin.setStorageBatch(JSON.stringify({k1:'v1', k2:'v2'}));
const result = JSON.parse(UINPlugin.getStorageBatch('["k1","k2"]'));

// File operations
UINPlugin.writeFile('notes.txt', 'Hello World');
const content = UINPlugin.readFile('notes.txt');
UINPlugin.deleteFile('notes.txt');

// Data statistics
const stats = JSON.parse(UINPlugin.getStorageStats());
console.log('KV:', stats.kvCount, 'Files:', stats.fileCount);

// Import/Export
const exported = UINPlugin.exportData();
UINPlugin.importData(exported);
```

Native plugin storage API:

```kotlin
val pctx = PluginContext(context, pluginDir)
pctx.putString("key", "value")
val value = pctx.getString("key")
pctx.writeFile("data.txt", "content")
val content = pctx.readFile("data.txt")
```

---

## XIII. Plugin Runtime

### 13.1 Run Plugin

1. Click "Tools" at the bottom
2. Browse the plugin list
3. Click the plugin to run

### 13.2 View Mode

| Mode | Description |
|---|---|
| List View | Display plugin details list |
| Grid View | Display plugin icons in a grid |

### 13.3 Search Plugins

1. Click the search icon
2. Enter keywords
3. Results are filtered in real-time

### 13.4 Long Press Actions

**Long-pressing** a plugin on the "Tools" page brings up the same **details popup** as the "Plugin Management" page, allowing quick viewing and running without switching pages:

- **Plugin Information**: ID, version, minimum host version, API level, name, author, description, category, UI type, entry, main class, update URL, and other plugin.json fields
- **File Structure**: File tree within the plugin directory (directories/files with sizes)
- **plugin.json Raw Text**: Read from disk and formatted
- Bottom displays **total plugin size and file count**, can directly **run the plugin**

> For plugin import, export, uninstall, and other operations, please use "Manage" > "Plugin Management".

### 13.5 Backend Runtime Settings (Web + Backend / CUI Plugins)

Plugins with backends (WebView + Backend, CUI) need to start a backend service (HTTP service, etc.). How the host starts it and what runtime environment to use is **globally configured** in the "**Backend Runtime Settings**" on the "Manage" page, taking effect for all backend plugins.

The first time you run any plugin with a backend, a one-time dialog explains that the backend is starting; later runs, including the first run of other backend plugins, never show it again. A dialog appears again only when the backend fails to start. Apart from that one-time notice, startup shows no Toast and does not block the page.

> ⚠️ Since v5.2.0, "Backend Runtime Settings" has been changed to a **standalone page** (`BackendSettingsActivity`), only available on the management page; the development page no longer has an entry point.

#### 13.5.1 Backend Implementation: Built-in Debian Container or Real Termux

| Option | Description | Suitable Scenario |
|--------|-------------|-------------------|
| **Built-in Debian container** (default) | Uses the app's built-in Debian container via PRoot, **no need to install anything** | Out-of-the-box, want to save trouble |
| **Real Termux** | Calls Termux installed on the device (`com.termux`) to run the backend, can use native Termux ecosystem | Needs pip/npm/apk and other complete package ecosystem |

- **Built-in Debian container**: Debian rootfs is built into the app (offline recovery from assets), no network installation required
- **Real Termux**: Requires Termux to be installed on the device with initialization completed, otherwise a guide will pop up automatically if startup fails

#### 13.5.2 Backend Environment (Real Termux Only)

| Option | Description |
|--------|-------------|
| **Termux Native** | Run directly in the Termux native environment |
| **Proot Container** | Run inside a Proot container (container name configurable, default `debian`) |

- Built-in Debian container **forces** direct PRoot execution, this option is not applicable

#### 13.5.3 Idle Auto Reclamation

The backend automatically stops after being idle for the set duration to avoid long-term resource usage; plugin activity requests refresh the timer. After exiting the plugin for the set duration, its backend is automatically cleaned up. Duration options include preset 3 / 5 / 10 / 15 minutes (default 5 minutes), or enter any number of minutes in the "Custom (minutes)" input box; selecting "**Unlimited**" means the backend will never be automatically reclaimed, only stopping when actively stopped.

**CUI exception**: requests in a CUI terminal go straight from the terminal to the backend and never pass through the host, so the host cannot refresh the last-activity time. A CUI plugin with a backend therefore does not use idle reclamation (no idle timeout file is written in real Termux either); stop it manually from Plugin Management after closing the terminal, or let it end with the app process.

- When stopping, the host first calls the HTTP `/stop` endpoint for **graceful shutdown**
- **Built-in Debian container**: Additionally terminates by process group `SIGKILL`
- **Real Termux**: Idle reclamation is managed uniformly by the shared supervisor (see 13.5.5), with independent timeout recursive process tree killing per plugin based on `idle/<key>.start` startup timestamps, **does not depend on the plugin implementing `/stop`**; the host only does port detection and state cleanup. Selecting "Unlimited" does not write idle files. Please ensure `com.termux.permission.RUN_COMMAND` is granted and "Allow external apps to run commands" is enabled

#### 13.5.4 Real Termux Initialization Command

After selecting "Real Termux", the settings page displays an "**Initialization Command**" card; click the copy icon to copy to clipboard, paste into Termux and execute once:

```sh
mkdir -p ~/.termux; grep -q '^allow-external-apps=true' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps=true' >> ~/.termux/termux.properties; termux-setup-storage; termux-reload-settings 2>/dev/null || true
```

This command completes the following in order:
1. Writes `allow-external-apps=true` (allows external apps to launch Termux)
2. `termux-setup-storage` authorizes storage
3. `termux-reload-settings` reloads configuration

> If backend startup fails, the host will automatically detect missing items and prompt: `allow-external-apps` not enabled, `termux-setup-storage` not executed, container not installed or missing `RUN_COMMAND` permission, etc. Follow the prompts to resolve.

#### 13.5.5 Real Termux Shared Supervisor

Real Termux (proot or native mode) uses a **single resident shared supervisor**: the container/session is only initialized once, and all plugin backends run as supervisor child processes. Subsequent plugin startup saves proot initialization overhead (cold startup about 5s). Built-in Debian container remains unchanged (each plugin has its own proot).

- Communication protocol (control directory `<plugins_root>/.uin/`): `cmd/<key>.cmd` (startup command), `pid/<key>` (backend PID), `stop/<key>` (stop request), `idle/<key>` (idle minutes), `idle/<key>.start` (startup timestamp), `alive` (supervisor alive marker), `host_alive` (host heartbeat, touch every 30s, supervisor auto-exits on 300s timeout), `shutdown` (exit marker), `keep_alive` (background keep-alive marker)
- proot startup: `proot-distro login <container> --bind '<plugins_root>:/plugins' --bind '/storage/emulated/0:/storage/emulated/0' -- sh -lc 'sh /plugins/.uin/supervisor.sh /plugins'`
- Native startup: `sh '<plugins_root>/.uin/supervisor.sh' '<plugins_root>'`
- Idle reclamation: supervisor independently times out and recursively kills process trees per plugin based on `idle/<key>.start` startup timestamps; `kill -0 $pid` detects process liveness
- Supervisor stays resident during host lifetime; host writes `shutdown` marker on exit, supervisor auto-exits
- Software preheats supervisor (`prewarm`) in the background on startup, also triggered when saving backend settings
- Backend settings page adds "Shared Scheduler" status card (RUN_COMMAND permission + supervisor alive status)
- **Background Keep-Alive** (optional): When enabled, supervisor no longer exits when host process is killed, combined with battery optimization exemption + notification bar + Shizuku/Dhizuku permissions to maintain background survival

#### 13.5.6 How the Runtime Environment Takes Effect

After a plugin is opened, the host selects the execution path based on global settings and uniformly injects `$PORT`, `$PLUGIN_ID`, `$PLUGIN_DIR`, `$WORK_DIR` environment variables:

- **Built-in Debian container**: `proot -L --kill-on-exit --sysvipc --change-id=0:0 -r <debian_rootfs> -b <pluginDir>:/plugins/<id> -- sh -lc "<startup command>"`. Whether shared storage is additionally bound into the container is controlled by "Backend Runtime Settings → Shared storage binding" (on by default)
- **Real Termux + Native**: `bash -lc "<startup command>"` (working directory = plugin directory)
- **Real Termux + Proot Container**: `proot-distro login <containerName> --bind <pluginDir>:/plugins/<id> -- sh -lc "<startup command>"`

The plugin does not need to be aware of the runtime environment; it just needs to read environment variables according to the convention, listen on `$PORT`, and implement `/health` and `/stop`.

#### 13.6 Plugin Receives External Content (openWith Relay, New in v5.4.0)

Content **shared** or **opened with other apps** by the system/other apps can be handed to plugins that support that content:

1. In any app, click "Share" or "Open with other apps", select **UIN Tool**
2. Enter the "Select Receiving Plugin" relay page, which displays plugins that have declared `openWith` and match the content type
3. Click a plugin to hand the content to it for processing; **even when only 1 plugin matches, the candidate list is shown first** and the user confirms before it opens

- Supports **text / links / files (including multi-select)** three types of content
- Files prefer the **original path**: when a real file in shared storage can be resolved, the plugin reads and writes it directly through `openData.filePath` with no copy and no size limit; only when no real path is available (a `content://` stream) or the file sits in another app's private directory is it copied into the plugin's `.incoming/` directory as a fallback
- **Storage permission reminder**: opening a file in external storage (an original path under `/storage/emulated/0/`) with a plugin requires the host to hold storage / all files access. Plugins no longer request permissions of their own; without system storage access a plugin may receive the path but fail to read or write the content
- The top of the page is a **grid of built-in capabilities** (the same tiles as the file manager's "Open with"): open in the code editor, locate in the file manager, and viewers that fit the content type; the plugin list and search box sit below it
- Relay page supports **search**: real-time filtering by plugin display name / plugin ID / description
- Only plugins whose authors have declared `openWith` in `plugin.json` will appear in the relay page and system share entry
- The file manager can also use "Open with → Plugins": the file is **not** copied into `.incoming/`; the plugin reads the original through `openData.filePath` (see 20.10)

#### 13.7 Plugin Multi-Instance (New in v5.4.0)

The same plugin can run **multiple independent instances** simultaneously:

- **Web / CUI plugins**: Each opening is a new instance; page state, JS interface, and backend do not interfere between instances
- **Native plugins**: Single instance by default (reuses the same instance when opened repeatedly); after enabling "Native Plugin Multi-Instance (Experimental)" in "Manage" > "Development Tools", each opening creates a new independent instance
- **Per-instance backend isolation**: every plugin instance uses `pluginId:instanceId` as its backend key and owns an **independent backend process and port** (the app has **no** "per-instance independent backend port" toggle and no shared/independent switch at all); plugin-level stop / status queries group all instance keys of that plugin by prefix. Whether a session survives closing a plugin is controlled by "Keep Session on Close" in "Development Tools" (see next bullet)
- **Keep Session Single Window (v5.5.0)**: "Keep Session on Close" toggle is **enabled by default** (default single-window deduplication: for Web plugins with session retention on, only one background window is kept for the same plugin, repeated openings bring it to the foreground, no more multi-instance); users can explicitly disable it in "Development Tools", after which Web / CUI plugins create independent instances each time (supporting multi-instance)

---

## XIV. Permission Management

### 14.1 App Permissions

The "Permission Management" page in UIN Tool is used to view and request **Android permissions for the host app itself** (storage, camera, location and so on). Plugins no longer have a separate declarative permission page.

Access: click "Manage" > "App permissions".

### 14.2 App Permission List

| Category | Permission Item | Description |
|---|---|---|
| Storage | Read/Write Storage | Import/export plugins |
| Network | Access Network/Get Status | Plugin network features |
| Camera | Camera | Photo/scan features |
| Microphone | Record Audio | Voice features |
| Location | Precise/Coarse Location | Location features |
| Phone | Make Calls/Read Status | Phone features |
| SMS | Send/Read/Receive SMS | SMS features |
| Contacts | Read/Write Contacts | Contact features |
| Calendar | Read/Write Calendar | Calendar features |
| System | Floating Window/Modify Settings, etc. | System-level features |
| Accessibility | Accessibility Service | Automated operations |
| Advanced | Install Unknown Apps, etc. | Advanced features |

### 14.3 Plugin Security Model (since 7.1.0)

Since 7.1.0 the **declarative plugin permission system has been removed**. Plugins no longer request capabilities through the `permissions` field in `plugin.json`:

- The `permissions` field in old plugins is still parsed, but it **no longer participates in any allow or deny decision**.
- Native plugins run in the host process with the host UID; CUI and backend plugins run under the host UID in Termux / proot. All of them can access all shared storage and run arbitrary commands.
- **A plugin with a backend is not limited by any capability checks**: the backend can read and write files, access the network and run commands directly, and the host cannot intercept it at the app layer.
- Bridge methods `checkPermission` / `requestPermission` probe the Android permissions the host actually holds. The result only reflects system authorization and never grants or expands capabilities. Legacy names such as `checkCapability` / `hasPermission` are not provided; use `checkPermission`.

The host keeps only three security measures:

1. **TPK signature and trust list**: a plugin package must carry a real JAR v1 signature (`META-INF/MANIFEST.MF`, `*.SF`, `*.RSA` / `*.EC`), not just a hash. If the signature is intact but its certificate is not trusted, installation asks Trust and install / Install once / Cancel. A signed plugin cannot be updated by an unsigned package, and a changed signer shows a strong warning.
   - Official certificates are built into the build and locked. Only the release certificate is trusted; debug and public test signing keys are not trust anchors.
   - The plugin wizard offers two modes: the **default key** is generated on this device, reused for every package, and can be exported as a JKS backup; a **custom key** lets you import your own JKS / PKCS12.
   - Manage > Plugin trust shows official, default and imported signers, lets you trust or revoke custom certificates, and can import a public certificate.
2. **Integrity check**: if any program file changes after installation (including `plugin.json`), loading shows an Ignore / Uninstall / Exit prompt and is blocked by default; Ignore trusts the current files.
3. **Private mirror**: `plugin.json`, `web/`, `plugin.dex`, icons and other program files are copied into the app private directory and loaded from there; `data/`, `scripts/` and `backend/` stay on shared storage for proot / Termux.

These three measures only protect the **origin of the distributed package** and **whether its program files changed after installation**. They are not a runtime sandbox. Native plugins share the host process and UID; CUI and backend plugins are still the host UID in the kernel even inside proot. An installed plugin can therefore read and write `/data/data/<host package>`, including the trust list, integrity baseline, default signing key and the plugin private mirror. It runs with the same authority as the code that performs those checks, so it can bypass them. Real isolation requires moving the plugin runtime to a separate UID (`isolatedProcess` or a companion app), which 7.1.0 does not do. Signatures and the trust list answer "who signed this package and has it changed since installation", not "will this code do harm at runtime".

> Risk notices appear on install, first run and app start. Install only when you fully trust the plugin source.

### 14.4 Integrity Check

- If any program file changes after installation (including `plugin.json`), loading shows a risk prompt with Ignore, Uninstall and Exit. Ignore records the current fingerprint and loads the plugin; another change prompts again.
- The plugin detail page also shows a "Modified" badge and a "Load anyway" shortcut, which is equivalent to Ignore.
- After restoring a backup, plugins are re-registered and private mirrors rebuilt, but the restored contents are not automatically saved as a new trusted baseline; unverifiable or mismatched contents still require confirmation before loading.

### 14.5 Shizuku/Dhizuku Permissions

v5.3.0 adds Shizuku and Dhizuku permission support, **using official APIs** (`dev.rikka.shizuku:api` / `dev.rikka.shizuku:provider` and `io.github.iamr0s:Dhizuku-API`):
- **Shizuku**: `Shizuku.pingBinder()` + `checkSelfPermission()` detects service and authorization status; `Shizuku.requestPermission()` requests authorization, results are **refreshed in real-time** via `addRequestPermissionResultListener` callback; Manifest registers `rikka.shizuku.ShizukuProvider`
- **Dhizuku**: `Dhizuku.init()` + `isPermissionGranted()` detects authorization status; `Dhizuku.requestPermission()` requests authorization, callback **refreshes in real-time**

Steps to grant permissions:

1. First install the **Shizuku** or **Dhizuku** app on the device (users need to install the corresponding app themselves)
2. Start Shizuku/Dhizuku and complete its startup/authorization process (e.g., Shizuku starts via adb or wireless debugging)
3. Enter UIN Tool "Manage" > "Permission Management" page, find the **Shizuku / Dhizuku** permission item
4. The app will **detect service and API permission authorization status** (whether the service is available / whether authorization has been granted)
5. Click the corresponding item, the app will **request authorization through the official authorization interface**, adding this app to the authorization list
6. After authorization is complete, return to the app to use the related capabilities

---

## XV. Backup & Restore

### 15.1 Create Backup

1. Click "Manage" > "Backup & Restore"
2. Select backup options (including UI configuration, app settings)
3. Click "Create Backup"
4. Wait for the backup to complete

Backup contents:

· All installed plugins
· Plugin data (data/ directory)
· UI theme configuration
· App settings
· Working directory configuration
· Mirror site configuration

### 15.2 Restore Backup

1. Select the backup file to restore
2. Confirm the restore operation
3. Wait for the restore to complete
4. Reopen the app

⚠️ Note: The restore operation will overwrite existing plugins and configurations!

### 15.3 Manage Backup Files

· Click a backup file to view details
· Click "Restore" to restore the backup
· Click "Delete" to delete the backup

---

## XVI. Runtime Logs & Development Tools

### 16.1 Entry Point

"Runtime Logs" and "Development Tools" are **two separate cards** on the bottom "Manage" page:

· **Runtime Logs** → the log viewer: view / export / clear runtime logs; after a crash the app jumps here automatically on next launch
· **Development Tools** → developer option toggles (see 16.5)

> Since 6.2.0 the old embedded log viewer inside the development tools page has been removed; all log capabilities live in the "Runtime Logs" page (`LogViewerScreen`).

### 16.2 Log Content

The log page has **two sources**, switchable via a top-bar button:

| Source | Contents |
|---|---|
| App log (default) | App startup information, plugin loading records, errors and warnings, crash reports (with stack traces), backend output |
| logcat | The system logcat stream, **including exceptions libraries write straight to logcat** (e.g. errors from the editor's highlight analysis thread — these never reach the app log and have always been a blind spot when debugging) |

In logcat mode the page **prefers the on-disk file** (`LogcatRecorder` keeps writing logcat to disk from startup, with rotation and "clear logs" semantics identical to the app log) and falls back to a live `logcat -d` read when the file has no content yet.

### 16.3 Log Location

```
/storage/emulated/0/UIN_Tool/logs/uin_tool_date.log
/storage/emulated/0/UIN_Tool/logs/crash_date.log
/storage/emulated/0/UIN_Tool/logs/uin_tool_logcat_date.log   ← logcat on-disk file
```

### 16.4 Log Operations

| Operation | Description |
|---|---|
| Source switch | The top-bar button toggles between "App log / logcat"; **export follows the current source** and exports the matching file |
| Pull to Refresh | Reload latest logs |
| Clear | Delete current log file ("clear logs" applies to the logcat file too) |
| Clear All | Delete all historical logs |
| Export | Export logs as text file (the filename prefix distinguishes the source: `UIN_Tool_Log` / `UIN_Tool_Logcat`, so the two exports never overwrite each other) |

> After the app crashes, the next time you open it, it will automatically jump to this page to display the crash log.

> In logcat mode, if the system has not granted `READ_LOGS` you can only read your own app's lines — the page shows a hint and provides a copyable `pm grant` command.

### 16.5 Developer Options

| Option | Description |
|---|---|
| Ignore Signature Verification (for development) | Ignore plugin signature verification, allow unsigned/abnormal signature plugins to run (for debugging only, disabled by default) |
| Native Plugin Multi-Instance (Experimental) | Allow the same native plugin to open multiple independent instances; when disabled, native plugins are single-instance (disabled by default) |
| Keep Session on Close | Keep the WebView / backend session after closing a plugin and reuse it on reopen (shared-port mode, **enabled** by default) |

> Click "Save" after modifying developer options for changes to take effect.

---

## XVII. Desktop Widgets

### 17.1 3x3 List Widget

Displays 9 plugins, click to run directly.

How to add:

1. Long press an empty area on the desktop
2. Select "Widgets"
3. Find the "UIN Tool" widget
4. Drag to the desktop
5. Configure which plugins to display

Configuration method:

1. In "Manage" > "Widget Configuration"
2. Select the plugin for each position
3. Save the configuration

### 17.2 1x1 Shortcut

Desktop shortcut bound to a single plugin.

How to add:

1. Long press an empty area on the desktop
2. Select "Widgets"
3. Find the "Plugin Shortcut" widget
4. Drag to the desktop
5. Select the plugin to bind

---

## XVIII. UI Personalization

The left side is a **navigation drawer** (open it via the top-bar menu button or by swiping from the screen edge), grouping every configuration area by attribute:

| Group | Sub-items |
|---|---|
| Style | Default (Material 3), Neumorphism, Miuix (experimental) and Liquid Glass are four peers (v8.3.0). Miuix / Liquid Glass inherit the current palette and effects on first entry, then restore their own settings on later switches; gradient remains global |
| Appearance | Colors; Shapes (corner radius / width-height / border thickness); Material (shadow / translucency); Background (gradient / solid / image) |
| Content | Text (size / font / weight / language), image |
| Interaction | Click effect, animation speed |
| Layout | Outer margin, layout position |

### 18.1 Color Configuration (38+ Color Items)

| Category | Color Items |
|---|---|
| Primary Colors | Theme color, dark theme color, light theme color, accent color |
| Auxiliary Colors | Success color, warning color, error color, info color |
| Text Colors | Primary text, secondary text, hint text, inverse text |
| Background Colors | Background color, surface color, variant surface color |
| Border Colors | Divider color, glass background color, disabled color |

### 18.2 Color Picker

Click any color configuration item to open the color picker:

· RGB/Alpha sliders independently adjustable (0-255)
· Visual color picker: hue bar + saturation/brightness panel, click/drag anywhere to pick any color (new in v5.3.0)
· Real-time color preview
· Hex color input: supports `#RRGGBB` / `#AARRGGBB`, input shows real-time preview (new in v5.3.0)
· 16-grid preset palette for quick selection
· Dialog follows theme (dark mode auto-adapts to dark color scheme, new in v5.3.0)

### 18.3 Shape Configuration

| Option | Description |
|---|---|
| Small Corner Radius | Small element corner radius |
| Medium Corner Radius | Medium element corner radius |
| Large Corner Radius | Large element corner radius |
| Extra Large Corner Radius | Extra large element corner radius |
| Button Corner Radius | Button corner radius size |
| Card Corner Radius | Card corner radius size |
| Dialog Corner Radius | Dialog corner radius size |

### 18.4 Size Configuration

| Option | Description |
|---|---|
| Button Height/Min Width/Shadow | Button style |
| Card Shadow/Padding | Card style |
| Small/Medium/Large Spacing | Layout spacing |
| Small/Medium/Large Icons | Icon sizes |
| Progress Bar Height | Progress bar style |

### 18.5 Font Configuration

| Option | Description |
|---|---|
| Title Font Size | Title text size |
| Body Font Size | Body text size |
| Auxiliary Font Size | Auxiliary text size |
| Section Title Size | Section title size |
| Text Boldness | Global text weight |

**Feature Description** (verified and fixed item by item from v5.3.0, ensuring all take real effect):
- **Ripple Effect Toggle**: When disabled, globally disables click ripples (theme layer injects no-ripple indicator, unified across cards/buttons/list items)
- **Status Bar / Navigation Bar Color**: Set on the "Colors" page, **takes effect immediately on save**, no longer overridden by theme background color
- **Dark Primary (primary_dark)**: Maps to secondary container text color (`onSecondaryContainer`), old defaults auto-migrated on upgrade

### 18.6 Effects and Skin Configuration

| Option | Description |
|---|---|
| Gradient Background | Unified gradient background for all pages (new in v5.3.0); it is global and follows only the light/dark mode, not the selected style |
| Glass Effect | Frosted glass texture UI components |
| Neumorphism Style | Soft concave-convex light-shadow effect UI components (new in v5.6.0, mutually exclusive with glass effect) |
| Miuix Skin | HyperOS form language: centred large-title top bar, capsule buttons, squircle cards / dialogs, larger type, press-to-sink and elastic overscroll (new in v8.2.0, experimental) |
| Liquid Glass Skin | Live background blur and rounded refraction, capsule buttons, large rounded cards / fields and a 1dp highlight edge; degrades gracefully below Android 12 (new in v8.3.0) |
| Ripple Effect | Click ripple feedback |
| Translucent Effect Transparency | Glass effect / Neumorphism effect alpha transparency adjustment (new in v5.6.0) |

**Skin switching** (updated in v8.3.0):

- The entry is "UI Personalization" > "Style". Four style cards are shown side by side: Default (Material 3), Neumorphism, Miuix (experimental) and Liquid Glass
- Selecting one switches the whole app and the four are mutually exclusive; the legacy "Neumorphism / Miuix" switches remain compatible, and turning one on is the same as selecting that style
- Each style keeps its own colours, shapes, fonts and other settings, so switching never overwrites another style; language, tab order, widgets and gradient are global settings
- **Miuix and Liquid Glass are form skins, not fixed palettes**: they inherit the current palette, glass / ripple and font settings on first entry, then restore their own saved configuration; global light/dark mode and gradient remain shared
- Under Miuix text fields always show a visible border, pull-to-refresh uses the HyperOS indicator, long lists gain a draggable fast scrollbar on the right, and dialogs enter with a 0.92 → 1.0 spring scale
- Existing miuix configurations migrate automatically to the new preset (preset version 4), while user-modified colours are preserved
- Liquid Glass uses a versioned shape preset for future preset migrations

**Gradient Background** (new in v5.3.0):

- **Toggle**: Controls whether the global gradient background is enabled; when disabled, reverts to theme background color
- **Gradient Mode**: Selected via **dropdown** (collapsed by default, click to expand):
  - **Single-select (single-color gradient)**: Gradient from selected color to background color
  - **Multi-select (multi-color gradient)**: Gradient composed of 2-6 colors, can **add colors**, **edit** each color (click edit icon to open color picker), or **delete** (keep at least 1 color)
- **Gradient Direction**: Can set "**Start Direction**" and "**End Direction**" separately (up/down/top-left/bottom-left/top-right/bottom-right, 6 directions), selected via **dropdown**, colors arranged along start → end direction
- **Default single-color gradient (theme-adaptive)**: Light `#FFF9F9F9` / Dark `#FF4C4F51` (direction **bottom-right → top-left**), ready to use out of the box; old defaults (the multi-color three-color default, later `#FFC4D6DF`) auto-upgrade to the new default on next initialization, user custom colors untouched
- The gradient background is a **global setting** that follows only the current light/dark mode; switching between Default, Neumorphism and Miuix does not change it
- Gradient background covers **all pages** (main interface four tabs + various management/tools/help/documentation sub-pages), auto-adapts with light/dark theme
- Gradient configuration participates in **save/reset/export/import**
- All gradient configuration (toggle/mode/direction/colors) **merged into a single card**, more centralized configuration
- Section navigation now lives in the **left drawer** (see the navigation table at the start of this chapter); the top bar only keeps the menu button and title, which also follow the background color (transparent when the gradient is on, no bottom border)
- Main interface **bottom navigation** is a floating capsule tinted with the theme `surfaceVariant`; Liquid Glass with the glass effect enabled samples the page content behind it, while other modes retain their existing fill and Neumorphism treatment. Non-neumorphic styles add a 1dp theme border without shadow; press / selection feedback remains unchanged
- Development wizard bottom "Next" action bar is **floating pure transparent**: covers content without clipping cards, **background completely transparent, no card background color or shadow**, only the "Previous / Next" buttons provide height, tight to buttons, no extra white background
- Code editor **file list background follows main background** (transparent when gradient is enabled, showing global gradient)
- Plugin management page **checkboxes only show in selection mode** (top bar list icon enters/exits selection mode); batch delete supports **deleting all selected plugins at once** (with quantity confirmation dialog)
- White/transparent background **outline buttons** have 1dp theme outline, clear contours

### 18.7 Icon Tint Toggle

| Status | Effect |
|---|---|
| Enabled | All icons use theme color tinting |
| Disabled | Icons keep original colors |

### 18.8 Configuration Operations

| Operation | Description |
|---|---|
| Real-time Preview | Top card shows current theme effect in real-time |
| Reset | Restore default configuration |
| Export | Export configuration as JSON file |
| Import | Import configuration from JSON file |
| Save | Save current configuration |
| Language Switching | Switch app display language (Chinese/English, etc.), no need to change system language (new in v5.6.0) |

---

## XIX. Code Editor

Since 6.2.0 the code editor is no longer just a draft surface inside the plugin wizard — it is a full standalone editor with a file tree, multiple tabs, direct disk read/write, find & replace, syntax highlighting and code formatting, and other apps can hand files to it through "Open with".

### 19.1 How to Open

| Entry | Description |
|---|---|
| Plugin development wizard | Tap "Open code editor" in the wizard; it edits the wizard's draft and writes back on save. In **draft mode** the editor shows only the wizard files (your device-file tabs are hidden, not closed, and come back with the session afterwards), and plugin drafts never enter the session cache or "last opened"; opening a device file during the wizard exits draft mode automatically and re-roots the tree |
| "Open with" from other apps | File managers, browsers etc. open a file "with UIN Tool", land on the plugin relay page, then choose "Open in code editor" |

Supported types: **any type** — since 7.0.0 the whole app keeps **one** external `ACTION_VIEW` entry (the plugin relay page): it declares two complementary filters (one with `*/*` MIME, one with bare `content://` / `file://`), so txt, csv, markdown, json, source files and more all match. Once in the relay page, tap the built-in "Open in code editor" action to hand the file to the editor.

> **Note**: the system "Open with" chooser now shows only **one** UIN Tool icon. Selecting it opens the plugin relay page, where you can choose "Open in code editor" or a matching plugin.

Storage permission is requested on entry:

| Android version | How |
|---|---|
| Android 11 and above | "All files access" — jumps to the system settings page to enable it |
| Android 10 and below | Requests read / write external storage |

You can browse and view without granting (`content://` files never need storage permission), but you cannot write back — the status bar then shows "Read-only". Once granted, the file tree defaults to the external storage root so you can pick files immediately.

### 19.2 Layout

| Area | Contents |
|---|---|
| Top bar | ☰ file tree on the left; the action cluster reads, left to right: **undo / redo**, save, find, syntax selector (palette icon), ⋮ more-actions — six icons in a tight **40dp** layout (reduced spacing). **No title and no file name** (the title used to get squeezed into an ellipsis by the icons, and the file name lives in the tab strip anyway) |
| Tab bar | Multiple tabs; unsaved tabs carry a dot marker; tap × to close; **long-press a tab to open its full properties** |
| Information bar | Directly below the tab strip: `n/N lines`, `n bytes`, `n chars`, `n selected` — refreshed live with the cursor and edits |
| Search panel | Opened by ⋮ → Find or `Ctrl+F` |
| Editor area | Main region; a 28dp edge strip along the far-left screen edge — swipe right on it to pull out the file tree. `#RRGGBB` values in the code get a **color swatch background** (like VS Code) and **one tap copies them to the clipboard** while selecting the range |
| Symbol bar | Quick-symbol strip at the bottom; enable it in the editor settings (off by default); it sits directly above the status bar |
| Status bar | **Bottom-left: page switcher `n/N`** (shown only for multi-page documents; tapping it opens a dropdown where you can type a page number); **right side: read-only badge, encoding button (encoding type shown in full, never truncated), ⚙ settings (pinned rightmost)**. **No file name here**; Ln/Col and the selection count moved to the information bar, the match count now lives in the search panel's status line, and the word-wrap toggle now lives in the editor settings. The right group never compresses, so ⚙ is never pushed off screen on narrow displays |
| File tree drawer | Slides in from the left; the ☰ icon at the top-left opens / closes it |

### 19.3 File Tree & Tabs

| Action | How |
|---|---|
| Open folder | FolderOpen icon at the top of the drawer → system folder picker; the chosen directory becomes the tree root. If the result cannot be turned into a readable directory the app now **reports the failure explicitly**, instead of silently doing nothing as in 6.1 |
| New file / folder | Created inside the selected directory; the name may contain `a/b` to create nested folders automatically |
| Rename / delete / properties | Tap the row's ⋮: rename, delete, or view **Properties** (name, path, type, size, lines, bytes, characters, modified time). **Tap any row** in the dialog to copy its value. Delete removes everything underneath and is **irreversible** |
| Long-press / long names | **Long-press** any file or folder row = tapping its trailing ⋮, opening the same menu (rename / delete / properties), anchored at the ⋮. An over-long file name is **clipped to one line** with an ellipsis by default so the ⋮ always stays visible; turn on **File tree multi-line names** (see 19.8) in the editor settings to wrap the name across lines with an adaptive row height |
| Long-press a tab | **Long-press** a file tab in the top tab strip to open that file's **full properties** dialog directly (same dialog as ⋮ → Properties); line/character counts are tallied on a background stream, and only byte size is reported for very large files |
| Double-press a tab | **Double-press** a file tab in the top tab strip to open the left drawer, jump to its folder and highlight the file in the list; uri / draft tabs without a local path show a hint instead |
| Switch files | Tapping a file opens it in a new tab; switching back and forth loses nothing |
| Close tab | Tabs with unsaved changes prompt before closing |

When no file is open, the editor shows a "No file open" empty state whose button expands the file tree directly.

### 19.4 Saving & File Access

| Action | Description |
|---|---|
| Save | Save icon in the top bar (or `Ctrl+S`), writes back to the original file **using the encoding detected when it was opened** — a GBK file is never silently re-saved as UTF-8 |
| Save as | **Long-press** the Save icon → the system "Save as" dialog, where you can pick both the **file name and the location**; the current tab switches to the new file |
| Exit confirmation | Pressing back with unsaved changes asks to Save / Discard / Cancel |
| Back-button layering | While the settings page, find panel, encoding picker or file-tree drawer is open, the system back button **closes them one layer at a time** (innermost first); only once all are closed does it reach "unsaved changes → exit" (in 6.1, backing out of settings exited the editor outright) |
| Encoding | The encoding button in the status bar → choose **Auto-detect** or a manual encoding. From 6.2.0 the picker lists the **device-supported** common set: UTF-8 / GB18030 / GBK / Big5 / UTF-16(LE/BE) / UTF-32(LE/BE) / Shift_JIS / EUC-JP / EUC-KR / ISO-8859-x / windows-125x / KOI8-R / TIS-620, etc. (encodings the device cannot decode are filtered out, so you can never pick one that silently falls back). **Picking a manual encoding immediately re-reads the document with it** and the status bar shows the chosen value |

**Auto-detect**: when a file is opened its bytes are inspected — BOM first, then a strict UTF-8 validation, then a GBK/GB18030 heuristic (legacy Chinese files), with ISO-8859-1 as the last resort. Through 6.1 every file was decoded as UTF-8, so GBK files came out as `锟斤拷`-style mojibake; 6.2.0 both detects them correctly and gives you a manual override.

**Size limit**: files over 16 MB now always open in **windowed mode** automatically (up to 2000 lines and about 1 MiB per page — see 19.12); any other file that fits in the available memory can be opened, and a **memory pre-check runs before reading** (3.25× the file size plus a force-collected heap **whose concurrent sweep is allowed to finish before measuring** — ART returns from `System.gc()` early, and measuring mid-collection used to misjudge files that actually fit; the slack prevents passing the check and then dying halfway through the read, while the GC stops a document that was closed a moment ago from being mistaken for "file too large"). An oversized file reports "file too large, out of memory" right away instead of freezing the UI for ten-plus seconds (repeated GC triggered by an OOM) and only then failing. Re-opening the same file through "open with" **no longer re-reads it either** — the editor reuses the same instance and just switches back to the already-open tab, so a second attempt can never be judged "file too large". Keep **Large-file mode** on (see 19.8) when opening very large files so highlighting and sticky scroll do not slow down scrolling.

**Session restore**: if the system kills the process, coming back through the recents screen re-opens the last document instead of dropping you on the "No file open" empty state; plugin-wizard mode restores its whole draft set. If restoring fails (file deleted, out of memory, the sender's grant already revoked), the empty state **shows the actual failure reason** instead of a generic "No file open".

### 19.5 Find & Replace

⋮ → Find, or press `Ctrl+F`:

| Control | Effect |
|---|---|
| `Aa` | Match case |
| `.*` | Regular expression |
| `abc` | Whole word |
| `Prev` / `Next` | Step through **all** matches; after tapping a row in "All results", that match is the baseline for prev/next |
| `×` | Closes the panel and **clears** the query, replacement text and all results (next open starts from an empty panel); the top-bar search icon / back key only **collapses** it, keeping content and results — tapping again expands it as it was |
| Status line | Above the list: progress / `N matches in whole file` / `No matches in whole file`; "All results" opens the full list when there are matches |
| Expand arrow | Reveals the Replace field and the "Replace all (whole file)" button |

In regex mode the replacement text supports `$1`, `$2` backreferences.

Searching and replacing always operate on the **whole file for every document** (paged huge files are scanned page by page with a streaming pass, everything else in a single in-memory pass; progress is visible and cancellable), no toggle needed: results are listed as `absolute line:column`, and tapping one selects and **highlights the match**. Replace has a single entry — "Replace all (whole file)": paged files are rewritten page by page into the on-disk write-back spool and only land on disk on save; fully-loaded files are rewritten in one in-memory pass (undo history resets; reaches disk when you save). Both ask for confirmation first (details in 18.12). The full-results list's scrollbar is now **tappable and draggable** for proportional jumping (20 dp hit area, thumb follows the finger while dragging); the "All results" dialog caps its total height at `min(600 dp, 75% of screen height)` with the list sizing to its content (short lists make a shorter dialog), so it no longer overflows in landscape or on short screens. After tapping a result to locate it, `Prev` / `Next` **use that match as the baseline** — locating and stepping share one full list in one order, so matches beyond the first 500 previewed rows step correctly too.

### 19.6 More Actions Menu

| Group | Items |
|---|---|
| Edit | Undo, Redo (greyed out when no history), Cut, Copy, Paste, Select all |
| Selection | Open link, Translate (both need a selection first; open link also needs a link inside it — see 19.13) |
| Line | Duplicate line, Cut line, Select line, Indent, Outdent |
| Navigate | Go to line (1-based), Go to document start, Go to document end |
| Other | Format code (see 19.10) |

### 19.7 Hardware Keyboard Shortcuts

Available with a hardware keyboard or the system split keyboard:

| Key | Action |
|---|---|
| `Ctrl+S` | Save |
| `Ctrl+F` | Open find |
| `Ctrl+G` | Go to line |
| `Ctrl+Z` | Undo |
| `Ctrl+Shift+Z` | Redo |
| `Ctrl+C` / `Ctrl+X` / `Ctrl+V` / `Ctrl+A` | Copy / Cut / Paste / Select all (system default; the editor does not intercept them) |

### 19.8 Editor Settings

Open the settings panel from ⚙ at the bottom-right of the status bar. All 29 settings are described below, **grouped by category with a horizontal divider between groups** (same order as the tables in this section), plus 2 management entries at the end of the page where **the whole row is tappable**.

**Appearance & Typography**

| Setting | Control | Default | Meaning |
|---|---|---|---|
| Theme | Button | Follows app light/dark when unset (light `light-plus` / dark `github-dark-dimmed`) | The editor's color scheme. **Independent of the app's dark / light mode** — there is no such thing as a system "code editor theme". The picker **dynamically lists every theme in the theme directory** (51 in 6.2.0: dracula, one-dark-pro, nord, github-light, ... plus any theme you imported), **sorted alphabetically (case-insensitive) with a search box at the top**, and the dark/light dot is decided from the theme file's own `type` / background luminance; a theme you picked yourself always wins |
| Font size | Slider 10–24 | 14 | Body font size in sp; follows the system font scaling |
| Line spacing | Slider 0.8–2.0 | 1.0 | Vertical spacing **multiplier** between lines. Below 1 is tighter, above 1 is airier |
| Text width | Slider 0.8–1.3 | 1.0 | Horizontal stretch of characters, **without changing the font size**; raise it on wide screens to reduce horizontal scrolling |
| Ligatures | Switch | On | Renders `->`, `=>`, `!=` as single ligatures in monospace fonts that support them (e.g. Fira Code). **No visible change with the default font** — that is expected |

**Display & Assistance**

| Setting | Control | Default | Meaning |
|---|---|---|---|
| Line numbers | Switch | On | The line-number gutter on the left |
| Gutter divider | Switch | On | The vertical line between the line-number gutter and the text; when off the numbers sit flush against the code |
| Word wrap | Switch | Off | Wraps lines that exceed the screen width instead of scrolling horizontally |
| Highlight current line | Switch | On | Lays a background band across the line containing the caret |
| Highlight block | Switch | On | Shades the innermost code block (inside braces) containing the caret, making nesting easier to see |
| Block guide | Switch | On | Draws vertical indent guides; useful when aligning deeply nested code |
| Show whitespace | Switch | Off | Draws spaces, tabs and line-ending characters — handy for "why is this misaligned?" |
| Show placeholders | Switch | On | Renders `void`, `null` etc. in a more conspicuous style |
| Bracket matching | Switch | On | Highlights the matching bracket when you type or delete one. The pair is drawn with a thin **~1.5dp stroke** (sora's default is 1dp); the earlier 6.2.0 build zeroed the stroke colour, which left only an 11%-alpha background that was effectively invisible — it is visible again now, just thinner |
| Large-file mode | Switch | On | When the content exceeds roughly **2M characters**, automatically turns off syntax highlighting, sticky scroll and the block guide, and limits hex-color hints to the first 10,000 lines so scrolling stays smooth; **manually picking a syntax still keeps highlighting** (that is an explicit request). Turn it off and **every one of those measures is lifted immediately** (full syntax and hints return) — and the hint scan itself is now optimized: lines without `#` are skipped at **zero cost**, the scan **aborts the moment the editor closes**, and each file produces at most **50,000 highlights**, so full-scan mode no longer tanks performance. From 6.2.0 there is **no more "read-only over 32MB"** — any file that fits in memory is editable, and the read-only flag no longer sticks to files opened afterwards |
| File tree multi-line names | Switch | Off | How the file tree shows a name too long for the row: **Off** (default) clips it to a single line with an ellipsis so the trailing ⋮ button always stays visible; **On** wraps the name across lines with an adaptive row height. In both modes **long-pressing a row** equals tapping ⋮ (see 19.3) |

**Scrolling & Positioning**

| Setting | Control | Default | Meaning |
|---|---|---|---|
| Sticky scroll | Switch | On | Pins the declaration of the enclosing block (function / class header) to the top so you always know which function you are in while scrolling |
| Pinch to zoom | Switch | On | Two-finger pinch adjusts the font size. When off, pinching no longer changes the size; the file-tree drawer gesture is unaffected |
| Magnifier | Switch | On | Shows a magnifier above your finger while dragging a selection |
| Line:column panel | Switch | On | Shows a floating "Ln X, Col Y" bubble **while you drag the right-hand vertical scrollbar**. Note: the bubble only exists during that drag (sora's built-in behaviour) — it is **not** a caret-following status readout |
| Panel position | Segmented left/top/right/bottom/center | Center | The **corner where that bubble docks**; each option pins it to the corresponding screen position (top-left / top / right / bottom / center) and it stays put while you drag. 6.2.0 fix: anything other than left/right used to be forced back into FOLLOW mode, which always hugs the right edge — it looked like "nothing happened" when you picked an option |

**Input & Editing**

| Setting | Control | Default | Meaning |
|---|---|---|---|
| Auto completion | Switch | On | Pops up keyword suggestions while typing. Built-in word lists cover XML, HTML, CSS, Gradle, JSON, YAML and other config formats |
| Cursor blink | Switch | On | Whether the caret blinks |
| Selection popup | Switch | On | Shows a Cut / Copy / Paste popup after selecting text, plus Open link and Translate buttons (Open link only shows when a link is detected, see 19.13); it **auto-dismisses and never sits on top of** overlays like the settings page or the navigation drawer, and re-anchors to the new bounds when the editor viewport changes (symbol bar toggled, search panel expanding, …) so it never floats over the bottom symbol bar / pagination bar |
| Symbol bar | Switch | Off | Shows a horizontally scrollable strip of symbols (`{}()[];:,=+-*/<>&\|!?'"._@#$%`) at the bottom. Tapping one inserts it through exactly the same path as the soft keyboard, so tapping `(` auto-completes `)` and tapping `"` pairs quotes |
| Tab width | Segmented 2/4/8 | 4 | How many spaces a Tab key press or auto-indent occupies; the block guides follow it |
| Line separator | Segmented LF/CRLF/CR | LF | Which line ending **newly inserted lines** use from now on. It **does not rewrite line endings already in the document**. LF is for Unix/Linux, CRLF for Windows, CR for classic macOS |

**Startup & Restore**

| Setting | Control | Default | Meaning |
|---|---|---|---|
| Restore last opened files | Switch | On | On a cold start, and when coming back from recents after the process was reclaimed, automatically reopens the last tabs, unsaved edits and page numbers (the session cache) plus the last opened document. **Turn it off and nothing is recorded and nothing is restored**: the editor goes straight to the "no file open" empty state, the stored session and "last opened" are cleared the moment you switch it off, and no record is written while it is off (including the exit fallback) — turning it back on starts recording and restoring from empty, so **files from before the switch-off never come back**; the "restored last opened…" toast is no longer shown either |

**Management entries** (the last two rows of the page; **the whole row is tappable** — anywhere on the row, including the "Manage" label, opens the dialog on top of the still-open settings page)

| Entry | Description |
|---|---|
| Syntax & theme files | Tabs list **built-in plus imported** themes and grammars. Built-in items are marked "Built-in" and read-only; "Import files" opens the system file picker with **multiple selection**, validates content (a theme needs `colors`, `tokenColors` or `settings`, and a grammar must declare a `scopeName` that does not clash with an existing one), writes into the app's private directory and **takes effect immediately** — every rejected file reports its reason. Imported items get a delete button: the registry has no hot-remove API, so already-loaded items **apply their deletion after a restart** |
| Translation APIs | The three built-in channels (Bing / Google / MyMemory) each have a switch, and a switched-off one **no longer appears in the "Choose a translation method" list**. Below you can **add a custom LibreTranslate-compatible endpoint** (name + URL + optional key, with a "Test" button to verify connectivity right there) and delete it |

### 19.9 Syntax Highlighting

- Tap the palette icon in the top bar to open the language list (60+ languages plus `Auto` and `Plain Text`; added zig, smali, nim, protobuf, graphql, viml, luau, dot, brainfuck, gitignore, minecraft-lang and more — driven by `assets/textmate/languages.json` and its extension map, and **grammars you imported manually show up here too**); the list is **sorted alphabetically** (case-insensitive, `Auto` participating via its localized label) and has a **search box** at the top (clearable, with a hint when nothing matches)
- By default the language is inferred from the **file extension** and shown as `Auto (by extension)`; the manifest's extension rules act as a fallback behind the built-in guess (existing built-in branches stay first, so behavior is unchanged)
- Picking a language manually makes the current tab remember it and override the extension guess; switching back to `Auto` restores the guess
- Grammars still load in the background for the first few seconds after a cold start, so a file opened during that window may briefly have no highlighting; it appears automatically once loading finishes

### 19.10 Code Formatting

| Aspect | Description |
|---|---|
| Supported types | `json`, `json5`, `jsonc`, `yaml`, `yml`; **other types grey the menu item out** so there is no "tapped and nothing happened" |
| How JSON is handled | Token-preserving re-indentation — only indentation and post-colon spacing are recomputed; numbers, strings, escape spelling, key order, JSON5 single quotes and trailing commas are carried over verbatim |
| How YAML is handled | Only three provably safe things: block scalars (`\|` / `>`) preserved byte-for-byte, leading tabs expanded to spaces, trailing whitespace and blank runs cleaned. **Indentation levels are never reordered** |
| Validation | Invalid content (unbalanced braces, unterminated strings, ...) shows "Cannot format" and **leaves the document completely untouched** |
| Undo | One formatting run is a **single undo step**; one `Ctrl+Z` reverts everything |
| Why not XML | The platform XML serializer is a pretty-printer, not a value-preserving re-indenter: it normalizes attribute quotes, strips whitespace-only text nodes and may drop a DOCTYPE internal subset. That conflicts with "touch whitespace, never touch values". The XML this app deals with is mainly AndroidManifest and layout files, which Android Studio already formats |

### 19.11 Known Limitations

- **Git integration** is not provided yet


### 19.12 Windowed Mode (Very Large Files)

Files over 16 MB (as well as files rejected by the memory pre-check because the whole file does not fit in the heap) are no longer rejected with "File too large". Instead they are opened in **windowed mode** automatically — an Android-scaled take on EmEditor's "spill to disk + section window" architecture:

- **The whole file never enters memory**: opening streams one scan to build a tiny index of "byte offset of each page start + total line count" (only tens of KB even for 10 GB files); the editor only loads the **current page** (up to 2000 lines, with an approximately 1 MiB byte limit that may end a page earlier; an overlong single line can occupy one page);
- The info bar labels the character count with **"this page"** (that figure is the current page's characters, not the whole file); line numbers there are **absolute**, calculated from the actual line counts of preceding pages. The editor's own gutter numbers are **page-relative** (each page restarts at 1);
- **The pager really switches pages**: edits on the current page go into a spool first, then the new page is read from disk. "Go to line" takes an **absolute line number** and jumps to the target page automatically;
- **Undo/redo and formatting apply to the current page only** (the undo stack resets on page switch). Find/replace **always operates on the whole file** regardless of paging: pages are scanned one by one with visible, cancellable progress, results are listed as `absolute line:column` and tapping one jumps to that page with the match highlighted. "Replace all (whole file)" rewrites page by page into an **on-disk spool** (memory stays at one page) that is streamed into the file on save; matches spanning an actual page boundary are detected, **skipped and reported**, never half-replaced across the seam;
- **Switching tabs does not cancel a running replace**: it keeps going in the background — while it runs, the replaced tab is read-only and saving/page-switching/starting another replace are blocked (other tabs are unaffected); once it finishes, returning to the original tab shows the "replace finished" result banner. Only closing the replaced tab aborts the replace (the original file was never touched by it, so it stays intact);
- **Saving = original file + edited pages**, streamed together: unmodified pages are **byte-copied verbatim** (no decode round-trip), edited pages are re-encoded with the file's charset; the result is written to a temp file and atomically swapped in, then the page index is rebuilt. Saving runs on a background thread and survives leaving the editor ("save and exit" loses nothing);
- Changing the charset **rebuilds the index** with the new encoding and returns to page 1 (same semantics as a full reload, edits are overwritten);
- **Save As is not supported** in this mode (the whole document is not in memory — it could only write out the current page) — save to the original file instead. If index rebuilding fails after a save, the tab is locked read-only with a hint to reopen the file.

### 19.13 Selection Menu: Open Link & Translate

When text is selected, the floating selection popup gains two buttons next to Cut / Copy / Paste / Select all (the top-bar ⋮ menu has the same entries, so they stay reachable when the "Selection popup" switch is off):

- **Open link**: auto-detects URLs in the selection — `http(s)://…` links and bare domains (trailing punctuation is not part of the URL). One match opens in the system browser right away, several show a picker; **when no link is detected the icon / menu entry is not shown at all** (no dead entry that only toasts an error). Only `http` / `https` are allowed (`javascript:`, `file:` and the like are rejected).
- **Translate**: first a "Choose a translation method" dialog — the online channels shown there follow the "Translation APIs" switches and custom endpoints (see 19.8), plus system translation; once inside an online result page **the target language defaults to the language the app itself is in** (Chinese UI → Simplified Chinese, English UI → English, and so on; each channel spells it differently — Bing `zh-Hans`, Google / MyMemory / custom `zh-CN` — falling back UI language → same prefix → Simplified Chinese, with the default chip placed first in the language strip). Tap a language chip to change it:
  - **Bing Translator** (online): [bing-translate-api](https://github.com/plainheart/bing-translate-api)'s request flow is ported into the app (fetch the credentials from `bing.com/translator`, then POST `ttranslatev3`); the source language is auto-detected. Tap a target language to get the result, which **can be copied**. Over-long text (1000 chars for languages outside the whitelist, 3000 for whitelisted ones, 5000 on the China node) and rate-limit / captcha responses are reported clearly and can be retried; the API host adapts to the network (it re-sends via the other node when `www` answers empty or 302s to `cn`).
  - **Google Translate** (online): the **free anonymous** gtx channel on `translate.googleapis.com`, source language auto-detected. The endpoint answers a "Sorry" risk-control page over HTTP/2, so this channel **forces HTTP/1.1**; when rate-limited it clearly suggests retrying later.
  - **MyMemory Translate** (online): the **free anonymous** channel on `api.mymemory.translated.net` (translation-memory backfill, 5000 chars per day); exceeding the quota reports "daily quota exhausted". The source language is probed first and **when the reply echoes the source text, the request is re-sent with the explicit language pair the probe reported** (measured on 2026-10-31: English → Chinese echoes under `autodetect`, while `en|zh-CN` returns Chinese right away); the 500-char-per-request cap is absorbed by **splitting along line breaks** (the newlines between pieces are restored verbatim), and if not one piece comes back translated the app reports an error instead of passing the original text off as a translation.
  - **Custom endpoint** (online): a **LibreTranslate-compatible** instance you added under "Translation APIs" (self-hosted or a reachable public one), speaking `POST <url>/translate` with an optional key; reachability depends on the URL you enter, and the "Test" button verifies it right where you add it.
  - **System translation**: lists every app on the device that can process text (`ACTION_PROCESS_TEXT`, e.g. Google Translate); tapping one hands the selection to that app.
- All of the above only read the selection and never modify content, so they work on read-only files too.


---

## XX. Files

The Files entry in the bottom bar is a built-in file manager: two panes side by side, each browsing independently, with copy and move flowing between them.

### 20.1 Layout

| Area | Contents |
|---|---|
| Page header | ☰ sidebar toggle, current directory name, ⋮ more actions |
| Path bar | Breadcrumbs; tap any level to jump there |
| Panes | One list on each side, with a draggable divider between them |
| Bottom bar | Forward / back / up, plus paste, create and delete shortcuts |

- Each pane keeps its own browsing stack, so **back** and **forward** only affect the current pane
- Going up level by level reaches the root directory; the list then appends a "File settings" row at the end
- The **filter** box at the top of the list only affects the current pane's display
- Single-pane / dual-pane layout and pane ratio can be switched in settings
- File icons are coloured by type (images, video, audio, documents, code, archives and more each have their own colour) instead of a wall of grey icons

### 20.2 Selection & Actions

- Long-press any item to enter **selection mode**; the bottom bar becomes a selection bar with select all / invert / same type, and "Exit" in the top-right
- The long-press menu (outside selection mode) adapts to the item: select / copy / move / rename / compress / extract / add to archive / open with / share / compare / hide or unhide / add bookmark / properties / delete. Actions that do not apply are not shown (for example folders have no "Open with", and entries inside an archive have no "Move")
- **Copy and move**: in dual-pane mode a short tap sends the selection straight to the other pane's current directory; when the other side is not writable, you are in single-pane mode, or both panes share a directory, it falls back to "pick up → walk to the target and paste" (a paste button appears at the bottom right). Long-pressing copy / move always picks up, so you can choose the destination yourself
- **Batch rename**: entering selection mode turns the same entry into a batch rename, with templates (`#p` stem, `#e` extension, `#n` number, `#z` padded number, `#f` full name, `##` literal hash), find/replace (regex with `$1` groups), case unification, and a preview before execution
- "Properties" works on a whole selection; long-press any row to copy that value
- Name collisions offer a three-way choice: skip / overwrite / keep both, with an "apply to all remaining"
- A source identical to the destination is rejected outright and creates nothing
- Deleting a system directory adds an extra warning
- Deletes go to the **recycle bin** by default (can be disabled in settings), so an accidental delete is recoverable

### 20.3 Bookmarks & History

**Swipe up** on the bottom navigation bar to open the Bookmarks and History sheet:

| Tab | Notes |
|---|---|
| Bookmarks | Long-press any folder to add it; tap to jump there |
| History | Records real directories only; tapping one navigates without adding a new entry |

### 20.4 Left Sidebar

The ☰ in the page header opens the sidebar, in three sections from top to bottom:

| Group | Contents |
|---|---|
| Storage | Storage usage bar (used / total); tap to open the internal storage root |
| Open | Code editor, terminal, extract APK |
| Manage | Background tasks, recycle bin, file settings, remote management |

Bookmarks and history are not in the sidebar; they live in the sheet opened by swiping up from the bottom bar (see 20.3).

### 20.5 Search

⋮ → Search to look recursively inside the current pane's directory:

| Option | Notes |
|---|---|
| Keyword | Plain text; with "Regular expression" checked it is treated as a regex |
| Include subfolders | Off means only the current level |
| Case sensitive | Off by default |
| Match file contents | Read line by line, scanning at most the first 8MB of each file — multi-gigabyte videos and logs are never read into memory whole |
| Min / max size | In bytes; leave blank for no limit |

- Advanced options are collapsed by default
- Results land in a persistent panel that can be filtered and closed; tapping a result jumps to it
- The panel can be expanded into a **full-page result list**; its top-right "Search in results" only filters what has already been found and never rescans the disk. It applies after you tap Search / press Enter
- Secondary filtering runs on a background thread and matches **file names only**; while the search is still running it waits for the result stream to settle first, so a growing list is not re-filtered on the main thread over and over
- Search can be **stopped** at any time; results cap at 2000 by default (adjustable or unlimited in settings), and exceeding it reports that the limit was reached
- The search history dropdown can refill the field, capped at 15 entries, repeats move to the front, removable one by one

### 20.6 Archives

Tap a zip / 7z / tar archive, or one of their gzip, bzip2, xz or zstd outer layers, to browse it **in place**; the path bar looks like `archive!/inner/path` and the back key exits layer by layer.

- The real format is detected by **magic bytes**, so a renamed file is still recognised correctly
- Text files inside an archive can be edited directly; on save you are asked whether to **write back into the archive**. If that fails it falls back to "Save as" and keeps your changes
- Archives that cannot be written are marked **read-only**, and write actions are greyed out
- The "in archive" badge means the entry is still packed, not extracted
- Formats without a central directory (7z, tar) report "indexing… N entries scanned" when opening a large package
- `cpio` / `ar` are not supported

**Compress**: select items and choose Compress. Formats are zip / tar / tar.gz / tar.bz2 / tar.xz / tar.zst; only zip supports **AES-256 passwords** and **split volumes**, and the others explicitly say they will not be encrypted.

**Extract**: defaults to alongside the archive, changeable to a chosen directory in settings.

### 20.7 Image Viewer

Tap an image to open it: pinch zoom, drag to pan, double-tap zoom, paging within the folder, GIF playback. The top shows "Image N of M".

### 20.8 APK Info

Tap an `.apk` to open its info page: package name, version, version code, size, min / target SDK, permissions, signing certificate (SHA-256 fingerprint and issuer), plus **Install**, **Share file** and **Copy package name**. A package with no signature says so explicitly.

### 20.9 File Settings

The "File settings" row at the end of the root directory's list; changes take effect immediately:

| Group | Options |
|---|---|
| Browsing | Default start directory, single / dual pane, pane ratio (variable / locked / reset on entry), row density, search result limit (including "Unlimited"), show hidden files, manually hidden items, multi-line file names, recycle bin, move overwritten files to the recycle bin first |
| Back behavior | Whether the back key goes up a level first or exits the app, and whether to remember the last directory |
| Misc | Root scope (panes beyond it jump back), archive read-only hint, back up archives to `.bak` before writing back, default open-with management, cache size display and "Clear cache" |

- Default sort and order, directories first and similar options belong to the **current pane** and live in the sort menu above the list
- Compression format, level, password and split volumes are chosen in the "Compress" dialog; extraction target and overwrite policy are chosen in the "Extract" dialog
- "Default open-with management" is the same page as "Manage" in the "Open with" help dialog (see 20.10)
- These settings are exported and imported together with the global UI configuration

### 20.10 Open With

Long-press a file → "Open with" opens the unified dialog. The title sits on the left of the top bar, with search and help on the right; the bottom-left "Type" dropdown switches between **Built-in / Plugins / Linux apps / Suggested / All**, and "Close" is on the right. Each category shows only its own candidates, so they never squeeze each other out of the dialog.

**Built-in capabilities**

- A compact 3-column grid with small icons and short cards; tap the section header to **collapse / expand**
- Tap a tile to open with that capability; long-press for details (component, MIME, suffix) and to "Set as default for this suffix" or remove the default
- Capabilities come from `assets/config/file_types.json`: text / code go to the editor, images to the viewer, Markdown to the reader, APKs to the info page, fonts to the font viewer, archives are mounted for in-place browsing, and so on
- Unknown suffixes still show the full built-in list, so a user who deliberately wants a tool is never blocked
- Entries inside an archive are extracted to a temporary copy automatically before opening; no manual extraction step is required

**Plugins**

- "Plugins" is its **own category** in the dropdown, no longer nested under the built-in grid; "All" also lists them alongside system apps
- Only **installed plugins that declare `openWith`, accept files and match the MIME** are listed
- In the Plugins category the top search box is the plugin search ("All" keeps a separate search box inside the plugin section), filtering by plugin display name / plugin ID / description / `openWith.label`
- Tapping a row hands the current file to that plugin: `openData` carries `kind=file`, `uri`, `name`, `mime` and `filePath`; the file is **not** copied into `.incoming/`, and the plugin reads the original
- With no matching plugin the section explains that; when plugins exist but the search has no hit it shows "No matching plugins"
- Long-press a plugin row for details and to make that plugin the default opener for the suffix (`plugin:<plugin ID>`)

**Linux apps**

- Reads `.desktop` files from the current backend and keeps only programs whose `Exec` declares `%f/%F/%u/%U` — a program without a file placeholder still asks for a file after launch, so listing it would imply the file was handed over
- Scanned locations: the user's `~/.local/share/applications`, `/usr/local/share/applications`, the backend's own applications directory, and the Flatpak / Snap export directories; duplicates are collapsed by file name
- No restart needed after installing an app: the refresh button next to the section title re-reads the list (local containers also invalidate the cache by directory mtime)
- `MimeType` must match the current file's MIME; an empty list is treated as a general file handler, and wildcards such as `text/*` match by major type
- Tapping a row fills the real path (`%f/%F`) or `file://` URI (`%u/%U`) into the command: with an existing session it starts in the same X display, otherwise it creates a single-app session and opens the viewer
- The Linux apps category uses the top search box; in the All category the section keeps its own search box, filtering by name / comment / command
- Long-press a row for details and to make that graphical app the default opener for the suffix (`gui:<desktop path>` or `gui:exec:<command>`)

**Suggested / All**

- "Suggested" lists only the apps the system considers suitable for that MIME; "All" lists every app that can handle the file
- The query runs on a background thread so the first opening does not stutter; the search box filters by app name
- Each suffix can be bound to one default opener, used the next time the file is opened directly. Bind or remove it in the details dialog, or review and remove bindings under "File settings → Default open with" (built-in and system apps can also be switched there; plugin and Linux app defaults are set by long press)

### 20.11 Side-by-Side Compare

Select **exactly two** items in the file list (two files, or two folders) and the long-press menu offers "Compare":

- Two files: shows content differences side by side, useful for comparing two versions of a config, log or source file
- Two folders: recursively compares the directory trees and lists entries only on the left, only on the right, or with different content
- One file plus one folder has nothing comparable, so the menu does not offer it
- Compare is read-only and never modifies either side

---

## XXI. FAQ

### 21.1 FAQ (Q1-Q35)

Q1: How to get more plugins?
A: Install official plugins from the "Repository" page, or develop your own plugins.

Q2: Are plugins safe?
A: From 7.1.0 every TPK carries a **JAR v1 signature**, and the install identity is the fingerprint of the signing certificate rather than anything written inside the package. Official certificates, the local default key and keys or certificates you import are trusted; any other signature asks for confirmation before installing and can be trusted later on the plugin trust page. A signed plugin cannot be updated by an unsigned package, and replacing the signer shows a strong warning before the update is allowed. Installed files are checked as well: each plugin runs from a **private mirror** with an integrity fingerprint, so if any program file changes (including `plugin.json`), loading shows an Ignore / Uninstall / Exit prompt, and only Ignore loads the current files. Plugins have no declarative permission sandbox, so only obtain plugins from trusted sources.

Q3: Where is the working directory?
A: Default path: /storage/emulated/0/UIN_Tool/

Q4: How to use the terminal feature?
A: Click "Dev" > "Open Terminal". The rootfs ships inside the app and is unpacked offline on first use — no download required.

Q5: Native plugin compilation fails?
A: The current native plugin compilation feature is temporarily disabled (Android environment lacks tools.jar support). It is recommended to use Web plugins or compile on a PC.

Q6: Web plugin changes not taking effect?
A: Close and reopen the plugin; no recompilation needed.

Q7: How to manage plugin permissions?
A: Since 7.1.0 declarative plugin permissions are removed, and plugins have no separate permission page. When a plugin needs a system capability, the host requests the permission from the system; check the host authorization state in "Manage" > "App permissions".

Q8: App crashes, what to do?
A: Reopen the app (it will automatically display the crash log), check the runtime log to analyze the cause, or clear app data and reinstall.

Q9: How to customize UI colors?
A: In "Manage" > "UI Personalization", adjust color configurations.

Q10: How to update UIN Tool?
A: Automatic detection of new versions on startup, or manually check in "Manage" > "Check for Updates".

Q11: Repository page fails to load?
A: Check network connection, pull to refresh to retry, configure mirror sites in "GitHub Acceleration".

Q12: Slow plugin download speed?
A: Enable CDN acceleration in "GitHub Acceleration", check more mirror sites.

Q13: Widget not showing plugins?
A: Check if the widget has configured plugins, try reconfiguring, refresh the widget list.

Q14: Is there an onboarding page on first launch?
A: The onboarding page is automatically displayed on first install or version update.

Q15: No shortcuts when long-pressing app icon?
A: Requires Android 7.1+ system; some third-party launchers may not support it.

Q16: What is force update?
A: When the Release Tag format is {version code}-{version name}-1, users are forced to update and cannot skip.

Q17: How to export development templates?
A: Click "Export Template" on the "Dev" page; the 7 built-in packaged plugins are copied to `/storage/emulated/0/UIN_Tool/templates/` and a README.txt is generated.

Q18: What does the icon tint toggle do?
A: When enabled, all icons use theme color tinting; when disabled, icons keep original colors.

Q19: How to restore UI configuration?
A: Click the "Reset" button in "UI Personalization".

Q20: How to view version update content?
A: Click "Manage" > "Documentation Center" > "Changelog"

Q21: How to create a Web plugin with backend?
A: Click "Create Plugin" > Select "WebView + Backend" > Fill in backend startup command (default `sh scripts/start.sh`). The wizard auto-generates `scripts/start.sh` and `scripts/backend/server.py`; the backend runtime environment (built-in Debian container / real Termux) is globally configured in "Backend Runtime Settings" on the "Manage" page.

Q22: What needs to be installed for the backend?
A: The startup script `scripts/start.sh` detects the interpreter and runs `apt install -y python3` inside the container if missing (the only dependency command), no need to manually install third-party libraries.

Q23: How to use the plugin notice feature?
A: Add the notice field in plugin.json; it is automatically displayed on first opening.

Q24: What languages does the code editor support?
A: Supports 30+ programming languages, including Java, Kotlin, Python, JavaScript, TypeScript, HTML, CSS, JSON, XML, Markdown, Shell, SQL, Go, Rust, PHP, Ruby, Swift, Dart, Lua, Scala, Perl, Haskell, Elixir, Erlang, Clojure, Groovy, Dockerfile, Makefile, INI, Properties, TOML, YAML, etc.

Q25: Where is plugin data stored?
A: Plugin data is stored in /storage/emulated/0/UIN_Tool/plugins/{pluginId}/data/ directory, KV data is stored in SharedPreferences. Data is automatically preserved when plugins are updated.

Q26: How to clear plugin data?
A: Web plugins can use UINPlugin.clearStorage() and UINPlugin.clearCache(), or uninstall the plugin in "Plugin Management".

Q27: Is plugin permission status persisted?
A: There is no separate plugin permission status any more. What a plugin can use depends only on whether the host already holds the matching Android system permission.

Q28: How to reset plugin permissions?
A: There is nothing left to reset. Since 7.1.0 declarative permissions are removed, and the old interfaces (`getPermissionState` / `setPermissionState` / `clearPermissionState` and so on) only remain for compatibility and no longer take effect. To revoke a system permission, change the host app permission in the system settings.

Q29: How to create a CUI terminal plugin?
A: "Dev" > "Create Plugin" > Select "CUI Terminal", the 4-step wizard auto-generates `scripts/script.py` example script and startup command configuration; it runs in a full-screen terminal after opening.

Q30: How to declare permissions in plugin.json?
A: You do not need to. Since 7.1.0 the `permissions` field is deprecated: it is still parsed for old plugins but no longer participates in any allow or deny decision, and the wizard no longer generates it.

Q31: Why is there no backend after importing a "WebView + Backend" plugin?
A: The old packager only packaged `web/` for Web plugins, not the `scripts/` backend files, requiring manual placement in the installation directory. Since v5.2.0, packaging recursively includes the entire project directory (`scripts/`, `scripts/backend/server.py`, `start.sh`, etc. all included in the TPK), no manual placement needed; also, the wizard-generated `entry` has correctly pointed to `web/index.html` since v5.1.0.

Q32: Why is there no permission prompt when opening a plugin now?
A: Since 7.1.0 declarative plugin permissions are removed, so no permission prompt appears when opening a plugin. If the plugin is not signed with the official certificate, the first run of a plugin with a backend still shows a risk notice.

Q33: What is the neumorphism style?
A: Neumorphism is a UI design style that makes interface elements appear to emerge from or sink into the background through soft concave-convex light-shadow effects. Select "Neumorphism" in "Manage" > "UI Personalization" > "Style" to switch the whole app; it is mutually exclusive with Default and Miuix. The legacy switch on the "Effects" page remains compatible — turning it on is the same as selecting this style.

Q34: How to switch the app language?
A: In "Manage" > "UI Personalization" > "Language" page, you can directly switch the app display language (Chinese/English, etc.) without changing the system language; switching takes effect immediately.

Q35: How to adjust the transparency of glass effect or neumorphism?
A: In "Manage" > "UI Personalization" > "Effects" page, after enabling glass effect or neumorphism, a transparency slider appears; drag it to preview and adjust the effect in real-time.

Q36: Installing a new version fails with "App not installed" or a signature mismatch?
A: From 7.0.0 on the app uses a new signing key, which differs from older builds, so the system refuses to install over them. Uninstall the old version first; uninstalling clears app data, so back it up beforehand.

Q37: What is the Miuix skin, and why does the theme colour stay the same after switching?
A: Miuix is the experimental third skin added in 8.2.0, with HyperOS-like forms. It inherits the current palette and effects on first entry, then saves its own settings; returning restores that configuration. Light/dark mode and gradient remain global. Colours can still be changed under "UI Personalization" > "Colors".

Q38: What is the Liquid Glass skin, and why is there no blur on older Android versions?
A: Liquid Glass is the fourth skin added in 8.3.0. With the glass effect enabled, navigation and drawers sample the page content behind them; cards, buttons and fields sample the theme background. Android 12 adds blur, Android 13 adds lens refraction, and Android 11 or below uses translucent theme colours. Disabling the glass effect stops backdrop sampling. Separate windows do not sample across windows: dialogs retain the theme background and dropdowns use opaque `surfaceVariant` with a thin outline. First entry inherits the current palette; later switches restore this style's settings, while light/dark mode and gradient remain global.

---

## XXII. Contact Support

### 22.1 Contact Information

| Channel | Contact Info |
|---|---|
| Email | undefinedinvalidnull@outlook.com |
| GitHub | https://github.com/Undefined-Invalid-Null/UIN-Tool |
| Plugin Repository | https://github.com/UIN-Tool-Plugins |
| QQ Group | 511875883 |

---

| Item | Info |
|---|---|
| Document Version | 8.3.0 |
| Last Updated | December 13, 2026 |
| Corresponding App Version | v8.3.0 (Build 32) |

---

© 2026 UIN Team. All Rights Reserved.
