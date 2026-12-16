# UIN Tool Changelog

This document records all important version updates and feature changes of UIN Tool.

---

## Version Naming Rules

- **Major version**: Major architectural changes or incompatible API modifications
- **Minor version**: New features, backward compatible
- **Patch version**: Bug fixes, backward compatible

---

## [8.3.0] - 2026-12-13

> Adds a fourth "Liquid Glass" skin: live blur and rounded refraction over the page background, peer to Default / Neumorphism / Miuix and switchable at runtime. It inherits the current palette on first entry and saves its own settings afterwards.

### Liquid Glass skin

- "Manage" > "UI Personalization" > "Style" gains a fourth card, **Liquid Glass**; the four skins are mutually exclusive and switch the whole app
- Uses `io.github.kyant0:backdrop:2.0.2` (Apache-2.0): the theme root records the page background into a `LayerBackdrop`, and buttons / cards / fields / chips sample it with `drawBackdrop` for vibrancy, blur and rounded lens refraction
- Form language: capsule buttons, 24dp cards, 28dp dialogs, 16dp fields, a 1dp highlight edge and zero Material elevation; type sizes stay at the default so compact lists are not squeezed
- **Liquid Glass is a form skin, not a fixed palette**: first entry inherits the current palette and effects, then restores its own saved settings; every glass tint comes from the current palette
- On Android 11 and below, where `RenderEffect` is unavailable, it degrades to a translucent theme tint with large corners and a 1dp outline; Android 12 adds blur and Android 13 adds lens refraction
- Text fields always show a visible border; dropdowns keep an opaque `surfaceVariant` container, so the white inner layer with a grey glass ring cannot return
- Liquid Glass navigation and drawers sample the page content behind them, while controls sample the theme background; navigation retains the `surfaceVariant` tint and the system bar follows the page background by default

### Build

- Adds `io.github.kyant0:backdrop:2.0.2`; its Android variant requires compileSdk 37 / minor 2, Compose 1.13 and minSdk 21, all matching the project
- Version 8.3.0 / versionCode 32; Kotlin 2.5.0, Compose BOM 2026.12.00 and Material 3 1.5.0 unchanged
- targetSdk stays 28; minimum Android 7.0 (API 24)

### Fixes and hardening

- Hardened plugin network/download limits, cancellation, permission/page callbacks and install/update concurrency; constrained download names and plugin file paths
- Made plugin, rootfs, backup, signing-file and archive replacements rollback-safe where possible; backup restore does not automatically establish a new trusted baseline, and archive extraction checks symlinks, path traversal and available space
- Fixed large-file/editor and SAF save rollback/encoding edge cases, plus failure cleanup for caches, trash, FTP/HTTP servers and PRoot sessions
- Improved concurrency and recovery in startup, update downloads, keystore and repository refresh; fixed the plugin bridge and related compilation errors

---

## [8.2.0] - 2026-12-12

> The unified UI framework lands: Default, Neumorphism and Miuix (experimental) become three peer skins with instant switching, while pull-to-refresh, scrollbars, dialogs, bottom navigation and system bars are brought onto the same components.

### Three peer skins

- "Manage" > "UI Personalization" > "Style" now shows three style cards: **Default (Material 3)**, **Neumorphism** and **Miuix (experimental)**. Selecting one switches the whole app to it; the three are mutually exclusive
- The legacy `enableMiuix` / `enableNeumorphism` switches remain compatible: turning a switch on is the same as selecting that style, so the switch and the style cards can no longer disagree
- Miuix is a **form skin, not a new palette**: switching keeps the current theme colours, light/dark mode, glass / ripple / font and gradient, and replaces only corner radii, sizes and type sizes. Cards and dropdowns no longer turn opaque white after switching
- Miuix form language: centred large-title top bar collapsing to 52dp, capsule buttons, squircle cards and dialogs, 44dp button height, 24 / 16 / 13 / 20sp type, press-to-sink feedback, elastic overscroll and large-radius overlay hints
- Default and Neumorphism now use the same unified component layer: shadows, dialogs, text fields, dropdowns and bottom navigation share one structure across all three skins
- Existing miuix configurations migrate automatically (preset version 4): the old preset that forced the glass effect off and left the old palette behind is repaired, while user-modified colours are preserved
- Style configurations are still stored per style and never overwrite each other; language, tab order, widgets and gradient remain global settings and do not change with the style

### Unified components and interactions

- New unified container layer: `Scaffold` / `Surface` / `Card` / top bar / drawer / bottom sheet / buttons / Badge are all wrapped by Unified components, giving page visuals a single entry point
- Unified pull-to-refresh: plugin management, repository, logs, permissions, backup, file lists, APK extraction and the GitHub mirror share `UnifiedPullToRefreshBox`; Miuix uses the HyperOS indicator with "Pull down to refresh / Release to refresh / Refreshing… / Refreshed" hints
- Miuix long lists gain a draggable fast scrollbar that works together with the collapsing large title
- Text fields are unified as `UnifiedTextField`: Miuix always draws a visible border and follows the theme colour when focused; the plugin input-request dialog also uses the unified field
- Dialogs / bottom sheets / toasts are unified: Miuix uses squircle dialogs with a 0.92 → 1.0 spring entrance and 22dp rounded overlay hints; Default / Neumorphism keep their previous look
- Dropdown menus lose the white inner layer and grey glass ring; selected items now use the unified checkbox
- The plugin page, plugin management, repository and code editor move onto the unified component layer, so buttons, cards, dividers, search fields and progress bars no longer have separate implementations per style

### Navigation and system bars

- The main bottom navigation becomes an opaque `surfaceVariant` capsule: it is no longer pure white and does not let scrolled content show through in glass mode; non-neumorphic styles add a 1dp `outlineVariant` border with no shadow, while Neumorphism keeps its raised look
- Unselected navigation items use the theme navigation colour while they are still the factory grey; custom unselected colours are respected
- The system navigation bar now follows the page background across the main screen, theme, onboarding, plugin host and XML launch themes, fixing the white strip in light mode
- The file manager bottom bar and file-page dropdown menus now use `surfaceVariant`, matching the main bottom navigation

### Fixes

- Fixed `updateBoolean` silently doing nothing when the configuration had no `experimental` section, which made some switches unresponsive
- Fixed plugin list cards under Miuix clipping their version / category line because of the fixed 72dp height
- Fixed double locking in the disk cache `memPut`
- Fixed the bottom navigation showing scrolled content through it and looking grey in glass mode

### Build and compatibility

- Kotlin 2.5.0, Compose BOM 2026.12.00 (foundation / ui / animation 1.13.1), Material 3 1.5.0, Lifecycle 2.10.0
- Added `top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc04` as the experimental third skin, excluding the Android-unneeded `kotlin-dom-api-compat`
- Removed the unused `io.github.sridhar-sp:neumorphic`
- Minimum Android version 6.0 → 7.0 (API 23 → 24); targetSdk remains 28; compileSdk 37 (minor 2)
- CI adds a Material 3 import boundary check so new code cannot bypass the Unified layer
- Version 8.2.0 / versionCode 31

## [8.1.0] - 2026-12-05

> Graphical Desktop 2.0 and an expanded Open With: the launcher gains favorites/recent, and plugins plus Linux graphical apps can be made the default opener by long press.

### Graphical Desktop 2.0

- The launcher adds All / Favorites / Recent filters; the star on each app card toggles a favorite, and favorites/recent entries are stored per backend
- Launching from the viewer's program panel records the app as recently used, so it appears in the launcher next time
- Tapping another app while a session is preparing now asks "The current session is still preparing. Stop it and start this app?" before replacing it, so an in-progress desktop install is not killed silently
- The foreground notification adds an Open action next to Stop
- The launcher remembers the last resolution you selected and reuses it next time
- A single-app session starts a placement-only openbox: the program window is centered at about 90% of the screen, keeps black margins around it, can be moved freely by dragging its title bar, and can be maximized/restored by double-tapping the title bar; it no longer sticks to the top-left corner or fills the screen so completely that it cannot move
- Panning also works at the fit scale: three fingers shift the whole picture within the black margin so a program stuck at an edge can be moved somewhere comfortable
- The toolbar now docks to the screen edge by default: a horizontal strip along the top in portrait, a vertical strip along the left in landscape; while dragging the handle it only snaps when the panel actually reaches an edge (top/bottom horizontal, left/right vertical), and stays a floating grid in the middle
- Resolution presets are trimmed to four common sizes (1024 x 768, 1280 x 800, 1920 x 1080, 2560 x 1600), still labelled with the full width × height; a Custom option accepts any width × height (width 320–8192, height 240–8192, up to 12 million pixels)
- The grid toolbar gains a drag handle to the left of its title: the whole panel can be moved; dragging toward the top/bottom switches to a horizontal row, toward the left/right to a vertical column, and a short drag keeps the grid; the vertical strip shrinks to its content (roughly 60–75dp), showing only the handle, input chips and icons, with the two chips stacked and spaced out so neither side is left blank; the grid has a fixed width so portrait and landscape use the same columns and landscape is no longer stretched into one long strip
- Fixed panning suddenly locking after zooming in and one-frame pinch jumps: panning always keeps a movement margin and each frame scales by at most 0.7–1.4×

### Open With

- New "Linux apps" section: filters `.desktop` entries by `MimeType` and `Exec`, listing only programs that declare `%f/%F/%u/%U`; tapping fills the real path or `file://` URI into the command, launching in the existing X display or creating a single-app session
- Plugin rows and Linux app rows support long press to open details and set the suffix default to `plugin:<id>`, `gui:<desktop path>` or `gui:exec:<command>`
- The All section lists plugins, Linux apps and system suggestions side by side; plugins and Linux apps keep their own search fields, while system suggestions use the top search box
- The Linux app list now scans `.desktop` files in a single process and also covers the XDG user directory, `/usr/local`, and the Flatpak / Snap export directories; the list is cached per container and persisted, and a refresh button next to the section title re-reads it after installing an app
- Version 8.1.0 / versionCode 30

## [8.0.0] - 2026-12-04

> Built-in graphical desktop: Xvfb and x11vnc installed on demand, with a pure Kotlin VNC client; the merged-usr rootfs makes the package smaller.

### Graphical Desktop

- New "Graphical Desktop" entry with full-desktop (Openbox / XFCE / LXDE) and single-app modes; installs and switches on the built-in container, Termux local and Termux proot, with components fetched by apt/pkg instead of bundled in the APK
- Built-in RFB client (raw + copyrect) and Compose viewer with touch/trackpad modes, gestures, bottom virtual keys, paste, xdotool CJK input and two-way clipboard sync
- Threshold-based tap/drag separation, long-press right click, two-finger right click / scroll, three-finger middle click / pan, pinch zoom and black-border pointer moves; pointer acceleration by physical speed; clicks hold the button for about a frame so remote windows do not swallow fast taps
- No forced landscape: each orientation remembers its zoom and centre; fit, 1:1, zoom in/out and percentage are available, the toolbar collapses to a draggable handle, and the navigation bar returns while the keyboard is open
- Program panel search by name or command; single-app sessions can open more programs and get a window manager automatically; installed desktop records are stored per backend
- Launcher shows live install/startup progress, lists missing packages, then apt-get/pkg output; it times out only after three minutes without output, with a thirty-minute cap, and scrolls back to the progress area on start
- Leaving the page keeps sessions alive: the first install and the desktop continue in the background behind a notification, and reopening reconnects; the viewer toolbar and notification can stop the session after confirmation
- Automatic reconnect keeps the last frame and still allows zooming; session exit shows the exit code and log in place
- Failure/exit cards can restart the session; program launches inherit the session's DISPLAY / DBUS / XDG environment and show the reason when a program exits within 1.5 s
- Fixed interrupted dpkg: proot uses link2symlink, installs clear locks and run dpkg --configure -a / apt-get -f install, with a "Fix and retry" action
- Fixed XFCE / LXDE black screens by installing icon/theme/dbus packages and rebuilding caches, providing XDG / DESKTOP_SESSION, clearing stale sessions and the compositor; desktop logs go to uin-desktop.log, with a log tail and Openbox fallback on crash
- New 1920×1080 / 1920×1200 / 2560×1440 / 2560×1600 presets chosen by physical resolution; DPI scales with height so higher resolution only sharpens the UI
- Launcher chips use UnifiedChip and the entry icon is a theme-coloured vector; viewer overlays and hints use host components and AppToast
- Plugin API adds callHost('x11', ...): open / attach / stop / list / install and exit events

### Terminal and Theme

- Gradients are decoupled from styles and follow only light/dark mode; switching Default/Neumorphism no longer rewrites them
- The terminal page follows the app theme throughout: canvas, text, cursor, toolbar, drawer and key bar; bright ANSI colours are darkened in light mode
- Swipe the bottom key bar left to open the command input; Enter sends. The field uses the normal system keyboard, wraps long commands up to 5 lines, keeps spacing between buttons, and hides on right swipe or ×
- The session drawer has rounded right corners, fills the content height and uses shorter rows, fitting more sessions
- Plugin backend startup shows no Toast and does not block the page: the first time you use any backend plugin, one explanation appears; later runs, including the first run of other backend plugins, stay silent. A dialog appears only when startup fails

### Package

- Merged-usr rootfs: assets drop from 42.1 MiB to 24.1 MiB
- Container space check is now 8× the asset size

### Security hardening

- Supervisor control commands are now signed; the supervisor script is copied to Termux-private tmp and checked against a SHA-256 hash before execution, so a replaced script in shared storage is rejected
- Remote FTP/HTTP bind only to the LAN address by default; missing credentials generate a random password; `/` is rejected as a share root; credential comparison is constant-time
- External "open with" file copies moved to an IO thread with per-file and total limits and `.part` staging; plugin file reads are capped at 20 MB so a huge file cannot exhaust the host heap (Web plugins still trust plugin origin as their only security boundary)
- Update APKs are checked against the installed package name and signing certificate both after download and before install; logs redact password / token / Bearer values before writing
- Retained WebViews detach the old Activity's JS bridge; file-URL cross-origin access is disabled; oversized VNC desktops report an error instead of crashing
- Crash auto-restart is limited to 3 times per 60 seconds; legacy integrity records without a backend baseline are no longer treated as verified; rootfs extraction rejects symlinks and hard links that escape the target directory

### Other

- Fixed sample plugins whose "Finish and return" only sent a receipt without exiting: samples and built-in templates now call `UINPlugin.finish(json)` first, then `UINPlugin.callHost('finish','')`; installed old samples are upgraded to this version automatically after an app update
- The file manager fast scrollbar now appears only when a directory has at least 50 entries, so it no longer covers file names in small lists
- Version 8.0.0 / versionCode 29
- Docs: new "Graphical Desktop" chapter in Help.md with renumbering; new "Graphical Plugin Development" chapter in README.md; x11 API reference promoted to its own section with TOC and cross-references updated

## [7.1.0] - 2026-11-27

> Plugin security and file management release: TPK now uses JAR v1 signing with a trust store, integrity checks and a private mirror; native plugins move to the host UinViews controls; the file picker is rewritten as a single pane with swipe multi-select.

### Plugin Security

- TPK supports JAR v1 signing: install and update trust only the signing certificate fingerprint, and only official certificates enter the trust store; unsigned or untrusted signatures require explicit confirmation before install
- An installed signed plugin can only be updated by a TPK with the same certificate; unsigned packages or a different certificate cannot replace it
- New plugin integrity check: install records fingerprints for `plugin.json`, entry files and backend scripts, then compares them before load; changed files offer Ignore / Uninstall / Exit, and Ignore records the new fingerprint and lets the plugin load
- New private mirror: install stages and verifies files in a private directory, then publishes to the shared directory and builds a mirror; at runtime the manifest, dex and web assets load from the mirror, so replacing shared files does not affect the installed plugin
- Failed installs roll back completely, leaving no mirror, shared directory or install record behind
- Removed the plugin declarative permission system together with `PluginPermissionManager` and its permission screens. Plugins and the host run under the same UID, so signatures and trust only prove origin and do not provide a runtime sandbox
- Risk notices now appear in three places: first launch of each major version (shown after entering the main page), install of an untrusted plugin, and first run of an untrusted plugin with a backend; batch import supports multi-select with one confirmation per plugin

### Plugin UI

- Native plugins use host UinViews controls: card, button, input, checkbox, switch, slider, progress, dropdown, segmented, divider, chip, list item and text, all with working taps
- Dropdowns use `dropdown` (PopupWindow based) and Spinner is no longer exported; built-in templates and sample plugins are updated to match
- The plugin detail dialog is taller, its bottom actions use a two-column grid, adds Update and drops Close
- Long press enters multi-select on the plugin list, tap toggles a row, and Back exits multi-select; batch delete and export are supported
- Fixed a stale direct-open state: when a retained session or reused instance receives a second file from the file manager, the new payload is injected instead of leaving the old page on screen
- Fixed a white screen where the plugin finished loading but never rendered: `onResume` now checks the WebView or native view state and restarts the launch flow
- The plugin trust page is redesigned: grouped by signing type, details collapsed by default and expandable, and the local default key and my keys can be deleted
- Plugin receipt: web and native plugins report through `PluginSession`, and the host refreshes lists, focuses files and shows messages from it
- Real Termux guidance: missing RUN_COMMAND permission opens App Info for granting; when `allow-external-apps` is off, the host opens Termux and suggests the built-in proot as a workaround

### Plugin Repository

- Downloads support pause, resume and cancel: pause and cancel abort the blocking OkHttp call, and resume continues with a Range request from the downloaded offset
- Failed and paused installs can be started again, so the install button no longer stays disabled
- The repository list shows download and install progress live

### File Management

- The file picker is rewritten in the single-pane style and reuses the file manager icons, sorting, bookmarks and swipe multi-select
- Swipe multi-select matches the file manager: swiping A and then B selects the continuous range starting from the previous end point; entering or leaving a directory resets only the range anchor, so selected files stay across directories
- Fixed the first swipe doing nothing after returning to a parent directory: the range anchor from the previous directory is cleared on navigation
- Changing the sort order reloads from the top instead of jumping back to the previous position, in both the file manager and the picker
- New root browsing for `/`, `/data` and `/data/app`: restricted directories are synthesized from registered app directories, and random `data/app` folders can be opened directly
- `Android/data` and `Android/obb` use zero-width paths to bypass FUSE limits and allow direct read and write
- App directories and APK files show real app icons, including first-level random folders under `/data/app`: icons use a memory cache and a directory map cache, and rows load asynchronously while scrolling instead of blocking the whole screen
- App directories keep the folder icon and show the app icon as a bottom-right badge with no white background and a slightly smaller size
- The swipe multi-select hint appears only on first use and never again after the gesture is used
- Fixed a stale scroll position when returning to the top of a list

### UI and Interaction

- Dialog bottom text buttons share one corner radius, and uneven widths are fixed (for example the delete confirmation dialog)
- Onboarding is consolidated: duplicate terminal environment notes are removed, the time saving note moves to the next page, and the main features are covered
- The storage permission dialog uses the unified components, with equal-width Grant / Exit buttons
- The plugin risk notice moves from onboarding to the main page

### Build and Quality

- CI now verifies that both host-sdk.jar copies match and checks the R8 mapping
- The build chain stays on compileSdk 37 / AGP 9.1.1 / Gradle 9.3.1 / Kotlin 2.4.21 / Compose BOM 2026.09.00
- Chinese and English string keys grow from 2797 to 2889 with zero placeholder differences

## [7.0.0] - 2026-11-19

> Major release: a fully enabled Files tab and the system "Open with" dialog collapsed into a single entry; the code editor, document reader, home-screen widgets, container management and the overall UI are upgraded alongside it.

### File Management

- Dual-pane file manager: forward / back / up, multi-select with ranges, copy / move / delete / rename / create, name-collision triage with apply-to-all, a seven-layer cancellable progress dialog, recycle bin and background tasks
- In-place archive browsing and writing: zip / 7z / tar plus gzip, bzip2, xz and zstd wrappers, with magic-number detection; zip supports add / overwrite / rename, AES-256 and split volumes
- Built-in viewers: image (zoom / paging / GIF), APK info, font, hex, keystore; compare two files or folders side by side
- Batch rename (regex / template numbering / case), file manager settings, remote management (FTP / HTTP) and APK extraction

### Open With

- The system "Open with" dialog is collapsed into **one** entry: built-in capability grid, plugin list and system candidates, with a per-suffix default opener
- New `uin://files` deep link that jumps straight to the Files tab and locates the target

### Code Editor

- Full-text search gets a full-page result view with in-results search and determinate progress; nine new built-in syntaxes (96 → 105)
- Binary AXML can be edited directly and saved back as binary; external file changes prompt a reload

### Document Reader

- Markdown rendering moved to commonmark with GFM tables; heading anchors and hand-written tables of contents work again, and the TOC sidebar collapses level by level

### Widgets and Containers

- The 3x3 widget is now a searchable multi-select list (up to 9 slots, pick order is slot order) and the 1x1 widget a searchable single-select
- Container import / export use the built-in file picker, and rootfs copies run on an IO thread so the import page no longer freezes

### Plugins

- Plugin permission management is now a two-level page: pick a plugin first, then review its permission list, with grant-all and revoke-all
- The compression plugin can read and write original shared-storage paths directly

### UI and Interaction

- Neumorphism applied consistently to buttons, dropdowns, dialogs, toasts and the bottom bar; new default start tab and bottom-tab ordering
- Per-style configuration isolation: switching light/dark or switching styles no longer leaks one style gradient into another
- The splash screen only appears on first launch, after an upgrade, or when storage permission is missing

### Build

- compileSdk 36 → 37, AGP 9.1.1, Gradle 9.3.1, Kotlin 2.4.21, Compose BOM 2026.09.00
- sora-editor 0.24.6 → 0.24.7; new dependencies: zip4j, brotli-dec, commonmark-ext-gfm-tables, ARSCLib, BouncyCastle, 7-Zip-JBinding, junrar, Coil 3

### Internationalization

- Chinese and English string keys 1951 → 2797, zero placeholder differences

### Upgrade Note

- This release uses a new signing key: installing over a build older than 7.0.0 is rejected ("App not installed" or a signature mismatch). Uninstall the old version first; uninstalling clears app data, so back it up beforehand

## [6.2.0] - 2026-10-31

> Code editor specialization: the wizard's in-memory draft box was rewritten into a full code editor callable on its own (file tree + multi-tab + project-level open + direct disk I/O + an `ACTION_VIEW` entry), together with a Sora capability audit, the Unified component rollout, three rounds of app-wide UI review, and four rounds of root-cause fixes for "syntax highlighting disappearing entirely".

### External Entry & File Access

- `CodeEditorActivity` is `exported=true` with its own `ACTION_VIEW` (`*/*` + content/file), so other apps can open files with it; `singleTop` reuses the tab when the same file is opened again
- File access switched to "request permission + direct `File` I/O" (`content://` keeps `ContentResolver` as fallback); Android 11+ uses `MANAGE_EXTERNAL_STORAGE`
- Added `ACTION_OPEN_DOCUMENT_TREE` to pick a project root; fixed "nothing happens after picking a folder" (the tree URI's path segment now yields the docId, with an explicit failure message)
- Memory preflight before reading (re-measured up to 320ms after `System.gc()`) replaces the OOM catch, the 8MB hard cap is gone, and reads return a tri-state `ReadResult`
- Restore after process death: `last_open_file` / `last_open_uri` are persisted, an empty Intent reopens the last document, and the failure reason shows in the empty state
- Long-press the save icon = system "Save as"; wizard drafts go to `cacheDir/editor_draft/` with only a path string in the Intent, avoiding `TransactionTooLargeException`
- **Syntax & theme file management** (new settings entry): SAF **batch** import with content validation (themes need `colors` / `tokenColors` / `settings`, grammars a non-clashing `scopeName`), **hot-applied**; built-ins read-only, imports deletable (restart for loaded items)

### Architecture & Editing

- New `EditorModels` / `EditorViewModel` / `FileAccess` / `EditorSettingsStore` layers slim the Activity down; event-driven code replaces the 40×50ms polling and applied settings dedupe as a triple so keystrokes no longer relayout
- Multi-tab `isModified` comes from a content diff (the old flag never fired while typing); the file tree collects recursively and supports create / rename / delete / properties
- Find/replace subscribes to `PublishSearchResultEvent` (match count no longer stuck at 0) and `$1` works; added exit confirmation, live line:col status, hardware Ctrl+S/F/G and a full-screen settings page (28 items)
- Code formatting: value-preserving token re-indent for JSON (structural errors leave the document untouched) and conservative YAML tidy-up, computed off-thread with stale results discarded
- Encoding auto-detection (BOM → UTF-8 → GBK → Latin-1) with a bottom-bar picker; saving writes back in the encoding determined at open time
- Clicking a `#RRGGBB` value copies it; hex scanning moved off the main thread with a zero-allocation prefilter (2M-line files: minutes → sub-second), fixing large-file typing freezes / OOM on tab switch
- Full top/tab/bottom bar redesign: undo/redo leftmost, 44dp tab bar, live info bar, pagination `n/N` bottom-left, fixed the pagination-dropdown crash, cleared the notification backlog
- Selection menu: Open link and Translate join the popup — a selected URL opens in the browser (**the entry hides when there is none**; http/https only), translation offers Bing or a system translate app, same in the top-bar menu
- The selection popup never floats above other UI — an in-window overlay (settings page, drawer) dismisses it and blocks new popups (closing only unblocks, it never springs back), and viewport changes re-anchor it so it stops covering the symbol / pagination bar
- Two new **free anonymous** translation channels, tested before shipping: **Google gtx** (forces HTTP/1.1 because HTTP/2 gets a "Sorry" risk-control page) and **MyMemory** (5000 chars/day), sharing the existing result page
- **Translation API management** (new settings entry): the three built-in channels can be toggled off (they vanish from the method list), custom **LibreTranslate-compatible** endpoints can be added (URL + key + one-tap test) and are persisted
- Translation **defaults to the language the app is in** (Chinese UI -> Simplified Chinese, English UI -> English), falling back "UI language -> same prefix -> Simplified Chinese"; the default chip comes first in the strip
- **Fixed MyMemory echoing the source (en → zh)**: on an echo the request is re-sent with the explicit pair from `detectedLanguage`; also fixed string status codes being read as 200 and the 500-char cap (split along line breaks)

### Large Files & Whole-File Search/Replace

- **Windowed pagination** (EmEditor-style disk spillover): files over 16MB stream a page index (2000 lines / 1MB per page) instead of sitting in the heap; saving splices modified pages into a temp file, then swaps atomically
- Search/replace always runs whole-file (the toggle was removed): `WholeSearch` debounces 450ms, is cancellable and feeds "in-memory modified pages → disk spool → original"; replace rewrites through the spool a page at a time
- Search results stay highlighted and follow edits; **only the panel's X clears them** — the top-bar icon / back key only collapses the panel with results intact (now X also clears the query and replacement text)
- Slimmer panel: preview list and 500k cap removed, one scan collects everything, the dialog is capped at `min(600dp, 75% screen height)` and the scrollbar supports tap-to-jump
- Tapping a row under All results writes the match cursor back, and prev/next steps over the **full result list** (no longer the first 500 previewed rows), so locating and stepping share one ordered list
- Session cache: tabs / page numbers / unsaved text flush 1.2s after typing and restore on next launch (no toast); the new "Restore last opened files" switch (default on) means **off = neither recorded nor restored**
- Wizard draft mode: while creating a plugin only wizard files are shown and drafts never enter the session cache or "last opened"; opening a device file exits draft mode and re-roots the tree (now ancestor-aware)
- Deep-review fixes, 20+ items: index-build crash, unbounded paging memory, stale save-as snapshot, replace races, dirty-flag-driven copy OOM, further session-restore rounds
- Plugin signature verification now stores `version:hash`: update packages are no longer judged tampered and old records migrate automatically

### Syntax Highlighting & Grammar Library

- Fixed 7 extension → scope mappings, unregistered scopes fall back to `text.plain`; only the first grammar per directory registered — the full file path is now the registry key
- Fixed the shared raw rule table being written into (languages now rebuild the object graph reflectively); repaired 4 broken `captures` assets and added a load-time validator
- sora 0.24.4's underline-token crash resolved by moving to **0.24.6**; TextMate theme colors, `scopeName` reading and two `404: Not Found` shell files cleaned up
- Grammar library expanded with 11 new TextMate grammars (zig, luau, smali, brainfuck, dot, gitignore, minecraft-lang, protobuf, graphql, viml, nim) — 67 directories / 98 files, so `.proto`, `.smali` highlight out of the box
- New `assets/textmate/languages.json` manifest (96 entries): read at startup as an "extension -> scopeName" fallback map plus extra syntax-picker entries; the built-in branches stay authoritative, so behavior is unchanged

### UI Polish & Neumorphism

- Full Unified component rollout with `AppColors` / `AppDimens`; sidebar became a `ModalNavigationDrawer`; editor chrome uses `pageBackground()` so gradient / glass show through
- Visual fixes: 1.5dp bracket-matching hairline, line/column panel docks in all five positions, back key collapses overlays layer by layer, slimmer bottom bar, added `contentDescription`
- Systematic "config doesn't take effect after saving" fix: everything refreshes via `configTick` on save; the never-effective button-corner preset fixed too
- Three rounds of app-wide UI review converged (16 → 5 → 0); also fixed the always "1 line, 0 chars" properties dialog, landscape overflow in pickers (75% height cap) and 16 other items
- Neumorphism for editor chrome; **the default editor theme follows app light/dark** (`light-plus` / `github-dark-dimmed` until chosen, 29 themes); **light gradient default `#FFF9F9F9`**; fixed "gradient cannot be changed in neumorphism"
- `neuChrome` punches the shadow plate's centre out (no more grey gradient bars), the file tree drawer adopts matching neumorphism, and the launcher shortcut becomes "Open Code Editor" (`</>`, restoring the session with the tree at device storage)
- The editor settings' font size / line spacing / character width sliders now use the same `UnifiedSlider` as the UI personalization page (24dp thumb, 8dp track, inset shadow under neumorphism)
- Theme list de-hardcoded: dropped `THEMES` / `DARK_THEMES` / `LIGHT_THEMES` and `isDarkTheme`; `TextMateThemes` enumerates the directory and judges dark/light from the theme itself. Selectable themes 29 → **51** (4 stray files moved into `themes/`, two renamed on `name` collisions)
- The 29 settings are grouped by category with dividers between groups and both management entries are **tappable across the whole row**; the syntax / theme pickers are sorted a-z and gained a search box

### Performance, Logging & Completion

- Large-file saver (on by default): over ~2M characters it auto-disables highlighting / sticky scroll (manually picked grammars keep it), and `detach()` releases `TextMateLanguage` to fix a leaked analysis thread
- Added `LogcatRecorder` streaming logcat to disk (rotation aligned with `Logger`), the log page prefers the file; fixed crashing jumping to the wrong page
- Completion tables added for XML (75) / HTML (49) / CSS / Gradle (48) / config formats (42)

### Dependencies & Build

- sora-editor **0.24.4 → 0.24.6**; Kotlin **2.1.0 → 2.3.10** (0.24.6's AAR is compiled with 2.3.x — all 35 `e:` errors were this), `kotlin.plugin.compose` bumped in step
- Removed the dead `language-java` dependency, dead class `EditorUiFlags` and the consumer-less `autoSave` switch

### Deliberately Not Done (verified against the source)

- XML formatting (it rewrites quotes / whitespace, conflicting with value preservation); `QuickQuoteHandler`; diagnostics / inlay hints / outline; snippets; per-tab undo, `ContentIO` streaming I/O, `disallowSuggestions`

### Internationalization

- Chinese and English string keys grew from 1867 to **1951**, with 0 placeholder differences

## [6.1.0] - 2026-10-07

> Maintenance release: a full defect-fix pass over the 6.0.0 codebase (all 233 checklist items closed) covering startup & permissions, main-thread/ANR risks, dark theme, plugin host correctness and security, backup/restore data safety, error visibility, and build hygiene — followed by dead-code & resource cleanup, architecture consolidation, i18n, accessibility and CI hardening. No new features.

### Startup, Permissions & Logging

- Splash no longer gets stuck: custom dangerous permissions (OPEN_PLUGIN / RUN_COMMAND) are requested on Android 11+ and for already-granted-storage users, permission results are re-checked in `onResume`, and a denied permission no longer permanently disables the Allow button
- Plugin permission requests now deliver **real** callback results (the request was never actually dispatched), and progress/completion callbacks fire only after the real reply
- `Logger.init()` moved to the start of `Application.onCreate` so startup-phase logs are kept
- Rotating/recreating the Activity no longer kills the supervisor and every plugin backend
- Cold-start process cleanup runs on a background thread with `kill -0` polling instead of a fixed sleep on the main thread

### Main Thread / ANR

- Terminal session creation splits command building (IO thread) from session creation (main thread); a failed command build now shows a Toast instead of failing silently, and intent commands are consumed only once
- Plugin import/export/uninstall and backup/restore work moved off the main thread (single, batch, set import, export, refresh)
- Container list loading and downloads report progress with throttled updates

### Theme & Readability

- Input text color follows `colorScheme.onSurface`; the Markdown renderer's 27 hardcoded light colors now switch with the dark theme
- Help content is read from the language-matched `Help.md` (en / zh-cn)

### Plugin Host

- `onResume/onPause` now pass the instance key, so WebView resume/pause and plugin lifecycle events actually fire
- Backend path normalization rejects `@`, `//`, `:`, `\`, `..` and control characters (blocks outbound host-redirect bypass), and `openUrl` enforces an `http/https/mailto/tel` scheme allowlist
- Event payloads and error JSON are escaped properly (no more broken scripts on quotes/newlines)
- Retained WebViews are capped at 4 (FIFO, destroyed on eviction) and flushed on `onTrimMemory`
- A 90s backend start timeout now shows a Toast instead of hanging silently

### Data & Backup

- Restore rollback actually works again (the previous condition was dead code), and the replaced plugin directory is only deleted after a full success
- Zip failures propagate instead of silently producing incomplete archives; unzip enforces entry-count and total-size limits (zip bomb protection)
- Work folder / view mode flows now update reactively

### Error Visibility

- Plugin source load failures, disabled sources, download failures and install failures show inline banners with Retry/Dismiss instead of only writing logs (the download path previously erased its own error message)

### Build

- Removed ineffective multidex configuration (minSdk 23 uses platform multidex), `multidex-config.pro` renamed to `app-keep.pro`
- Unified `core`/`core-ktx` to 1.13.1 and dropped the `resolutionStrategy.force`
- Removed duplicate Markwon declarations from the app module and dead dependencies (`commons-lang3`, `error_prone_annotations`, `org.brotli:dec`)
- Switched to `proguard-android-optimize.txt`; CI unit tests are no longer `continue-on-error`

### Security & Plugin Entry Points

- `PluginOpenDispatchActivity` is now properly registered in the manifest with `exported` disabled; external apps enter only via explicit Intents, and the documented Intent-filter list matches the actual declaration
- Removed the orphan permission-explanation stack so the splash permission dialog is the single flow (user decision); removed the self permission-request flow
- The 5 critical JS-bridge entry points (callHost / openUrl / getLocation / getSerialNumber / getMacAddress) passed the audit baseline check
- Supervisor exit codes are propagated with zombie backend reclamation; log redaction and container status wording unified

### Startup, Update & Long-running Tasks

- Startup sequence rewritten as declarative tasks; all first-run IO moved off the main thread
- Update download now runs as a foreground service with a notification cancel action; the update check runs on every launch with window-based freshness
- Update list sorted on a dual-field comparison; silent-update and update-check listeners consolidated into `UpdateViewModel`
- New unified long-task framework (registry + global host), adopted by backup export/restore and container import/export/download with inline progress and errors
- Home-screen widget refresh now runs on WorkManager with a UIConfig switch
- Backend settings and mirror screens moved their state and coroutines entirely into ViewModels

### Architecture & State Consolidation

- `core/` now keeps contract files only (3 non-contract units moved out); 8 dead files removed under `core/plugin`
- Dead runtime fields removed from `PluginInfo` with state externalized; 74 `var`s in three models converted to `val` with mutation points collapsed
- Network / preference singletons consolidated; environment orchestration sunk into `EnvironmentBootstrap`
- Full migration to AppCompat with `AppCompatDelegate` night mode (user decision)
- Storage migration executed as a group; log/backup/TPK storage-direction callbacks moved back to the shared work folder (user decision)

### UI, Accessibility & Dark Theme

- Empty and error states unified behind `UnifiedEmptyState`; added skeletons, uninstall feedback and inline backup errors
- Back handling migrated to Compose `BackHandler`; tab state made savable; optional semantics added to bottom-nav items; shortcut icons scale per density
- Theme trio (color / size / shape) key mapping split and collapsed to a single mapping, narrowing the configuration-save recomposition surface
- **Root `LocalContentColor` fallback**: with gradients enabled the page container is transparent, so Material3 `contentColorFor` has no match and falls back to the root default black — uncolored text (e.g. plugin names) rendered black in dark mode. `onBackground` is now provided as the tree-wide fallback, so both light and dark render correctly
- Default style's dark palette aligned to the neumorphic colors and lifted in three tiers (background < input < card) so cards are distinguishable again
- Dark-gradient pollution prevented: the 5 gradient fields are mode-aware, style switching preserves the current theme mode, and missing values fall back to dark defaults
- Desktop icon restored from Termux `>_` to the original UIN wordmark (vector + 5 density PNG sets)
- Opaque wrapper layers that hid the themed root gradient removed from source-management and doc-viewer screens

### Internationalization & Copy

- Documentation kept in English/Chinese parity (5 files each under `en/` and `zh-cn/`); document loading consolidated
- Logs and fixed copy converted to English; dual-use copy pinned to English; the three `locale` mechanisms collapsed to "in-app switch wins" (user decision)
- English/Chinese string-key parity added as a CI gate to prevent key-set and placeholder regressions
- "Documentation Center" moved to the top of the management screen's software group and the standalone "User Guide" entry removed (the guide is still the first document); group title renamed to **Software Management**
- Terminal selection bar localized ("Copy / Paste / More", overriding the terminal-view module's English defaults); copy confirmation unified to "Copied to clipboard"
- proot install copy fixed to "Installing proot container… / proot container installed"
- The 4 frontend-type options in the create-plugin dialog converted to standard cards with centered text

### Dead Code & Resource Cleanup

- Removed dead Kotlin code (8 target groups), `TrampolineActivity`, dead colors and dead previews
- Removed 186 unreferenced resources and 3 stale assets (proot assets and `host-sdk.jar` retained), plus resource normalization
- Demo TPKs moved out of the release package; orphan layers deleted; dead runtime fields cleaned from `PluginInfo`

### Build & CI

- CI tightened, scripts relocated, compiler callbacks self-cleaned; string-key parity added as a gate
- First real-device build fix chain: avoid `@hide` APIs (`Os.getpgid`/`killpg`), restore an accidentally deleted theme, fix unterminated nested comments caused by a bare `/*` inside a comment, collapse 58 compile errors into 9 root-cause clusters, add the missing `R` import, and eliminate the `getPrefs` JVM signature clash

## [6.0.0] - 2026-09-26

> This version is a **major architectural overhaul**: completely removes dependency on the Termux environment (bootstrap, proot-distro, TermuxActivity, etc.), introduces a self-contained proot container system with direct Debian rootfs support, and adds a full container management UI. The application no longer extends TermuxApplication and directly inherits from Android Application. The terminal is rewritten in Kotlin (SimpleTerminalActivity). Total of 100+ files modified, 3000+ lines added, 5000+ lines removed.

### Removing Termux Environment Dependency

- **Removed Termux bootstrap**: No longer requires `bootstrap-aarch64.zip` or native `termux-bootstrap.c`/`termux-bootstrap-zip.S` code; environment auto-installation changed from bootstrap + Alpine pipeline to proot binary + Debian rootfs direct pipeline
- **Removed proot-distro dependency**: No longer needs `proot-distro install/restore` commands; rootfs extracted directly via `RootfsManager.extractTar()` from built-in `debian-rootfs.tar.xz`
- **Removed TermuxActivity**: Old Java-based terminal (`app/` directory, 32 files) deleted; replaced by `SimpleTerminalActivity` (Kotlin, 1 file) using `TerminalView` + `TerminalSession` directly
- **Removed TermuxService & RunCommandService**: No longer needed for backend process management
- **Removed TermuxApplication base class**: `UinApplication` now directly extends `android.app.Application` instead of `TermuxApplication`
- **Removed Termux shared library bloat**: Reduced from 121 to 83 source files; deleted `crash/`, `data/`, `extrakeys/`, `file/`, `interact/`, `models/`, `notification/`, `plugins/`, `shell/`, `terminal/`, `theme/` subdirectories and `TermuxAppSharedProperties`/`TermuxSharedProperties`
- **Removed Android components**: `DocumentsProvider`, `ContentProvider`, `TermuxOpenReceiver`, `RealTermuxProbeReceiver`, `SystemEventReceiver` all removed
- **Removed permissions**: `MANAGE_DOCUMENTS`, `RUN_COMMAND` no longer declared
- **Removed assets**: `alpine.tar.xz` (Alpine rootfs backup), `xz-aarch64/` decompressor

### PRoot Container System (New)

- **New `proot/` module** with 6 files:
  - `ContainerConfig.kt` — Container configuration data class (name, rootfs path, bind mounts, env vars)
  - `ProotInstaller.kt` — Installs proot binary from assets to app's files directory
  - `ProotRuntime.kt` — Builds proot command lines with bind mounts, fake kernel release, env vars; uses `--link2symlink`, `--sysvipc`, `--change-id=0:0`
  - `RootfsManager.kt` — Full container lifecycle: create, delete, list, export/import tar archives; extracts tar.gz/tar.xz/tar.zst with proper hard link handling
  - `RootfsSetup.kt` — Post-extraction fixups (resolv.conf, hosts, /tmp permissions, /root, /etc/shells)
  - `FakeSysdata.kt` — Creates fake /proc and /sys entries for proot compatibility on Android
- **Default container changed from Alpine to Debian** (`BackendConfig.kt`: `CONTAINER_DEFAULT = "debian"`)
- **Container stored at**: `context.filesDir/containers/debian/rootfs` (internal storage for symlink compatibility)

### Container Management UI (New)

- **New `ui/screen/proot/` module**:
  - `ContainerManagementActivity.kt` — Activity wrapper
  - `ContainerManagementScreen.kt` — Full Compose UI for managing containers (list, download distros, export/import, delete, set default)
- **Features**: Download distros from online sources, export containers as `.tar.zst` (shareable), import from `.tar.zst`/`.tar.xz`/`.tar.gz`, delete containers, set default container
- **Export compression level**: Adjustable 0-22 (zstd), default 9; lower = faster, higher = smaller; auto-caps based on device memory to prevent OOM

### Terminal Rewrite

- **New `SimpleTerminalActivity.kt`**: Kotlin terminal using `TerminalView` + `TerminalSession` classes with Compose UI, integrates directly with proot containers
- **New layout files**: `terminal_activity_layout.xml`, `terminal_session_item.xml`, `terminal_key_bg.xml`, `terminal_key_ripple.xml`
- **Removed layout**: `activity_termux.xml`, `view_terminal_toolbar_extra_keys.xml`

### Plugin System Updates

- **`ProotContainerManager.kt` rewritten**: No longer depends on Termux prefix (`/data/data/.../files/usr/bin/proot-distro`); directly uses `ProotInstaller`, `ProotRuntime`, `RootfsManager`
- **`PluginHostActivity.kt` updated**: Uses `MainScope().launch` coroutines; progress shown via `AppToast`
- **`DevScreen.kt` updated**: Terminal button launches `SimpleTerminalActivity` instead of `TermuxActivity`

### Plugin Backend Startup Fix

- **Environment variables injected into proot command**: `PORT`, `PLUGIN_ID`, `PLUGIN_DIR`, `WORK_DIR`, `HOME`, `PYTHONUNBUFFERED` are now exported before the startup command runs inside the container
- **Host environment cleanup for proot**: Removed host Termux-specific paths (`PREFIX`, `TMPDIR`, `TERMUX_*`) that contaminated the container; set clean container PATH and `PROOT_TMP_DIR`/`PROOT_L2S_DIR`
- **Shell detection fixed**: `findShell()` now prioritizes `/bin/sh` and validates symlink targets to avoid broken symlinks (e.g., `/bin/bash` -> `/usr/bin/bash` in minimal Debian rootfs)
- **`PluginInfo.getInstallCommand()` updated**: Package manager commands changed from `pkg install` to `apt install` with correct Debian package names

### CUI Plugin Improvements

- **Removed placeholder page**: CUI plugins no longer show "正在全屏终端执行命令" placeholder; terminal launches directly
- **Startup command passed to terminal**: `SimpleTerminalActivity` now accepts an optional command via Intent extras; CUI plugins pass `backendPreCommand` with environment variable exports
- **Host path used for plugin directory**: CUI terminal uses `/storage/emulated/0/UIN_Tool/plugins/<id>` (accessible via `/storage/emulated/0` bind mount) instead of non-existent `/plugins/<id>` container path

### Plugin Icon Loading

- **New `PluginIcon` composable**: Asynchronously loads plugin icons from `plugins/<id>/icon.png` using `BitmapFactory` on `Dispatchers.IO`, falls back to first letter of plugin name
- **Applied to**: `PluginListItem`, `PluginGridItem` (ToolsScreen), `PluginManageItem` (PluginManageScreen)

### Documentation Updates

- Version updated to 6.0.0 (build 24) across all docs
- Terminal section: "Based on Termux" → "Based on PRoot"
- Package commands: `pkg` → `apt` throughout
- Alpine → Debian references updated in active documentation
- Changelog written for v6.0.0

### Other Changes

- `termux-shared` module retained (for `terminal-emulator` and `terminal-view` JNI) but significantly trimmed
- Comments cleaned: `build.gradle` header changed from `// Termux/build.gradle` to `// UIN Tool/build.gradle`

---

## [5.7.0] - 2026-08-31

> This version focuses on **plugin distribution system restructuring, update detection, CI automation, and network cache optimization**: switches from single-repo-single-plugin model to source-based multi-plugin model, supports multi-source aggregation, automatic version update detection, GitHub Actions CI auto-build, and icon disk caching with HTTP conditional requests. Total of 50+ files modified, 2500+ lines added.

### Plugin Distribution System Restructuring

- New Source architecture: Each GitHub repository serves as a "source" containing multiple plugins, indexed via `source.json`
- New `SourceIndexFetcher`: Supports GitHub API + raw URL dual-channel fetching with built-in caching
- New `SourceManageActivity`: Source management page with enable/disable/delete custom sources
- `RepoViewModel` rewrite: Multi-source plugin aggregation, source filtering, search filtering
- `RepoScreen` update: Source FilterChip filtering, "update available" indicator, detail dialog with version comparison
- Removed `backendPort` field: Backend ports auto-assigned via `findAvailablePort()` to avoid conflicts

### Plugin Update Detection

- New `hasUpdate` / `installedVersion` fields: Compare local installed version with remote source version
- Installed plugins with updates show "Update available" indicator, button changes to "Update"
- Detail dialog shows current installed version, supports one-click update

### CI Automation

- `build.yml`: Trigger paths include `.github/workflows/**`; deploy uses `git clone --branch dist` (token auth); incremental build uses `github.event.before` for accurate diff detection; auto-copies `plugin.json` + `icon.png` + `.tpk` to dist branch
- `generate-index.sh`: Reads `plugin.json` from dist directory, supports `visible` file for hiding plugins
- `build-plugin.sh`: Native compilation uses `host-sdk.jar`; supports absolute paths; `other` type calls plugin's own `build.sh`
- Plugin build script `build.sh`: Supports `chmod +x` to ensure binary executability

### Network Cache Optimization

- New `DiskCache` utility: SHA-256 hashed file naming, in-memory + disk two-tier caching, 1-day TTL auto-expiration
- HTTP conditional requests: Stores `ETag` / `Last-Modified` headers, sends `If-None-Match` / `If-Modified-Since` to avoid re-downloading unchanged resources
- Icon caching: `CachedPluginIcon` composable loads icons from disk cache first, falls back to network with conditional request
- Startup cache cleanup: Automatically purges expired cache entries on app launch

### UI Improvements

- Plugin detail dialog now displays plugin icon (64dp centered)
- Detail dialog confirm button uses primary theme color with white text
- Plugin card list "Open" button uses outlined style (transparent + theme color text + border)
- Unified UI fixes: dropdown styles aligned across pages, button colors consistent between default and neumorphism modes, hardcoded text moved to string resources

### Bug Fixes

- Fixed `filemanager` plugin path: Changed from app internal storage to `/storage/emulated/0/UIN_Tool/plugins`
- Fixed `calculator` backend startup failure: Removed unnecessary `pip install flask` dependency
- Fixed `sysinfo` plugin binary permission issue: Added `chmod +x` during build
- Fixed `RepoScreen` missing `AppColors` import
- Fixed `SourceManageActivity` theme to use `UINToolTheme`
- Fixed smart cast error in `RepoPluginCard` icon loading (delegated property)

---

## [5.6.0] - 2026-08-30

> This version focuses on **UI system refinement, neumorphism style addition, and language switching functionality**: refines the UI personalization system, adds neumorphism (Neumorphism) style, adds language switching functionality (supports Follow System/Simplified Chinese/English). Total of 92 files modified, 6240 lines added, 3850 lines deleted.

### UI System Refinement

- Refines unified component system: All pages uniformly use UnifiedButton, UnifiedCard, UnifiedTextField, UnifiedSwitch, UnifiedIconButton, UnifiedSlider, UnifiedChip, and other components
- Fixes multiple issues with un-unified original Material3 components (CodeEditorScreen, BackupScreen, BackendSettingsScreen, WidgetConfigScreen, UIConfigPropertyPanel)
- Fixes OnboardingScreen hardcoded colors to theme colors
- Unifies neumorphism shadow effects (neuRaised/neuInset) using BlurMaskFilter implementation
- UnifiedButton supports automatic text wrapping for long text, no longer truncates
- DropdownPropertyRow uses native Row+Text instead of disabled UnifiedTextField, fixes dropdown text gray issue
- UnifiedDialogs refactoring: Popup + AnimatedVisibility for pure fade animation, dialogBackgroundOf() supports gradient backgrounds
- UIComponents bridging layer: All old UIComponents methods delegate to Unified* components
- ManageScreen, PluginManageScreen, ToolsScreen, DevToolsScreen, PermissionManagerScreen, and other pages fully use Unified components

### Neumorphism Style

- Adds neumorphism (Neumorphism) style presets, supports customizable shadow strength, inner shadow, and glow effects
- New file: NeuModifiers.kt (381 lines) - BlurMaskFilter rendering engine, neuRaised/neuInset/neuPressable/neuGlow modifiers
- New file: NeuEffects.kt - Custom ripple and glow effects
- New file: NeumorphicComponents.kt - NeuCard/NeuButton/NeuInput/NeuSwitch and other components
- New file: SpecialComponents.kt - Special components
- New file: UIConfigPreviewScreen.kt - Neumorphism preview page (35 control displays)
- New file: UIConfigNeumorphismPreview.kt - Neumorphism standalone preview
- New file: UIConfigModels.kt - ConfigState data model, loadConfigFromUIConfig/saveConfigToUIConfig serialization
- New file: StylePresets.kt - Default/Neumorphism presets, toConfigState() extension
- New file: StyleManager.kt - Style switching, caching, reset
- Neumorphism component support: cards, buttons, input fields, switches, chips, sliders, etc.
- Neumorphism animation speed adjustable (fast/medium/slow)

### Language Switching

- Adds language switching functionality (Content Properties > Text > Language)
- Supports: Follow System, Simplified Chinese, English
- UinApplication.applyLocale() sets Locale and updates Configuration
- Language settings persisted, takes effect after restart
- UI personalization page all labels support multilingual (Str.get() localization)
- UIConfigSidebar 30+ tree node labels localized

### Other Improvements

- Translucent effect (originally glass effect) renamed, supports transparency adjustment slider
- Fixes translucent effect transparency adjustment not taking effect (glassBackground now correctly applies alpha override)
- Fixes documentation center page top spacing issue (DocBrowserScreen contentPadding)
- Fixes 15 Chinese/English string misalignment issues (neumorphism/animation strings moved to correct positions)
- Ripple effect toggle note: This toggle controls Material3 native ripple; neumorphism components use independent shadow transition animations as click feedback, the two do not affect each other
- New file: SharedSupervisor.kt - Shared Supervisor process management
- build.gradle: versionCode 22, versionName "5.6.0"
- AndroidManifest.xml: Multiple activity attribute updates
- Multiple .tpk test plugin packages updated

---

## [5.5.0] - 2026-08-22

> This version focuses on **native plugin compatibility fixes, real Termux architecture upgrade, and development wizard completion**: fixes native plugin crashes caused by interface default method bytecode incompatibility (`-Xjvm-default=all` + rebuild host-sdk.jar + repackage plugin.dex), CUI plugin proot container script path error, crash log page not jumping, MarkdownRenderer `appendReplacement` crash, DocViewerScreen crash, etc.; adds clipboard pseudo-permission declaration (`READ_CLIPBOARD`/`WRITE_CLIPBOARD`); **development wizard completes all plugin fields** and updates built-in documentation. Adds **permission prompt before opening plugin**, **real Termux shared Supervisor** (single resident process manages all plugin backends, cold startup saves ~5s initialization overhead), **startup environment auto-installation** (bootstrap + Alpine background pre-installation), **4 static desktop shortcuts** replacing dynamic plugin shortcuts.

### Native Plugin Crash Fixes

- Native plugin `AbstractMethodError` crash: Plugin `plugin.dex` compiled against old host-sdk.jar (without `onHostEvent` and other default methods), Kotlin default methods exist as abstract methods at runtime → calling crash. Fix: build.gradle enables `-Xjvm-default=all` (real JVM default methods), rebuild host-sdk.jar (Java mirror, default method signatures match runtime), repackage plugin.dex per template, host adds reflection guard
- CUI plugin proot container `scripts/script.py` not found: proot resets working directory to `/root`, startup command changed to `cd /plugins/<id> && <startup command>`

### Clipboard Permissions (Pseudo-permissions)

- Adds pseudo-permissions `READ_CLIPBOARD` / `WRITE_CLIPBOARD`: only need to be declared in plugin.json `permissions` to take effect, no runtime authorization needed
- Development wizard "Permissions" popup already includes these two pseudo-permissions; permission management page only does "declaration + blocking" control for pseudo-permissions

### Development Wizard Field Completion

- Backend: `backendStartCommand`, `backendTimeout`, `backendHealthCheck`
- External content reception (openWith): toggle + receiver name + MIME type + text/link/file reception toggle
- Permissions: popup multi-select covers all common permissions (including pseudo-permissions)
- Plugin notice (notice) retained
- **Field streamlining (v5.5.0 later)**: No longer provides "Resource limits (max memory/max CPU time/max concurrent tasks), dependencies, API level, backend keep-alive" input fields (not written to wizard-generated plugin.json, see 12.3); **fixes code editor always showing default MainPlugin.java** — entry file regenerated synchronously after main class name change

### Permission Prompt Before Opening Plugin

- **Web plugins** (with/without backend): Before opening, popup lists **ungranted** permissions, provides "OK" / "Don't Prompt Again" / "Manage Permissions" — "Manage Permissions" jumps directly to that plugin's permission management page
- **Native plugins**: Each opening prompts required (declared) permissions, provides "OK" / "Don't Show Again" — **popup first then open plugin** (native permissions enforced by system, application layer does not intercept/block)
- Permission management page only manages **Web plugin** permissions (native/CUI plugins no longer displayed)
- Permission Chinese display name improvement: e.g., `android.permission.READ_EXTERNAL_STORAGE` → Read External Storage, `WRITE_EXTERNAL_STORAGE` → Write External Storage
- Permission prompt popup changed to **host unified style** (`UnifiedDialog`) rendering, visually consistent with other system popups
- Permission management page removes **refresh button**, list auto-refreshes after granting/revoking

### Keep Session Single Window

- "Keep Session on Close" toggle **enabled by default**: default single-window deduplication (shared port mode + Web plugins, same plugin **keeps only one background window** — repeated openings bring existing window to the foreground, no more multi-instance, multi-task window only shows one)
- User explicitly disables in "Development Tools", Web / CUI plugins create independent instances each time (supporting multi-instance)

### Real Termux Backend Auto-Reclamation

- Real Termux processes launched by com.termux's own UID, host cross-app sandbox cannot directly kill; now changed to **shared supervisor unified management**: supervisor checks each plugin process liveness via `kill -0 $pid` each round, cleans up if dead; idle reclamation judges via `idle/<key>.start` startup timestamp + `idle/<key>` timeout minutes (0=infinite), recursively SIGKILL kills backend process tree on timeout, **does not depend on plugin implementing `/stop`**
- Idle reclamation duration supports **custom arbitrary minutes** (settings page "Custom (minutes)" input box), also selectable preset 3 / 5 / 10 / 15 minutes (default 5) or "**Unlimited**" (never auto-reclaimed, only stops when actively stopped; does not write idle files)
- Host no longer polls to determine idleness, only does port detection and state cleanup; supervisor handles actual process killing
- Combined with "Backend Runtime Settings" idle reclamation timeout, after user exits plugin for set duration, backend is auto-killed without manually entering Termux to run commands

### Permission Button Text Shortened

- Permission management page "Grant/Revoke All Permissions" button changed to short text "**Grant All**" / "**Revoke All**" (en: `Grant All` / `Revoke All`), layout `weight(1f)` ensures complete display without truncation

### Plugin Templates Refined by Type

- `README.md.tmpl` rewritten to **typed rendering**: generates corresponding directory tree, development guide, packaging steps, and packaging file description based on plugin type (native / Web / Web+backend / CUI), fixes `{{MAIN_CLASS_PATH}}`/`{{WEB_SECTION}}`/`{{DEVELOPMENT_GUIDE}}` placeholders and `{{PLUGIN_ID}` typo that were never passed in original template
- Web template variable adds `PLUGIN_DESCRIPTION`, blank homepage renders with plugin description

### Documentation and Compatibility

- `permissions` / `dependencies` / MIME and other list fields **simultaneously compatible with comma-separated strings and JSON arrays** (wizard reads back plugin.json also reuses compatible parsing)
- Test plugin `plugin.json` streamlined: removes `signature`/`updateUrl`/`notice`/`backendRuntime`/`backendPort`/`backendEntry`/`backendPreCommand`/`backendMaxRetries`/`backendLogLevel`/`backendArgs` and other unnecessary or legacy fields, only retains actually effective fields; `web_plugin_template` changed to pure frontend (no `plugin.dex`/`src/`)
- Built-in documentation (README / Help / CHANGELOG) updated; version number upgraded to **5.5.0 (Build 21)**

### Real Termux Shared Supervisor

- Real Termux (proot or native mode) changed to **single resident shared supervisor**: container/session initialized only once, all plugin backends run as supervisor child processes, subsequent plugin startup saves proot initialization overhead (cold startup about 5s)
- Built-in Termux (alpine, about 2s) remains unchanged (each plugin has its own proot)
- Communication protocol (control directory `<plugins_root>/.uin/`): `cmd/<key>.cmd` (startup command), `pid/<key>` (backend PID), `stop/<key>` (stop request), `idle/<key>` (idle minutes, 0=infinite), `idle/<key>.start` (startup timestamp), `alive` (supervisor alive marker), `host_alive` (host heartbeat, touch every 30s, supervisor auto-exits on 300s timeout), `shutdown` (exit marker), `keep_alive` (background keep-alive marker)
- proot startup: `proot-distro login <container> --bind '<plugins_root>:/plugins' -- sh -lc 'sh /plugins/.uin/supervisor.sh /plugins'`; native: `sh '<plugins_root>/.uin/supervisor.sh' '<plugins_root>'`
- Idle reclamation: supervisor independently times out and recursively kills process trees per plugin based on `idle/<key>.start` startup timestamps; `kill -0 $pid` detects process liveness
- Supervisor stays resident during host lifetime (even after all backends reclaimed); host writes `shutdown` marker on exit, supervisor auto-exits (container exits accordingly)
- Software preheats supervisor (`prewarm`) in background on startup, also triggered when saving backend settings
- Backend settings page adds "Shared Scheduler" status card (RUN_COMMAND permission + supervisor alive status)
- Performance: removes probeRealTermux (saves 1.5~4s), polling interval 200ms, host_alive 300s timeout; warm startup ~0.5s, warm restart ~2s, cold startup ~4s

### Background Keep-Alive

- Adds "Background Keep-Alive" toggle (backend settings page → real Termux section)
- When enabled: writes `keep_alive` marker, supervisor no longer exits when host process is killed (only exits on explicit `shutdown`); combined with **battery optimization exemption** (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) + notification bar keep-alive + **Shizuku/Dhizuku** permissions to maintain background survival
- Displays current Shizuku/Dhizuku permission status (available/unavailable)

### Crash Fixes and Experience Optimization

- Fixes MarkdownRenderer `appendReplacement` crash: replacement string containing `$` treated as group reference causing `IllegalArgumentException`, all three `appendReplacement` calls changed to use `Matcher.quoteReplacement()` escaping
- Fixes DocViewerScreen crash: `MarkdownRenderer.toHtml()` exception uncaught causing entire Activity crash, adds try-catch to display error information
- Fixes DocViewerScreen background color inconsistent with host: CSS body background changed from hardcoded `#f5f5f5` to `transparent`, WebView sets background color via `UIConfig.getBackgroundColor()`

### Startup Environment Auto-Installation

- Software auto-detects and installs Termux bootstrap + Alpine container in background on startup (built-in mode only), no manual operation needed
- Bootstrap installation immediately unblocks terminal (`_isEnvironmentInstalling = false`), terminal black screen issue fixed
- Alpine installation fully asynchronous, does not block terminal creation; Toast prompt during installation
- `ensureAlpine` adds `_isAlpineInstalling` lock, prevents concurrent restore causing "container is busy"
- After installing bootstrap, auto-writes environment variable file (`writeEnvironmentToFile`), ensures terminal bash has correct environment

### Static Desktop Shortcuts

- Dynamic plugin shortcuts replaced with **4 commonly used page static shortcuts**: Docs (DocBrowserActivity), Terminal (TermuxActivity), Backend Settings (BackendSettingsActivity), UI Personalization (UIConfigActivity)
- Removes dynamic shortcut creation/refresh/deletion logic in `PluginManager`, no longer exceeds limit due to frequent refreshes

---

## [5.4.0] - 2026-08-10

> This version is a **proactive capability extension**: adds **plugin receiving external content** (system "Share / Open with other apps" → relay page selects plugin) and **plugin multi-instance** (same plugin runs multiple independent instances simultaneously), and adds relay page search and plugin management page "Add Desktop Shortcut" entry.

### Plugin Receives External Content (Intent Relay, openWith)

- Adds **outbound open channel**: system/other apps "Share" or "Open with other apps" **text, links, files** can be sent to UIN Tool; relay page lists all plugins declaring `openWith` that match, user selects which plugin to handle
- `plugin.json` adds **`openWith`** field: `enabled` / `label` (relay page display name) / `mimeTypes` (supported MIME, supports `text/*`, `*/*` wildcards) / `acceptText` / `acceptUrl` / `acceptFile` (individual toggles for text, links, files)
- Supports **single file, multi-file (`SEND_MULTIPLE`)** reception, files auto-copied into plugin `<pluginDir>/.incoming/`, readable by plugin backend (proot container mounts `/plugins/<id>/.incoming`)
- **Web plugins** read via: host injects `window.UINOpenData` / `window.getOpenData()`, can also use `UINPlugin.getOpenData()` (returns JSON string `{}`, contains `kind`/`type`/`mime`/`url`/`text`/`uri`/`name`/`filePath`/`files` fields)
- **Native plugins** read via: `onHostEvent("host.open", bundle)` carries `instanceId` / `openDataJson`
- Auto-opens when only 1 plugin matches; no match shows relay page prompt; relay page supports **search** (filter by display name / plugin ID / description)
- Plugins declaring `openWith` appear in system share panel as "UIN Tool" entry (`ACTION_SEND` / `SEND_MULTIPLE` / `VIEW` + `text/*`, `*/*`, generic MIME)

### Plugin Multi-Instance (Multi-Instance)

- **Web / CUI plugins support multi-instance by default**: each opening starts new instance, page state, JS interface, backend mutually isolated
- **Native plugin multi-instance**: default single instance (reuses same instance on repeated opening), after enabling "Native Plugin Multi-Instance (Experimental)" in development tools page, each opening creates independent `PluginInterface` instance and View
- Each instance has globally unique **`instanceId`**, host isolates lifecycle callbacks, WebView cache, native plugin instances and backend by "instance key" (`pluginId:instanceId`)
- **Backend and instance isolation**: default multi-instance reuses same backend process (shared port); "Per-Instance Independent Backend Port" in "Development Tools" when enabled, each instance has its own backend process and port (`startBackendInstance` starts by instance key), mutually independent

### Relay Page Search

- "Open with..." relay page adds **search box**: filters candidate plugins by display name / plugin ID / description in real-time, convenient for quick positioning when there are many plugins

### Plugin Management Page Adds Shortcut

- Plugin management page list item "**Launch**" button changed to "**Add Desktop Shortcut**" (icon `+`), click to directly create desktop shortcut for that plugin, no need to enter details first

### Version Upgrade

- Version number upgraded to **5.4.0 (Build 20)**

---

## [5.3.0] - 2026-08-08

> This version is a **comprehensive refinement**: unified UI component system with glass effect implementation, enhanced color picker (visual color picker + dark mode), enhanced plugin category management, adds Shizuku / Dhizuku permission support, and verifies and fixes all UI personalization page features.

### New Global Gradient Background Effect

- Adds **global gradient background**: can be enabled/disabled in "UI Personalization" > "Effects" page, takes effect on **all pages**
- Supports **single-select (single-color gradient) / multi-select (multi-color gradient)** two modes, multi-select can choose 2-6 colors, supports add/delete/modify
- Supports **gradient direction setting**: can separately specify "**start direction**" and "**end direction**" (6 directions selectable)
- **Default single-color gradient (theme-adaptive)**: light `#FFC4D6DF` / dark `#FF4C4F51`, direction **bottom-right → top-left**; old "multi-color three-color default" auto-migrates, user custom configurations unaffected
- Configuration persists with save, **supports export/import** (includes `color`/`color_dark` fields) and "Restore Defaults"
- Gradient drawn on theme root layout, **top title bar follows gradient background**, auto-adapts with light/dark theme

### Glass Effect Transparency Increased

- Glass card/glass background transparency increased overall, glass texture more pronounced

### Unified UI Component System (Full Implementation)

- `Unified*` components become the **sole implementation source**: unified buttons/cards/input fields/text/switches/tags/icon buttons/list items/progress bars/dialog system, etc.
- `UIComponents` refactored into **thin delegation layer**, all screens (20+) migrated to directly use `Unified*` components, API fully compatible
- Unified cards (Glass)/input fields/dialogs support **glass effect**: semi-transparent background, no border, no shadow, follows theme

### Color Picker Enhancement

- Adds **visual color picker** (hue bar + saturation/brightness panel, click/drag to pick any color) and **hex input box**, real-time sync with RGB/Alpha
- Dialog color scheme **follows light/dark theme** (night mode), retains sliders and preset palette

### Plugin Management and Categories

- Plugin details page and export/delete action bar add "**Change Category**", supports individual/batch modification, can select existing categories or custom
- Category filter bar supports **horizontal swipe**; plugin item **long-press** shows details popup (info, file structure, plugin.json raw text), can directly **change category / uninstall**
- Checkboxes **only show in selection mode**, top bar adds selection mode toggle; **batch delete fix**: supports deleting all selected plugins at once (with quantity confirmation dialog)

### Plugin List Scrollbar (Removed)

- Tools page plugin list and plugin management page list **remove right-side vertical scrollbar**, list items **scroll as-is**, no animation displacement

### Page Slide Transition No Longer Fades Dark

- `slide_in/out_left/right.xml` all remove alpha fade-in/fade-out, old/new pages slide in/out **maintaining brightness throughout**, only retains displacement and scale

### Bottom Navigation Floating Style / Wizard Action Bar / Button Outline

- Bottom navigation changed to **floating style**: card background, rounded corners and shadow, covers content without clipping; clicking **press-to-scale**, selected icon enlarges, no ripple
- Development wizard "Next" action bar changed to **floating pure transparent**: removes fixed height/card background/shadow, tight to buttons; content area **full-height scrolls**
- Outline buttons (Outlined) add explicit 1dp theme outline, white/transparent background buttons have clear contours

### Dialog Background Fully Consistent with Main Background

- Dialogs (unified dialogs/loading/bottom/update/color picker/alert) background **same gradient as main page, fully opaque**, no longer shows through to components behind
- Original Material3 `AlertDialog` unified replaced with `UnifiedAlertDialog`; transparent text buttons add 1dp theme outline (`UnifiedDialogTextButton`)

### UI Personalization Page Optimization

- Top tab bar follows background color and removes bottom border line
- Gradient "mode / start / end direction" changed to **dropdown**, all gradient configuration merged into single card
- Code editor file list background follows main background
- **Feature verification & fixes**: ripple toggle actually works, status bar/navigation bar color customizable, dark primary (`primary_dark`) integrated into theme

### Permission Management Enhancement + Status Auto-Refresh

- Adds **Shizuku** and **Dhizuku** permission support (fully using official API)
- Permission checkmark status **auto-refreshes** (callback/authorization listener/page return trigger), no longer needs manual pull-to-refresh

### Code Structure Optimization

- Mirror constants, file utilities, size formatting converged to single implementation; Repository naming unified (`BackupRepository` → `IBackupRepository`)

### Version Upgrade

- Version number upgraded to **5.3.0 (Build 19)**

---

## [5.2.0] - 2026-08-06

### Packaging Logic Refinement (Package Everything)

- `JavaToDexCompiler.packageTpk` rewrite: no longer selects only specific directories by type for packaging, changed to recursively package entire project directory (`web/`, `scripts/`, `scripts/backend/server.py`, `start.sh`, `res/`, `src/`, and any resources all included in TPK), skips hidden files and `.tpk` output, avoids duplicate entries
- Explicitly adds `plugin.json`, `icon.png`, `README.md`, native placeholder/real `plugin.dex` (prioritizes recognizing real DEX's `dex\n` magic)
- Web plugins without `web/index.html` still write default page as fallback

### Update Logic Refinement

- Silent update (once daily): adds `KEY_LAST_UPDATE_CHECK` (epoch day) and `get/setLastUpdateCheckDay`, `get/setLastChangelog`, `MainContent` top `LaunchedEffect` triggers background check once daily, shows update dialog when new version exists and not ignored
- Adds shared component `ui/components/UpdateContent.kt` (`ReleaseChangelog` Markdown rendering + `UpdateDialog` popup + `UpdateContent` body), shared between Splash and management page "Check for Updates"
- Management page "Check for Updates" card changed from plain text ConfirmDialog (only shows first 200 characters, no Markdown) to full Markdown `UpdateDialog`
- Version update guide page: `isVersionUpdate` with changelog uses full-screen Markdown page (`VersionUpdateScreen`), shares `ReleaseChangelog` rendering with popup

### Built-in Termux Alpine Installation Speedup

- `ProotContainerManager.ensureAlpine()` removes network `pkg install proot-distro -y` (main cause of slow first install), now only does existence check; first install only has `proot-distro restore` (decompresses about 19MB rootfs) one-time overhead
- If proot-distro is indeed missing, only logs/status prompt, restore ends with clear error, no longer silently uses network

### Development Wizard Refinement

- Packaging no longer auto-exits: bottom button shows "Package" before packaging, changes to "Finish" after success, click to exit
- Create plugin configuration page completes all fields (minimum host version, API level, category, update URL, dependencies), adds permission multi-select (37 permissions chip)
- `plugin.json` editor popup uses new `JsonSyntaxHighlighter` (`VisualTransformation`) for JSON syntax highlighting
- Configuration field info icons changed to unified overview: info icons beside each field removed, only retains title row overview button (popup introduces all fields completely)

### Code Editor

- File tree `FileTreeItem` uses `combinedClickable`: long-press shows anchored menu (view properties / rename)
- Properties popup shows filename, type, line count, character count; rename popup validation (non-empty, no duplicates), cross `files`/`contents`/`currentFile` synchronized rename with success/failure prompt

### Plugin Management Page

- Click plugin card opens new scrollable details dialog (`PluginDetailDialog`):
  - **plugin.json fields**: ID, version, minimum host version, API level, name, author, description, category, UI type, entry, main class, update URL, plugin notice, dependencies, permissions, startup command
  - **File structure**: Plugin directory file tree (directories/files with sizes)
  - **plugin.json raw text**: Read from disk and formatted (fallback to `PluginInfo.toJson()` on failure)
  - Bottom shows total plugin size and file count, can directly run plugin

### Backend Settings Reorganization

- "Backend Runtime Settings" changed from popup to complete page (`BackendSettingsActivity` + `BackendSettingsScreen`, with back bar): implementation/environment/container/idle reclamation settings
- Real Termux section adds "Initialization Command" card, upper right copy icon one-click copy; command logic extracted to `BackendConfig.buildRealTermuxSetupCode()`, shared with plugin runtime guide
- Management page card order: Plugin Management → Permissions → Development Tools → Documentation → Backup → UI Personalization → Backend Settings → GitHub Acceleration → Widgets → Check for Updates
- Development page removes backend runtime settings entry and old `BackendSettingsDialog.kt`

---

## [5.1.0] - 2026-08-06

### Backend Runtime Architecture Refactoring (Core)

**Adds Global Backend Runtime Settings:**
- Adds "Backend Runtime Settings" (`BackendConfig` + development/management page settings popup), globally controls runtime environment for all backend plugins, persisted in `uin_backend_prefs`:
  - **Built-in Termux** (default): Uses app's built-in lightweight Termux, forced through Proot shared Alpine container (`alpine`)
  - **Real Termux** (`com.termux`): Launches external Termux via `RUN_COMMAND`, can optionally select Termux native or Proot container (container name configurable, default `alpine`)
- Adds **idle auto-reclamation**: Backend idle beyond configurable time (default 5 minutes, can set 3/5/10/15) auto-stops, active requests refresh the timer

**Backend Startup Command Unified (`backendStartCommand`):**
- Removes old language-based startup (python/node/php/... + `backendPort`/`backendEntry`/`backendPreCommand`), all unified to `backend = "other"` + `backendStartCommand` single path
- After plugin opens, host executes `sh -lc` to start script, environment variables (`$PORT`, `$PLUGIN_ID`, `$PLUGIN_DIR`, `$WORK_DIR`, etc.) inlined
- Legacy backends auto-migrate on loading (synthesize startup command in memory), no changes needed for published plugins
- **Removes pre-start command (`backendPreCommand`) popup flow**: deletes "Run Now/Later/Cancel" query dialog and `PreCommandResultReceiver`, `pre_cmd_done` marker no longer used

**Real Termux Support:**
- Adds `RealTermuxRuntime` wrapping `com.termux.app.RunCommandService`'s `RUN_COMMAND` intent, adds `com.termux.permission.RUN_COMMAND` permission declaration and `com.termux` package detection
- On startup failure, auto-detects and provides guide: `allow-external-apps=true`, `termux-setup-storage`, `proot-distro install`, RUN_COMMAND permission grant instructions
- Real Termux processes cannot be terminated by host, backend stop changed to calling agreed HTTP `/stop` endpoint for graceful shutdown

### CUI Terminal Startup Optimization

- Built-in Termux: Directly launches full-screen `TermuxActivity` in foreground (`EXTRA_SESSION_ACTION = SWITCH_TO_NEW_SESSION_AND_DONT_OPEN_ACTIVITY`), no longer depends on overlay permission
- Real Termux: Launches `com.termux` full-screen terminal after creating session via `RUN_COMMAND`
- Both paths changed to pure fade transition (`overridePendingTransition(R.anim.fade_in, 0)`), fixes system desktop visible during cross-fade gap

### Development Tools Integration

- "Runtime Logs" and "Developer Options" merged into standalone "Development Tools" page (`DevToolsActivity`/`DevToolsScreen`), entered from single management page menu
- Management page removes "Runtime Logs" and "Developer Options" entries, adds "Development Tools" and "Backend Runtime Settings" entries
- Auto-jumps to "Development Tools" page to display crash log after crash (original log page logic migrated to new page)

### Plugin Development Refinement

- web + backend plugin wizard no longer generates `web/script.js`, changed to generate inlined script `web/index.html` (`simple_index.html.tmpl`)
- Backend template changed to unified generation of `scripts/start.sh` (startup command) + `scripts/backend/server.py` (reads `$PORT` + `/health`, `/stop` endpoints), no longer generates different backend entries by language
- `plugin.json` editor dialog completes backend fields (`backend="other"`, `backendStartCommand`, `backendStartEntry`, `backendAutoStart`, `backendTimeout`, `backendHealthCheck`), `applyPluginJson` reads back synchronously
- Development page removes language-based backend selection dialog, "Web UI + Backend" unified enters wizard to fill startup command

---

## [5.0.0] - 2026-08-05

### Full Internationalization (i18n)

- All hardcoded Chinese text in the app migrated to string resources: default English (en) + complete Simplified Chinese (zh-rCN), removed Japanese resources
- Covers 2600+ string keys, involving all screens: main interface, plugin management, permissions, repository, logs, backup, mirrors, documentation/help, development wizard, code editor, desktop widgets, etc.

### Dynamic Theme Engine

- Adds JSON dynamic theme engine: `UINToolTheme` reads UIConfig color scheme and takes effect immediately, supports dark mode synchronization
- Plugin WebView injects `--uin-*` CSS variables, theme color synchronizes with app
- Corner radius, font size all changed to configuration-driven, covering all pages
- Management bottom navigation bar and system status bar color follows theme, fixes purple theme residue

### Bottom Navigation Refactoring

- Bottom navigation changed to self-drawn (Row + clickable(indication=null)), avoids material3 NavigationBar / LocalIndication version differences
- Top thin border drawn along rounded corners, indicator icon changed to terminal prompt `>_`
- Tab switching adds horizontal slide + fade-in transition animation (AnimatedContent)

### Pull-to-Refresh Unification

- Removes all page top-right refresh icons, unified to Material 3 PullToRefreshBox pull-to-refresh
- Empty list state also supports pull-to-refresh; indicator uses theme color and fixed center
- 8 refreshable pages show "last update time", time fades in and auto-fades out after 1 second

### UI Optimization & Interaction

- Plugin list add/remove animation (animateItem + key)
- Repository/plugin management loading changed to skeleton screen (breathing flash placeholder)
- Mirror management "add mirror" changed to bottom-right FAB
- Toast unified to Material Snackbar (global host + lifecycle-aware)
- Glass effects applied to all cards and dialogs (UI personalization toggle control)
- Global Activity switching changed to "**slide + fade-in/fade-out**: old screen slides out and fades out, new screen slides in and fades in (`slide_in/out_*` includes displacement and opacity animation)
- Page slide transition animation **adds scale effect**: old screen **shrinks** when sliding out (scale 1.0→0.9), new screen **enlarges** when sliding in (scale 0.9→1.0), pivot at view center, switching has more front-to-back depth (displacement + scale + opacity compound animation)
- Management page top bar unified to `ManageTopAppBar`, color follows theme and page background

### Other Optimizations

- Light/dark color palettes can be edited and used simultaneously, app loads theme on startup
- Splash restores transparent background icon, faster startup (700ms fade-in scale animation)
- Fixes management page back/save button click not working, mirror dialog purple background, etc.

---

## [4.5.0] - 2026-08-03

### Proot Container Runtime + Custom Backend

#### Proot Container Runtime (`backendRuntime: "proot"`)

- Plugin backend can run in a **shared Alpine container**, isolated from host environment
- Auto-initializes Termux environment on first use, restores Alpine container offline from `assets/alpine.tar.xz` via `proot-distro restore`
- `assets/alpine.tar.xz` is backup generated by `proot-distro backup alpine`, built-in pre-installed Python and other dependencies
- Can use `apk add` inside container to install dependencies, does not pollute host Termux environment
- Plugin directory auto-bound to `/plugins/<pluginId>` inside container, entry file directly visible in container
- `127.0.0.1:PORT` inside container communicates with host, backend API calls require no extra configuration
- Environment pipeline: Termux ready → Alpine ready → pre-start command → start backend

#### Pre-Start Command (`backendPreCommand`)

- Plugins can configure a pre-start command, executed in the Termux terminal (e.g., install dependencies, initialize data)
- On first open, popup to choose: "Run Now" / "Later" / "Cancel"
- After successful execution (exit 0) once, permanently skipped (`pre_cmd_done` marker, stored in `plugin_data_<id>`)
- On execution failure, automatically returns to plugin page and shows exit code and error message

#### Custom Backend Mode (`backend: "other"`)

- Host does not auto-start backend process; pre-start command launches service in terminal
- Backend readiness determined by TCP port polling (200ms), timeout relaxed to 90s+ for container cold startup
- Supports portless plugins (`backendPort: 0`), pre-command session alive means running

#### Backend Connection Speedup

- Three OkHttpClient instances add `.proxy(Proxy.NO_PROXY)`, prevents system proxy hijacking loopback traffic
- `waitForReady` removes 1s hardcoded delay, changed to 200ms TCP port detection + HTTP health check polling
- When stopping backend, terminates by process group `SIGKILL` (`Os.kill(-pid, SIGKILL)`), ensures proot child processes also exit

#### Other Fixes

- Fixes onboarding flash and re-popup after skipping: removes SplashActivity dual navigation paths, unified to Compose-driven, fixes permission dialog first-frame flash

#### Wizard & Documentation

- Plugin wizard supports "Backend Runtime Environment" (Termux native / Proot container) and "Pre-Start Command" configuration
- Backend selection adds "Custom (Manual Start)" type
- **CUI Terminal Plugin**: Create plugin adds "CUI Terminal (Command-Line Interface)" type, 4-step wizard auto-generates `scripts/script.py` example script and startup command configuration
- Changelog, help documentation, README updated

### Template Export Refactoring + Development Tools Optimization

#### Plugin Template Export Refactoring

- Export template changed to directly copy **7 packaged plugins** from `assets/test_plugins/` (cuitest / othertest / termux / allapi / storage / NativeTestPlugin / web_plugin_template) as importable ready-made templates
- Auto-generates `README.txt` on export, listing each template file's purpose and import usage
- Cleans up original scattered plugin templates in assets, unified by built-in packaged plugins

#### Export Flow Fix

- Fixes "Exporting..." button getting stuck: export changed to background thread execution, resets state on main thread after completion
- Toast display thread-safe: background thread calling Toast no longer crashes (auto-switches to main thread)

#### UI Optimization

- Create plugin related buttons changed to pure theme color (`PrimaryButton`), removes gradient style

#### Build Optimization

- Streamlines `proguard-rules.pro`: only retains important code that might be deleted by R8 — **shell plugin host placeholder implementation**, `@JavascriptInterface` methods, plugin JSON models, etc.; removes overly broad rules, reduces release package size

---

## [4.4.4] - 2026-08-02

### Plugin Dialog System Unification + Interaction Fixes

#### Plugin Dialog System Unification

- Plugin dialogs all changed to app's built-in Compose unified dialog components (`UnifiedDialog` / `UnifiedConfirmDialog` / `UnifiedInfoDialog`)
- Removes old `UnifiedViewDialog` custom popup implementation
- JS `alert` / `confirm` / confirm dialog / input dialog / special permission popups unified through the same dialog components

#### Dialog Queue Mechanism

- Multiple popup requests display in sequence, no longer overwrite each other
- Automatically shows the next popup after the previous one closes
- Popup requests support callback style: `showConfirmDialog(title, message, callbackId)`, `showPromptDialog(title, hint, callbackId)`

#### Interaction Fixes

- Fixes plugin page unable to scroll/click: dialog overlay hidden by default, only shows when popup is displayed
- Fixes confirm dialog not showing
- Fixes screenshot function unable to save (changed to view drawing capture method)
- Fixes screenshot silent failure when no storage permission

---

## [4.4.0] - 2026-07-28

### Major Update: Plugin Data Persistent Storage + Permission System Completion

#### Plugin Data Persistent Storage

- **Unified Data Storage System**:
  - SharedPreferences-based key-value storage
  - Supports String, Int, Long, Boolean, Float, JSON full types
  - Each plugin has independent storage space (`plugin_data_{pluginId}`)
  - Data version management, supports plugin upgrade data migration

- **Plugin Data Directory**:
  - `data/` directory: Plugin user data storage
  - `cache/` directory: Plugin cache file storage
  - Plugin update auto-preserves `data/` directory, user data not lost
  - Auto-cleans all data when uninstalling plugin

- **File System API (Web Plugin JavaScript)**:
  - `writeFile(fileName, content)`: Write file
  - `readFile(fileName)`: Read file
  - `deleteFile(fileName)`: Delete file
  - `fileExists(fileName)`: Check if file exists
  - `listFiles()`: List all files
  - `getFileSize(fileName)`: Get file size
  - `clearCache()`: Clear cache

- **KV Storage API (Web Plugin JavaScript)**:
  - `setStorage(key, value)` / `getStorage(key)`: String storage
  - `setStorageInt(key, value)` / `getStorageInt(key, default)`: Integer storage
  - `setStorageBool(key, value)` / `getStorageBool(key, default)`: Boolean storage
  - `setStorageFloat(key, value)` / `getStorageFloat(key, default)`: Float storage
  - `setStorageJSON(key, json)` / `getStorageJSON(key)`: JSON storage
  - `removeStorage(key)`: Delete key
  - `clearStorage()`: Clear all data
  - `containsStorageKey(key)`: Check key existence
  - `getAllStorage()`: Get all data
  - `getStorageKeys()`: Get all keys

- **Batch Operations API (Web Plugin JavaScript)**:
  - `setStorageBatch(jsonData)`: Batch write
  - `getStorageBatch(keys)`: Batch read

- **Data Statistics API (Web Plugin JavaScript)**:
  - `getStorageStats()`: Get storage statistics (KV count, file count, total size, cache size)
  - `getDataVersion()`: Get data version
  - `exportData()`: Export all data as JSON
  - `importData(jsonData)`: Import data from JSON

- **Native Plugin Storage API (Kotlin)**:
  - `PluginContext.putString/getString`: String storage
  - `PluginContext.putInt/getInt`: Integer storage
  - `PluginContext.putBoolean/getBoolean`: Boolean storage
  - `PluginContext.putJSON/getJSON`: JSON storage
  - `PluginContext.writeFile/readFile`: File read/write
  - `PluginContext.deletePluginFile`: Delete file
  - `PluginContext.listPluginFiles`: List files
  - `PluginContext.getPluginFileSize`: Get file size
  - `PluginContext.getStorageStats`: Get storage statistics
  - `PluginContext.getPermissionState/setPermissionState`: Permission state management

- **Data Migration**:
  - Old `web_plugin_` SharedPreferences data auto-migrates to new system
  - Auto-executes migration on first launch, transparent to users

---

#### Permission System Fully Completed

- **Permanent Authorization State**:
  - Plugin permission status persisted to SharedPreferences
  - State values: 0=unauthorized (show popup), 1=authorized (enter directly), 2=denied (enter directly)
  - One-time authorization, permanently effective, no repeat popups

- **Permission State Management**:
  - `PluginContext.getPermissionState()`: Read permission state
  - `PluginContext.setPermissionState(state)`: Write permission state
  - `PluginContext.shouldShowPermissionDialog()`: Check if popup needed
  - Supports clearing permission state (for debugging or re-authorization)

- **Permission Popup Optimization**:
  - Material Design 3 style popup
  - Displays all missing permissions and their descriptions
  - Regular and special permissions grouped display
  - Click cancel exits directly, does not enter plugin
  - Click authorize requests permission, enters plugin after granting

- **Permission Request Flow**:
  - State 1: Enter plugin directly
  - State 0 or 2: Check actual permissions, popup if missing
  - User clicks authorize → request permission → set state to 1 after granting
  - User clicks cancel → set state to 2, exit plugin
  - Some permissions denied → Toast prompt, set state to 1, no more popup

- **Special Permission Handling**:
  - Overlay, modify system settings, and other special permissions
  - Guide users to system settings to manually enable
  - Can still enter plugin after special permissions are denied (some features unavailable)

- **Permission Status Visualization**:
  - Plugin management page displays permission status
  - Permission management page can view each plugin's permission details
  - One-click authorize all permissions

---

#### Web Plugin API Major Expansion

Adds **140+ API** interfaces, covering the following categories:

| Category | API Count | Description |
|----------|-----------|-------------|
| Device Info | 16 | Model, version, screen, memory, CPU, build info, etc. |
| Sensors | 9 | Accelerometer, gyroscope, light, proximity, magnetic field, orientation, pressure, temperature, humidity |
| Location Services | 2 | Get location, reverse geocoding |
| Screen/Display | 5 | Brightness, auto brightness, display info, font scaling |
| System Settings | 7 | Airplane mode, Bluetooth, WiFi, mobile data, location, NFC, auto-rotate, do not disturb |
| Storage Info | 3 | Total capacity, available capacity, usage percentage |
| Network Data | 11 | Network info, WiFi info, signal strength, carrier, IP, speed, Ping |
| Battery | 5 | Level, health, voltage, temperature, technology |
| Audio | 5 | Volume, max volume, mute, headphone status |
| Time/Date | 5 | Current time, timezone, daylight saving |
| System Language | 4 | System language, country, region |
| App Management | 7 | App list, open app, app info |
| File Operations | 15 | Read/write/delete, copy/move, directory operations, file info |
| Network Requests | 5 | GET, POST, PUT, DELETE, download |
| Permissions | 3 | Check, request, batch request |
| UI | 4 | Loading, confirm dialog, input dialog |
| Clipboard | 3 | Copy, get, clear |
| Vibration | 2 | Vibrate, cancel |
| Notifications | 2 | Send, cancel |
| System Operations | 10 | Open various settings, fullscreen, keep awake, screenshot |
| Events | 2 | Send event, add listener |

---

#### Code Editor Enhancement

- **Syntax Highlighting Fix**: Fixes TextMate syntax loading issue
- **Theme Application Optimization**: Correctly applies theme when switching files
- **Performance Optimization**: Reduces unnecessary recomposition

---

#### Bug Fixes

- Fixes permission popup clicking cancel still entering plugin
- Fixes permission state persistence failure
- Fixes some permissions still repeatedly popup after being denied
- Fixes `PluginPermissionManager` method signature error
- Fixes `PluginJSInterface` missing `ping` and other APIs
- Fixes `setStorageBatch` method does not exist
- Fixes permission request result callback not properly forwarded

---

## [4.2.0] - 2026-07-24

### Major Update: Termux Backend Integration + Plugin Development Enhancement

#### Termux Backend Integration

- **Plugin Backend Support**: Web plugins can directly start Termux backend services
  - Supports Python, Node.js, PHP language backends
  - Supports binary executable files as backends
  - Backend services auto-start, transparent to users
  - Backend process lifecycle management (auto-stops when plugin closes)

- **Backend Communication Protocol**:
  - HTTP API communication (no WebSocket needed)
  - Backend must provide `/health` health check endpoint
  - Backend auto-allocates port (default 8000)

- **Backend Template**: `python_template.tpk` template
  - Uses Python built-in `http.server`, no need to install Flask
  - Compatible with Python 3.14+ (removes `cgi` module dependency)
  - Supports computation, logging, querying, system commands, and other APIs

#### Plugin System Enhancement

- **Plugin Notice Feature**:
  - Plugins can declare `notice` field in `plugin.json`
  - Notice popup auto-displays on first plugin open
  - Users can choose "Don't prompt again" or "Remind later"
  - Plugin management page can view complete notice

- **Plugin Creation Wizard Optimization**:
  - Unified "Create Plugin" entry, popup selects frontend type
  - Supports native UI, pure WebView, WebView + backend three modes
  - Backend selection: Python, Node.js, PHP, binary files
  - Web plugins auto-generate blank HTML/CSS/JS files
  - Binary backend supports directly selecting executable files

#### Development Tools Enhancement

- **Export Templates**: Adds `python_template.tpk` template
- **Code Editor**:
  - Both native and Web plugins support code editor
  - Import existing Web projects (ZIP) functionality

#### Backend Management

- **PluginBackendManager**: Unified backend process management
  - Process start/stop/status query
  - Output monitoring (stdout/stderr)
  - Health check (waits for service ready)
  - Port auto-allocation

---

### UI Unification and Optimization

- Plugin notice popup uses Compose `AlertDialog`
- White background, Material 3 button style
- Removes all Emoji
- Development page button colors unified

---

## [4.1.0] - 2026-07-17

### Major Update: Code Editor Upgrade (Sora Editor)

#### Code Editor Comprehensive Upgrade

- **Sora Editor Integration**: Uses professional Sora Editor engine
  - Based on `io.github.rosemoe:sora-editor` 0.24.4
  - Uses `AndroidView` for perfect embedding in Compose
  - Supports syntax highlighting for 30+ programming languages

- **TextMate Syntax Highlighting**:
  - Supports Java, Kotlin, Python, JavaScript, TypeScript
  - Supports HTML, CSS, JSON, XML, Markdown
  - Supports Shell, SQL, Go, Rust, PHP, Ruby, Swift
  - Supports Dart, Lua, Scala, Perl, Haskell, Elixir
  - Supports Erlang, Clojure, Groovy, Dockerfile, Makefile
  - Supports INI, Properties, TOML, YAML, and other 30+ languages

- **Theme System**: Built-in 28+ code editor themes
  - Dark themes: dark-plus, dracula, one-dark-pro, material-theme, etc.
  - Light themes: vitesse-light, github-light, solarized-light, etc.
  - One-click theme switching, takes effect in real-time

- **Editor Feature Enhancement**:
  - Line number display
  - Code folding
  - Bracket matching highlighting
  - Smart auto-indentation
  - Undo/Redo history
  - File tree management (sidebar)
  - File type icons

---

## [4.0.0] - 2026-07-14

### Major Refactoring: Kotlin + Jetpack Compose Comprehensive Upgrade

#### Technology Stack Comprehensive Upgrade

- **Kotlin Full Migration**: Core code migrated from Java to Kotlin
  - 134 Kotlin files, 39 Java files
  - Leverages Kotlin null safety, coroutines, extension functions, etc.
- **Jetpack Compose**: UI fully migrated to declarative Compose framework
  - Compose 2024.09.00 BOM
  - Material 3 design language
- **MVVM Architecture**: Introduces ViewModel + StateFlow reactive state management
- **Repository Pattern**: Data layer and business layer separation
- **Dependency Injection**: ServiceLocator unified service instance management

#### UI Comprehensive Upgrade

- **Material 3 Design System**: New visual style
- **Dark Mode Completion**: Complete dark/light theme switching
- **Glass Effect**: Frosted glass texture UI components
- **Complete Color Picker**: RGB + Alpha channel independent adjustment
- **38+ Color Configuration Items**: All colors customizable
- **7 Corner Radius Configurations**: Comprehensive UI shape control

#### Terminal Features (Based on Termux)

- **Built-in Termux Engine**: Complete Termux terminal emulator integration
- **Complete Linux Environment**: APT package manager, bash/zsh, etc.
- **Multi-Session Support**: Multiple terminal sessions simultaneously
- **Multi-Window Support**: Android 7.0+ multi-window/split-screen

#### Plugin System Enhancement

- **Plugin Permission System**: Plugin permission management based on Android permission model
- **Plugin Dependency Check**: Auto-checks and prompts for missing dependencies
- **UI Configuration Import/Export**: Supports configuration backup and sharing
- **Complete Backup System**: Backup plugins, configurations, UI themes

#### Development Tools Enhancement

- **Plugin Creation Wizard**: Visual step-by-step guidance for creating plugins
- **Built-in Code Editor**: Supports zoom, syntax highlighting, file management
- **Web Project Import**: Supports importing existing Web project ZIP packages

#### Performance Optimization

- Cold startup time optimized by 30%
- Compose recomposition optimization
- WebView cache pool management
- Memory usage optimization

---

## Upgrade Guide

### From v5.0.0 to v5.1.0

v5.1.0 refactored the backend runtime architecture, please note before upgrading:

1. **Backend runtime environment changed to global configuration**: Legacy fields in old plugins (`backendRuntime`/`backendPort`/`backendEntry`/`backendBinary`, etc.) are no longer used in the new startup workflow; they are auto-migrated to `backendStartCommand` on loading (completed in memory, not written back to plugin file), no plugin changes needed
2. **Pre-start command popup removed**: The old "Run Now/Later/Cancel" `backendPreCommand` popup flow has been deleted, `pre_cmd_done` marker no longer used
3. **Runtime environment switching**: If you need to use real Termux to run the backend, switch in "Backend Runtime Settings" on the "Dev"/"Manage" page, and follow the guide to enable `allow-external-apps`, execute `termux-setup-storage`, grant RUN_COMMAND permission
4. **Backend stop method changed**: Real Termux processes cannot be terminated by the host; backends need to implement the `/stop` endpoint for graceful shutdown
5. **New idle auto-reclamation**: Backend idle beyond set time (default 5 minutes) auto-stops

### From v4.4.0 to v4.4.4

v4.4.4 is a plugin dialog and interaction fix version, please note before upgrading:

1. **Dialog appearance changed**: Plugin dialogs unified to built-in Compose dialog components, style and interaction slightly adjusted
2. **Dialog queuing**: Multiple popup requests will display sequentially, no longer overwrite each other
3. **New APIs**: Adds `showConfirmDialog`, `showPromptDialog` callback-style popup APIs
4. **Compatibility**: Fully backward compatible, plugins do not need modification

### From v4.2.0 to v4.4.0

v4.4.0 is a data persistence and permission system completion version, please note before upgrading:

1. **Data auto-migration**: Old plugin data auto-migrates to new storage system, no manual operation needed
2. **Permission state reset**: Some plugin permission states may need re-authorization after upgrade
3. **API compatibility**: New APIs are fully backward compatible, old plugins do not need modification
4. **Storage location change**: Plugin data is now stored in the `data/` directory

### From v4.1.0 to v4.2.0

v4.2.0 is a Termux backend integration version, please note before upgrading:

1. **Termux environment**: Requires Termux terminal environment to be installed
2. **Python backend**: First use auto-installs FastAPI dependencies
3. **Plugin notice**: Old plugins can manually add `notice` field to `plugin.json`
4. **Compatibility**: Fully backward compatible

### From v3.x to v4.0.0

v4.0.0 is a major refactoring, please note before upgrading:

1. **UI completely rewritten**: New Compose-based UI
2. **Configuration incompatible**: Old UI configurations need to be reset
3. **Plugin compatible**: Plugin system remains backward compatible
4. **Terminal feature enhancement**: Complete terminal experience based on Termux

---

| Item | Info |
|------|------|
| Document Version | 8.3.0 |
| Last Updated | December 13, 2026 |
| Corresponding App Version | v8.3.0 (Build 32) |

---

© 2026 UIN Team. All Rights Reserved.
