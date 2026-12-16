# UIN Tool Development Documentation

## Version Information

| Item | Info |
|------|------|
| Document Version | 8.3.0 |
| Corresponding App Version | v8.3.0 (Build 32) |
| Last Updated | December 13, 2026 |

> **Signing key change (from 7.0.0)**: this release uses a new signing key. Installing over an older build will be rejected ("App not installed" or a signature mismatch); uninstall the old version first. Uninstalling clears app data, so back it up beforehand.

---

## 📑 Table of Contents

### I. Quick Start
- [1.1 Create Plugin](#11-create-plugin)
- [1.2 Configure Plugin Information](#12-configure-plugin-information)
- [1.3 Write Code](#13-write-code)
- [1.4 Compile and Package](#14-compile-and-package)
- [1.5 Import and Run](#15-import-and-run)

### II. Plugin Types
- [2.1 Comparison Table](#21-comparison-table)
- [2.2 How to Choose](#22-how-to-choose)

### III. Native Plugin Development
- [3.1 Basic Structure](#31-basic-structure)
- [3.2 Host Controls (UinViews)](#32-host-controls-uinviews)
- [3.3 Layout Examples](#33-layout-examples)
- [3.4 Accessing Plugin Resources](#34-accessing-plugin-resources)
- [3.5 Plugin Data Storage API](#35-plugin-data-storage-api)

### IV. Web Plugin Development (Without Backend)
- [4.1 Directory Structure](#41-directory-structure)
- [4.2 plugin.json Configuration](#42-pluginjson-configuration)
- [4.3 HTML Template Example](#43-html-template-example)
- [4.4 JavaScript Example](#44-javascript-example)
- [4.5 Host Theme Sync (CSS Variables)](#45-host-theme-sync-css-variables---uin)

### V. Web Plugin Development (With Backend)
- [5.1 Overview](#51-overview)
- [5.2 Backend Runtime Settings (Global)](#52-backend-runtime-settings-global)
  - [5.2.1 Backend Implementation](#521-backend-implementation)
  - [5.2.2 Backend Environment (Real Termux Only)](#522-backend-environment-real-termux-only)
  - [5.2.3 Idle Auto Reclamation](#523-idle-auto-reclamation)
  - [5.2.4 Real Termux Initialization Command](#524-real-termux-initialization-command)
  - [5.2.5 Real Termux Shared Supervisor](#525-real-termux-shared-supervisor)
  - [5.2.6 How the Runtime Environment is Used](#526-how-the-runtime-environment-is-used)
- [5.3 Startup Command and Backend Files](#53-startup-command-and-backend-files)
- [5.4 plugin.json Configuration](#54-pluginjson-configuration)
- [5.5 Frontend-Backend Communication](#55-frontend-backend-communication)
- [5.6 Backend API Specification](#56-backend-api-specification)

### VI. CUI Terminal Plugin Development (New in v4.5.0)
- [6.1 What is a CUI Plugin](#61-what-is-a-cui-plugin)
- [6.2 Directory Structure and plugin.json](#62-directory-structure-and-pluginjson)
- [6.3 Create CUI Plugin (Wizard)](#63-create-cui-plugin-wizard)
- [6.4 Terminal Script Development](#64-terminal-script-development)
- [6.5 Runtime Flow and Lifecycle](#65-runtime-flow-and-lifecycle)
- [6.6 CUI and Backend/Proot Relationship](#66-cui-and-backendproot-relationship)

### VII. Plugin Data Persistent Storage (New in v4.4.0)
- [7.1 Overview](#71-overview)
- [7.2 Data Directory Structure](#72-data-directory-structure)
- [7.3 Web Plugin Storage API](#73-web-plugin-storage-api)
- [7.4 Native Plugin Storage API](#74-native-plugin-storage-api)
- [7.5 Data Migration](#75-data-migration)
- [7.6 Data Version Management](#76-data-version-management)

### VIII. Plugin Security Model (since 7.1.0)
- [8.1 Declarative Permissions Removed](#81-declarative-permissions-removed)
- [8.2 Security Measures Kept by the Host](#82-security-measures-kept-by-the-host)
- [8.3 Bridge Methods and System Permissions](#83-bridge-methods-and-system-permissions)
- [8.4 Risk Notices](#84-risk-notices)

### IX. Plugin Notice Feature
- [9.1 Overview](#91-overview)
- [9.2 Configuration Method](#92-configuration-method)
- [9.3 User Interaction](#93-user-interaction)

### X. PluginInterface Detailed Reference
- [10.1 Method Description](#101-method-description)
- [10.2 Complete Implementation Example](#102-complete-implementation-example)
- [10.3 Plugin Multi-Instance (New in v5.4.0)](#103-plugin-multi-instance-new-in-v540)

### XI. JavaScript API Complete Reference (v4.5.0)
- [11.1 Basic API](#111-basic-api)
- [11.2 Storage API](#112-storage-api)
- [11.3 File System API](#113-file-system-api)
- [11.4 Network Request API](#114-network-request-api)
- [11.5 Device Info API](#115-device-info-api)
- [11.6 Sensor API](#116-sensor-api)
- [11.7 System API](#117-system-api)
- [11.8 System Permission API](#118-system-permission-api)
- [11.9 Backend Communication API](#119-backend-communication-api)
- [11.10 Data Statistics API](#1110-data-statistics-api)
- [11.11 Location & Event API](#1111-location--event-api)

- [11.12 Graphical Session API (x11)](#1112-graphical-session-api-x11)

### XII. Packaging and Importing
- [12.1 Packaging Methods](#121-packaging-methods)
- [12.2 File Structure](#122-file-structure)
- [12.3 plugin.json Complete Fields](#123-pluginjson-complete-fields)
  - [12.3.4 External Content Reception (openWith, New in v5.4.0)](#1234-external-content-reception-openwith-new-in-v540)
- [12.4 Export Built-in Templates](#124-export-built-in-templates-v450)

### XIII. Publishing to Plugin Repository
- [13.1 Repository Requirements](#131-repository-requirements)
- [13.2 Publishing Steps](#132-publishing-steps)

### XIV. Terminal Features
- [14.1 Overview](#141-overview)
- [14.2 Terminal Features](#142-terminal-features)
- [14.3 Common Commands](#143-common-commands)

### XV. UI Personalization Development
- [15.1 Color System](#151-color-system)
- [15.2 Color Configuration Items](#152-color-configuration-items)
- [15.3 Shape Configuration](#153-shape-configuration)
- [15.4 Effects and Skin Configuration](#154-effects-and-skin-configuration-updated-in-v820)
- [15.5 Multilingual Support (New in v5.6.0)](#155-multilingual-support-new-in-v560)

### XVI. Debugging Tips
- [16.1 Log Output](#161-log-output)
- [16.2 Viewing Runtime Logs](#162-viewing-runtime-logs)
- [16.3 WebView Remote Debugging](#163-webview-remote-debugging)

### XVII. FAQ
- [17.1 Q1-Q15](#171-q1-q15)

### XVIII. Best Practices
- [18.1 Naming Conventions](#181-naming-conventions)
- [18.2 Performance Optimization](#182-performance-optimization)
- [18.3 Data Storage Best Practices](#183-data-storage-best-practices)
- [18.4 Security](#184-security)
- [18.5 Version Management](#185-version-management)

### XIX. File Manager
- [19.1 Layout and Navigation](#191-layout-and-navigation)
- [19.2 Browsing, Sorting, and Filtering](#192-browsing-sorting-and-filtering)
- [19.3 File Operations](#193-file-operations)
- [19.4 Recycle Bin](#194-recycle-bin)
- [19.5 Archives and Extraction](#195-archives-and-extraction)
- [19.6 Remote Management](#196-remote-management)
- [19.7 Task Center](#197-task-center)
- [19.8 File Comparison](#198-file-comparison)
- [19.9 Built-in Viewers and Open With](#199-built-in-viewers-and-open-with)
- [19.10 Settings](#1910-settings)

### XX. Graphical Plugin Development (Xvfb + VNC)
- [20.1 Layers](#201-layers)
- [20.2 Session State Machine](#202-session-state-machine)
- [20.3 Scripts and Installation Rules](#203-scripts-and-installation-rules)
- [20.4 Calling from a Plugin](#204-calling-from-a-plugin)
- [20.5 Adding a Desktop Environment](#205-adding-a-desktop-environment)
- [20.6 Debugging](#206-debugging)

### XXI. Technical Support
- [21.1 Contact Information](#211-contact-information)

---

## I. Quick Start

### 1.1 Create Plugin

1. Open the UIN Tool App
2. Click the "**Dev**" tab in the bottom navigation bar
3. Click the "**Create Plugin**" button
4. Select frontend type:
   - **Native UI**: Android View native interface
   - **Pure WebView**: HTML/CSS/JS only, no backend
   - **WebView + Backend**: HTML/CSS/JS + backend service
   - **CUI Terminal**: Full-screen terminal running scripts (new in v4.5.0)
5. If selecting "WebView + Backend", fill in the **backend startup command** in the wizard (default `sh scripts/start.sh`); the backend runtime environment is globally configured in "Backend Runtime Settings" on the "Manage" page (built-in Debian container / real Termux)
6. Complete configuration according to the wizard

### 1.2 Configure Plugin Information

The wizard "Basic Information" page can configure the following fields (all correspond to fields in `plugin.json`):

| Field | Description | Example | Required |
|------|-------------|---------|----------|
| Plugin ID | Unique identifier, reverse domain name format | com.example.myplugin | Yes |
| Plugin Name | Display name in the list | My Plugin | Yes |
| Author | Developer name | John Doe | No |
| Description | Plugin functionality description | This is a sample plugin | No |
| Plugin Notice | Notice shown on first open (notice) | Welcome! | No |
| Version Number | Numeric version, for version comparison | 1 | Yes |
| Version Name | Display version number | 1.0.0 | Yes |
| Main Class Name | Full path of the entry class (native plugin) | com.example.MainPlugin | Yes |
| Entry File | Web plugin entry (Web plugin) | web/index.html | Yes |
| Permissions | Removed; the field only remains for old plugins | — | No |
| Minimum Host Version | Minimum host version number | 1 | No |
| Category | Plugin category name | Tools | No |
| Update URL | Plugin update check URL | https://.../plugin.json | No |
| Backend Startup Command | Web+backend plugin startup command (executed with `sh -lc`) | sh scripts/start.sh | Web+Backend Yes |
| Backend Timeout | Backend ready wait timeout (seconds) | 30 | No |
| Health Check Path | Backend ready detection endpoint | /health | No |
| Receive External Content | Whether to appear in system share / "Open with other apps" selection (openWith) | Off | No |
| Receiver Name | openWith relay page display name (empty uses plugin name) | Writing Assistant | No |
| MIME Types | File types supported by openWith (comma-separated) | text/*,application/pdf | No |
| Receive Types | openWith accepts text / links / files | All | No |

> Icon, plugin code, and resource files are configured in subsequent wizard steps. The `signature` field was removed in 6.2.0 (from 7.1.0 the install identity comes from the TPK JAR v1 signature); do not write it.
>
> Since v5.5.0, wizard fields are streamlined: no longer provides "Max Memory / Max CPU Time / Max Concurrent Tasks (resource limits), Dependencies, API Level, Backend Keep-Alive" input fields (these fields are not written to wizard-generated plugin.json; `backendMaxRetries`/`backendLogLevel`/`backendEnv` are reserved fields, see 12.3.3). "Plugin Notice (notice)" is retained.

### 1.3 Write Code

Based on the selected plugin type, write the corresponding code. See each section below for details.

### 1.4 Compile and Package

**Native Plugins (Current Status)**
- In-app compilation is unavailable: the wizard reports an error and deletes stale output, **no TPK is produced**
- For native plugins, compile a real `plugin.dex` on PC and package it manually as described in 12.1, Method 2

**Web Plugins (Recommended)**
- No compilation needed: changes to HTML/CSS/JS take effect immediately
- The wizard automatically generates blank template files

**Web Plugins with Backend**
- The wizard generates `scripts/start.sh` (startup command) and `scripts/backend/server.py` (backend service, built-in http.server)
- No additional compilation needed
- Since v5.2.0, the packager **recursively packages the entire project directory**: `web/`, `scripts/`, `scripts/backend/server.py`, `start.sh`, and any resources are all included in the TPK, no need to manually place backend files

### 1.5 Import and Run

1. Click "**Manage**" > "**Plugin Management**" at the bottom
2. Click "**Import**" and select the generated TPK file
3. Wait for the import to complete
4. Click the plugin to run on the "**Tools**" page

---

## II. Plugin Types

### 2.1 Comparison Table

| Feature | Native Plugin | Pure Web Plugin | Web + Backend Plugin | CUI Terminal Plugin |
|---------|---------------|-----------------|---------------------|---------------------|
| Development Language | Kotlin/Java | HTML/CSS/JS | HTML/CSS/JS + Startup Command (e.g., Python) | Python/Shell Scripts |
| UI Development Method | Code dynamic creation | HTML layout | HTML layout | Full-screen terminal |
| Development Efficiency | Medium | High | High | High |
| Runtime Performance | High | Medium | Medium | High |
| Hot Update | Requires recompilation | No compilation needed | No compilation needed | No compilation needed |
| Backend Support | None | None | Unified startup command mode (`backendStartCommand`), runtime environment globally configured | Optional (see 6.6) |
| Data Persistence | PluginContext | UINPlugin API | UINPlugin API | Handled within scripts |
| Learning Curve | Requires Android knowledge | Frontend knowledge only | Frontend + Backend knowledge | Script knowledge only |
| Compilation Method | Requires compilation | No compilation needed | No compilation needed | No compilation needed |
| Suitable Scenarios | Need to access system APIs | Quick prototyping / existing Web projects | Need backend computation | Command-line tools / scripts |

### 2.2 How to Choose

| Scenario | Recommended Type |
|----------|-----------------|
| Need to access Android system APIs | Native plugin |
| Quick prototyping | Web plugin |
| Existing Web project | Web plugin |
| Need backend computation or data processing | Web + Backend plugin |
| Need persistent data storage | Web plugin (using setStorage) |
| Need to call Linux commands | Web + Python/Node.js |
| Command-line tools / script automation / interactive REPL | CUI terminal plugin |

---

## III. Native Plugin Development

### 3.1 Basic Structure

From 7.1.0 the native plugin UI uses the host `UinViews`. Colors, corner radii, text sizes and spacing all come from `UinTheme`, so dark mode and theme changes follow automatically. Do not hard-code colors or wrap system widgets such as `new Button(context)` in their default styling.

```kotlin
package com.example

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.UIN.Tool.plugin.PluginInterface
import com.UIN.Tool.plugin.UinTheme
import com.UIN.Tool.plugin.UinViews

class MainPlugin : PluginInterface {

    private var rootView: View? = null
    private var clickCount = 0

    override fun onCreateView(
        context: Context,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val page = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(UinTheme.getColorBackground(context))
            setPadding(
                UinTheme.dp(context, 16f),
                UinTheme.dp(context, 16f),
                UinTheme.dp(context, 16f),
                UinTheme.dp(context, 24f)
            )
        }

        val card = UinViews.card(context, "Sample Plugin", "All controls come from the host")
        val counter = UinViews.text(
            context,
            "Clicks: 0",
            UinTheme.getColorTextSecondary(context),
            UinTheme.getTextBodySize(context).toFloat()
        )
        val button = UinViews.button(context, "Tap me", UinViews.BUTTON_PRIMARY)
        button.setOnClickListener {
            clickCount++
            counter.text = "Clicks: $clickCount"
        }

        card.addView(counter)
        card.addView(button)
        page.addView(card)
        rootView = page
        return page
    }

    override fun onResume() { }
    override fun onPause() { }
    override fun onDestroy() { rootView = null }
    override fun onBackPressed(): Boolean = false
    override fun onSaveInstanceState(): Bundle? = null
}
```

> `PluginContext` is also the receipt entry point: call `(context as PluginContext).finish(Bundle().apply { putBoolean("refresh", true) })` when work is done, and the host refreshes lists and focuses files as needed.

### 3.2 Host Controls (UinViews)

| Method | Returns | Description |
|--------|---------|-------------|
| `text(context, value, color, sizePx)` | TextView | Plain text with theme colors and sizes |
| `card(context, title, subtitle)` | LinearLayout | Card container with a theme-colored bar beside the title |
| `button(context, label, role)` | Button | Unified button; role is `BUTTON_PRIMARY` / `BUTTON_OUTLINE` / `BUTTON_TEXT` / `BUTTON_DESTRUCTIVE` |
| `input(context, hint, password)` | EditText | Input field with a themed focus border |
| `checkbox(context, label)` | CheckBox | Checkbox |
| `toggle(context, label)` | Switch | Toggle switch |
| `slider(context, max, value)` | SeekBar | Slider |
| `progress(context, max, value)` | ProgressBar | Horizontal progress bar |
| `dropdown(context, items, selectedIndex, onSelected)` | LinearLayout | Dropdown drawn with PopupWindow; use `UinViews.OnItemSelected` for `onSelected` |
| `segmented(context, options, selectedIndex, onSelected)` | LinearLayout | Segmented control; use `UinViews.OnSegmentSelected` for `onSelected` |
| `divider(context)` | View | 1dp divider |
| `chip(context, label, color)` | TextView | Small label or badge |
| `listItem(context, avatar, title, subtitle, trailing, onClick)` | View | List row with a tappable full width |
| `shape(fill, radius)` / `shapeWithStroke(fill, stroke, radius, width)` | GradientDrawable | Unified rounded background and border |
| `ripple(color, content)` / `alpha(color, factor)` / `dp(context, value)` | GradientDrawable / Int / Int | Ripple background, color alpha, dp-to-px utility methods |

> Read colors from `UinTheme`: `getColorPrimary`, `getColorTextPrimary`, `getColorSurface`, `getColorDivider` and so on; use `UinTheme.dp(context, x)` for sizes. `Spinner` is no longer exported, so use `dropdown` instead.> Read colors from `UinTheme`: `getColorPrimary`, `getColorTextPrimary`, `getColorSurface`, `getColorDivider` and so on; use `UinTheme.dp(context, x)` for sizes. `Spinner` is no longer exported, so use `dropdown` instead.

### 3.3 Layout Examples

```kotlin
val card = UinViews.card(context, "Settings", null)

card.addView(UinViews.text(
    context, "Mode", UinTheme.getColorTextSecondary(context),
    UinTheme.getTextCaptionSize(context).toFloat()
))
card.addView(UinViews.segmented(
    context,
    arrayOf("Simple", "Full"),
    0
) { index -> /* switch mode */ })

card.addView(UinViews.divider(context))
card.addView(UinViews.input(context, "Enter a name", false))
card.addView(UinViews.checkbox(context, "Remember this choice"))

card.addView(UinViews.button(context, "Save", UinViews.BUTTON_PRIMARY).apply {
    setOnClickListener {
        // read the input and checkbox state
    }
})

page.addView(card)
```

### 3.4 Accessing Plugin Resources

The `context` parameter in `onCreateView` is actually `PluginContext` (inherits from `ContextWrapper`), which can be directly cast to access the plugin directory, plugin resources, and data:

```kotlin
// Get plugin directory (absolute path of plugin installation directory, do not use context.filesDir)
val pctx = context as PluginContext
val pluginDir = pctx.getPluginDir()                 // /storage/emulated/0/UIN_Tool/plugins/{pluginId}
val pluginDataDir = pctx.getPluginDataDir()         // .../data/ (file sandbox, auto-created)
val pluginCacheDir = pctx.getPluginCacheDir()       // .../cache/ (auto-created)

// Read files in plugin installation directory
val configFile = File(pctx.getPluginFilePath("config.json"))
if (configFile.exists()) {
    val content = configFile.readText()
}

// Read images (icon.png is in the plugin installation directory)
val iconFile = File(pctx.getPluginFilePath("icon.png"))
if (iconFile.exists()) {
    val bitmap = BitmapFactory.decodeFile(iconFile.absolutePath)
    imageView.setImageBitmap(bitmap)
}

// Plugin resources (res/ and installation directory mounted via AssetManager, directly accessible)
val res = pctx.resources               // Redirected to plugin resources
val assets = pctx.assets                // Contains plugin directory + plugin res/
```

> ⚠️ `PluginContext` overrides `getDataDir()`/`getCacheDir()` (deprecated aliases returning plugin data/ and cache/), and also overrides `getAssets()`/`getResources()` (redirected to plugin directory). It does **not** override `getFilesDir()` — returns the host app's internal files directory, **not** the plugin directory. Do not use it to locate plugin files.

**Launch the host code editor (new in v6.2.0)**

Native plugins can open the host's built-in code editor directly (`PluginEditorApi` — static methods, usable from any Context, including `PluginContext`):

```kotlin
import com.UIN.Tool.plugin.PluginEditorApi

// Open a single file (unknown/missing extensions are opened as plain text)
PluginEditorApi.openEditor(context, "/storage/emulated/0/notes/a.txt")

// Open a directory (browse mode: project tree + first text file opened automatically)
PluginEditorApi.openEditor(context, "/storage/emulated/0/myproject")

// Open a file together with its project tree (switch files from the left side)
PluginEditorApi.openFile(context, "/sdcard/myproject/a.md", "/sdcard/myproject")

// Browse a project directory only (same as openEditor(dir))
PluginEditorApi.openProject(context, "/sdcard/myproject")
```

Returns `Boolean` (false = empty argument or launch failure). Web plugins use the same capability: `UINPlugin.callHost('openEditor', JSON.stringify({path: "…", project_dir: "…"}))` (`path` pointing to a directory opens browse mode; `project_dir` is optional and attaches a project tree when `path` is a file).
> ⚠️ The **relative-path** root of `writeFile`/`readFile` is the plugin **data directory** (`data/` under the plugin dir), NOT the top of `getPluginDir()` — to open a file you wrote yourself, build the real on-disk path with `UINPlugin.getPluginDataDir()` (Web) or `pctx.getPluginDataDir()` (native); otherwise the host looks at the plugin root and cannot find the file (editor shows the "no file open" empty state). Absolute paths may point to files under shared storage; a single `readFile`/`readFileBytes` call reads at most 20 MB.

### 3.5 Plugin Data Storage API

The `context` received in `onCreateView` is already `PluginContext`, no need to construct it yourself; the following APIs are all based on this instance:

```kotlin
// Get PluginContext (in onCreateView, use the passed context directly)
val pctx = context as PluginContext

// ============ KV Storage (SharedPreferences: plugin_data_{pluginId}) ============
pctx.putString("username", "JohnDoe")
val username = pctx.getString("username", "Guest")

pctx.putInt("score", 100)
val score = pctx.getInt("score", 0)

pctx.putLong("longKey", 123456789L)          // Long integer
val longVal = pctx.getLong("longKey", 0L)

pctx.putBoolean("isLoggedIn", true)
val isLoggedIn = pctx.getBoolean("isLoggedIn", false)

pctx.putFloat("floatKey", 3.14f)             // Float
val floatVal = pctx.getFloat("floatKey", 0f)

val json = JSONObject().apply {
    put("theme", "dark")
    put("fontSize", 14)
}
pctx.putJSON("config", json)
val config = pctx.getJSON("config")

pctx.remove("temp_data")                      // Delete key
val exists = pctx.contains("username")        // Check key
val keys = pctx.getAllKeys()                  // All keys
val entries = pctx.getAllEntries()            // All key-value pairs
pctx.clearAll()                               // Clear all KV

// ============ File Storage (relative-path root = plugin data/) ============
pctx.writeFile("notes.txt", "Hello World")    // Write text (auto-checks disk space)
val content = pctx.readFile("notes.txt")      // Read text, returns null if not exists
pctx.writeFileBytes("bin.dat", byteArrayOf(1, 2, 3))  // Write bytes
val bytes = pctx.readFileBytes("bin.dat")     // Read bytes

pctx.deletePluginFile("notes.txt")            // Delete file
val files = pctx.listPluginFiles()            // List file names under data/
val fileExists = pctx.fileExists("notes.txt")
val size = pctx.getPluginFileSize("notes.txt")

// ============ Cache Management ============
pctx.clearPluginCache()                       // Delete and recreate cache/

// ============ Full Data Cleanup ============
pctx.deleteAllPluginData()                    // Clear KV + delete data/ + cache/

// ============ Data Statistics ============
val stats = pctx.getStorageStats()
println("KV count: ${stats.kvCount}")
println("File count: ${stats.fileCount}")
println("Total size: ${stats.totalFileSize}")
println("Cache size: ${stats.cacheSize}")

// ============ Data Version Management ============
pctx.setDataVersion(2)                        // Write version number
val dataVersion = pctx.getDataVersion()       // Read (default 0)
pctx.markDataMigrated()                       // Mark as migrated
val migrated = pctx.isDataMigrated()

// ============ Permission State (deprecated) ============
// Since 7.1.0 the declarative plugin permission system is gone; these interfaces
// only remain for binary compatibility and have no effect.
val state = pctx.getPermissionState()         // Returns the old compatibility value; no longer used
pctx.setPermissionState(1)                    // Writes the compatibility value only
pctx.shouldShowPermissionDialog()             // The result no longer drives any dialog
pctx.getPermissionStateDescription()          // Compatibility description
pctx.clearPermissionState()                   // Clears the compatibility value
```

---

## IV. Web Plugin Development (Without Backend)

### 4.1 Directory Structure

```
your-plugin/
├── plugin.json          # Plugin configuration file (required)
├── icon.png             # Plugin icon (recommended 128x128)
└── web/                 # Web resource directory (required)
    ├── index.html       # Main page (required)
    ├── style.css        # Style file (optional)
    └── script.js        # JavaScript file (optional)
```

### 4.2 plugin.json Configuration

```json
{
    "pluginId": "com.example.webplugin",
    "version": 1,
    "versionName": "1.0.0",
    "minHostVersion": 1,
    "name": "Web Plugin Example",
    "author": "Developer Name",
    "description": "This is a Web plugin example",
    "notice": "Welcome to the Web plugin!",
    "icon": "icon.png",
    "mainClass": "",
    "apiLevel": 21,
    "uiType": "web",
    "entry": "web/index.html"
}
```

### 4.3 HTML Template Example

```html
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>My Web Plugin</title>
    <link rel="stylesheet" href="style.css">
</head>
<body>
    <div class="container">
        <h1>My Plugin</h1>
        <button onclick="showToast()">Show Toast</button>
        <button onclick="closePlugin()">Close Plugin</button>
        <button onclick="saveData()">Save Data</button>
        <button onclick="loadData()">Load Data</button>
    </div>
    <script src="script.js"></script>
</body>
</html>
```

### 4.4 JavaScript Example

```javascript
// ============ Basic Features ============
function showToast() {
    UINPlugin.callHost('toast', 'Hello from WebView!');
}

function closePlugin() {
    UINPlugin.callHost('finish', '');
}

// ============ Storage API ============
function saveData() {
    UINPlugin.setStorage('username', 'JohnDoe');
    UINPlugin.setStorageInt('score', 100);
    UINPlugin.setStorageJSON('config', JSON.stringify({theme: 'dark'}));
    UINPlugin.callHost('toast', 'Data saved');
}

function loadData() {
    const name = UINPlugin.getStorage('username');
    const score = UINPlugin.getStorageInt('score', 0);
    const config = JSON.parse(UINPlugin.getStorageJSON('config'));
    UINPlugin.callHost('toast', `User: ${name}, Score: ${score}`);
}

// ============ File Operations ============
function saveFile() {
    UINPlugin.writeFile('notes.txt', 'Hello World');
    UINPlugin.callHost('toast', 'File saved');
}

function readFile() {
    const content = UINPlugin.readFile('notes.txt');
    UINPlugin.callHost('toast', 'Content: ' + content);
}

// ============ Batch Operations ============
function batchSave() {
    const data = {
        key1: 'value1',
        key2: 'value2',
        key3: 'value3'
    };
    UINPlugin.setStorageBatch(JSON.stringify(data));
}

function batchLoad() {
    const keys = JSON.stringify(['key1', 'key2', 'key3']);
    const result = JSON.parse(UINPlugin.getStorageBatch(keys));
    console.log('Batch read:', result);
}

// ============ Storage Statistics ============
function getStats() {
    const stats = JSON.parse(UINPlugin.getStorageStats());
    UINPlugin.callHost('toast', `KV: ${stats.kvCount}, Files: ${stats.fileCount}`);
}

// ============ Lifecycle ============
document.addEventListener('DOMContentLoaded', () => {
    console.log('Web plugin loaded');
});

window.addEventListener('resume', () => { console.log('Plugin resumed'); });
window.addEventListener('pause', () => { console.log('Plugin paused'); });
window.addEventListener('destroy', () => { console.log('Plugin destroyed'); });
```

### 4.5 Host Theme Sync (CSS Variables `--uin-*`)

When the plugin page **finishes loading**, the host injects a `<style id="uin-theme-style">` exposing the current theme colors as CSS variables on `:root`, so the plugin page can follow the app theme with `var(--uin-*)` (reloading the page refreshes them after a light/dark switch):

| Variable | Meaning |
|---|---|
| `--uin-primary` / `--uin-primary-dark` / `--uin-primary-light` / `--uin-accent` | Primary palette and accent |
| `--uin-success` / `--uin-warning` / `--uin-error` / `--uin-info` | Semantic colors |
| `--uin-text-primary` / `--uin-text-secondary` / `--uin-text-hint` | Text colors |
| `--uin-background` / `--uin-surface` / `--uin-surface-variant` / `--uin-divider` | Background, surface, divider |
| `--uin-glass-background` / `--uin-disabled` | Glass background, disabled color |
| `--uin-button-radius` / `--uin-card-radius` / `--uin-input-radius` | Corner radii (px, from the shape configuration) |

```css
/* Example: button follows the host theme */
.btn {
    background: var(--uin-primary);
    color: var(--uin-background);
    border-radius: var(--uin-button-radius);
}
```

---

## V. Web Plugin Development (With Backend)

### 5.1 Overview

Web plugins can start Termux backend services, providing computation, data processing, system command execution, and other capabilities. Since v5.1.0, the backend runtime architecture has been refactored to a **unified "startup command" mode**:

· All backend plugins use `backend: "other"` + `backendStartCommand` as the single path, no longer differentiated by language interpreter (python/node/php/...)
· The runtime environment is **globally configured** by the user within the software (built-in Debian container / real Termux), plugins do not need to worry about it
· The host executes `sh -lc "<startup command>"` and injects `$PORT`, `$PLUGIN_ID`, `$PLUGIN_DIR`, `$WORK_DIR` and other environment variables
· Legacy backends (`backend: "python"` etc.) are automatically migrated to startup command mode on loading, no changes needed for published plugins

### 5.2 Backend Runtime Settings (Global)

Click "**Backend Runtime Settings**" on the "Manage" page to enter the standalone settings page, which can **globally configure the runtime environment for all backend plugins**, persisted in `uin_backend_prefs`, taking effect for all Web + Backend / CUI plugins.

> ⚠️ Since v5.2.0, "Backend Runtime Settings" has been changed from a popup to a **standalone page** (`BackendSettingsActivity`), only exists on the management page; the development page no longer provides an entry point.

#### 5.2.1 Backend Implementation

| Setting | Options | Description |
|---------|---------|-------------|
| **Backend Implementation** | **Built-in Debian container** (default) | Uses the app's **built-in Debian/proot container** (no need to install anything), forces **Proot shared Debian container** (fixed container name `debian`) to run the plugin backend, achieving environment isolation |
| | **Real Termux** | Calls the externally installed **Termux** (`com.termux`) `RUN_COMMAND` service to run the plugin backend, suitable for scenarios needing native Termux ecosystem (pip/npm/apk, etc.) |

- **Built-in Debian container**: No network needed for first installation; Debian rootfs is restored offline from app assets (one-time decompression); first installation time does not involve network
- **Real Termux**: Requires Termux to be installed on the device and initialization completed once (see 5.2.4 initialization command), otherwise a guide will pop up if startup fails

#### 5.2.2 Backend Environment (Real Termux Only)

| Setting | Options | Description |
|---------|---------|-------------|
| **Backend Environment** | **Termux Native** | Run startup command directly in Termux native environment |
| | **Proot Container** | Run in a Proot container (e.g., `debian`, `ubuntu`, etc.), container name configurable, must be installed first in Termux using `proot-distro install <containerName>` |

- Selecting Proot container requires filling in **container name** (default `debian`); use `proot-distro list` to view installed containers
- Built-in Debian container **forces** Proot Debian container, this setting is not applicable

#### 5.2.3 Idle Auto Reclamation

| Setting | Options | Description |
|---------|---------|-------------|
| **Idle Reclamation Timeout** | 3 / 5 / 10 / 15 minutes (default 5) / Unlimited | Backend automatically stops after being idle for this duration to save resources; active requests refresh the timer; supports custom arbitrary minute values; selecting "Unlimited" means never automatically reclaimed |

- When stopping, the host first calls the agreed HTTP `/stop` endpoint for graceful shutdown (recommended to implement in the startup script, see 5.6)
- **Built-in Debian container**: Additionally terminates by process group `SIGKILL`
- **Real Termux**: Idle reclamation is managed uniformly by the shared supervisor (see 5.2.5), with independent timeout recursive process tree killing per plugin based on `idle/<key>.start` startup timestamps, **does not depend on the plugin implementing `/stop`**; the host only does port detection and state cleanup

#### 5.2.4 Real Termux Initialization Command

When selecting Real Termux, the settings page displays an "**Initialization Command**" card at the bottom; click the copy icon in the upper right corner to copy with one click (command is uniformly generated by `BackendConfig.buildRealTermuxSetupCode()`, sharing the same implementation as the plugin runtime guide prompt):

```sh
mkdir -p ~/.termux; grep -q '^allow-external-apps=true' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps=true' >> ~/.termux/termux.properties; termux-setup-storage; termux-reload-settings 2>/dev/null || true
# Appended only when the runtime is Real Termux + Proot container:
proot-distro install <container>
```

This command completes the following in order:
1. Writes `allow-external-apps=true` in `~/.termux/termux.properties` (allows external apps to launch Termux via `RUN_COMMAND`)
2. Executes `termux-setup-storage` to authorize storage access
3. `termux-reload-settings` reloads configuration
4. (Proot only) run `proot-distro install <container>` to install the container

> If startup fails, the host will automatically detect missing items and provide corresponding guidance (`allow-external-apps`, `termux-setup-storage`, `proot-distro install`, `RUN_COMMAND` permission).

#### 5.2.5 Real Termux Shared Supervisor

Real Termux (proot or native mode) uses a **single resident shared supervisor**: the container/session is only initialized once, and all plugin backends run as supervisor child processes. Subsequent plugin startup saves proot initialization overhead (cold startup about 5s). Built-in Debian container (about 2s) remains unchanged (each plugin has its own proot).

- Communication protocol (control directory `<plugins_root>/.uin/`): `cmd/<key>.cmd` (startup command), `pid/<key>` (backend PID), `stop/<key>` (stop request), `rc/<key>.rc` (exit code / stop reason), `done/` (archive of handled commands), `idle/<key>` (idle minutes), `idle/<key>.start` (startup timestamp), `alive` (supervisor alive marker), `host_alive` (host heartbeat, touch every 30s, supervisor auto-exits on 300s timeout), `shutdown` (exit marker), `keep_alive` (background keep-alive marker)
- proot startup: `proot-distro login <container> --bind '<plugins_root>:/plugins' --bind '/storage/emulated/0:/storage/emulated/0' -- sh -lc 'sh /plugins/.uin/supervisor.sh /plugins'`
- Native startup: `sh '<plugins_root>/.uin/supervisor.sh' '<plugins_root>'`
- Idle reclamation: supervisor independently times out and recursively kills process trees per plugin based on `idle/<key>.start` startup timestamps; `kill -0 $pid` detects process liveness
- Supervisor stays resident during host lifetime; host writes `shutdown` marker on exit, supervisor auto-exits
- Software preheats supervisor (`prewarm`) in the background on startup, also triggered when saving backend settings
- Backend settings page adds "Shared Scheduler" status card (RUN_COMMAND permission + supervisor alive status)
- **Background Keep-Alive** (optional): When enabled, supervisor no longer exits when host process is killed, combined with battery optimization exemption + notification bar + Shizuku/Dhizuku permissions to maintain background survival

#### 5.2.6 How the Runtime Environment is Used

After a plugin is opened, the host selects the execution path based on global settings:

- **Built-in Debian container**: `proot -L --kill-on-exit --sysvipc --change-id=0:0 -r <rootfs> -b /dev -b /proc -b /sys -b <pluginDir>:/plugins/<id> -- sh -lc "<startup command>"`, plugin directory is bind-mounted **read-write** into the container
- **Real Termux + Termux Native**: `/bin/bash -lc "<startup command>"` (working directory = plugin directory)
- **Real Termux + Proot Container**: executed by the shared supervisor inside the container; the container starts with `proot-distro login <containerName> --bind <pluginsRoot>:/plugins --bind /storage/emulated/0:/storage/emulated/0 -- sh -lc "sh /plugins/.uin/supervisor.sh /plugins"`, and each backend command runs with `/plugins/<id>` as its working directory

All three paths inject `$PORT`, `$PLUGIN_ID`, `$PLUGIN_DIR`, `$WORK_DIR` environment variables via `sh -lc`, plugins do not need to be aware of the runtime environment.

### 5.3 Startup Command and Backend Files

Backend plugins generated by the wizard contain the following files:

```
your-plugin/
├── plugin.json
├── icon.png
├── web/
│   └── index.html          # Frontend page (scripts already inlined, no longer generates script.js)
└── scripts/
    ├── start.sh            # Startup command entry (host executes with sh -lc)
    └── backend/
        └── server.py       # Backend service example (reads $PORT, contains /health, /stop endpoints)
```

`scripts/start.sh` template (rendered by `backend/start.sh.tmpl`):

```sh
#!/usr/bin/env sh
# <plugin name> backend startup script
# Executed by UIN Tool with sh -lc: dependency check + start backend
# Host has injected environment variables: PORT (dynamic port), PLUGIN_ID, PLUGIN_DIR, WORK_DIR
set -e
cd "$(dirname "$0")"
# ---- Dependency detection: dynamically find interpreter, environment-agnostic (uses apt) ----
if ! command -v python3 >/dev/null 2>&1; then
    echo "[start.sh] python3 not found, installing..."
    apt install -y python3 || {
        # The failure reason must go to stderr so the host can collect "why it did not start"
        echo "[start.sh] failed to install python3, exit" >&2
        exit 1
    }
fi
echo "[start.sh] starting backend on 127.0.0.1:${PORT:-8000}"
exec python3 backend/server.py
```

`scripts/backend/server.py` template (rendered by `backend/server.py.tmpl`, built-in `http.server`, no third-party dependencies):

```python
#!/usr/bin/env python3
import json, os, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8000"))
PLUGIN_ID = os.environ.get("PLUGIN_ID", "")
# Stop token injected by the host; empty keeps backward compatibility
UIN_TOKEN = os.environ.get("UIN_TOKEN", "")

class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/health":
            return self._json({"status": "ok", "plugin": PLUGIN_ID})
        if self.path == "/stop":
            return self._stop()
        return self._json({"path": self.path, "method": "GET"})
    def do_POST(self):
        if self.path == "/stop":
            return self._stop()
        length = int(self.headers.get("Content-Length", 0) or 0)
        body = self.rfile.read(length).decode("utf-8", "ignore") if length else ""
        return self._json({"path": self.path, "method": "POST", "body": body})
    def _authorized(self):
        if not UIN_TOKEN:
            return True
        return self.headers.get("X-UIN-Token", "") == UIN_TOKEN
    def _stop(self):
        if not self._authorized():
            return self._json({"status": "forbidden", "error": "bad_token"}, code=403)
        self._json({"status": "stopping"})
        threading.Thread(target=self.server.shutdown, daemon=True).start()
    def _json(self, data, code=200):
        payload = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)
    def log_message(self, *args):
        pass

if __name__ == "__main__":
    print(f"[server.py] listening on 127.0.0.1:{PORT}")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
```

### 5.4 plugin.json Configuration

```json
{
    "pluginId": "com.example.pythonbackend",
    "version": 1,
    "versionName": "1.0.0",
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

| Field | Description |
|-------|-------------|
| `backend` | Fixed as `"other"` |
| `backendStartCommand` | **Startup command**: host executes with `sh -lc` in the plugin directory; defaults to `sh scripts/start.sh` if empty |
| `backendStartEntry` | Relative path of the startup script within the plugin directory (default `scripts/start.sh`) |
| `backendAutoStart` | Whether to automatically start the backend when opening the plugin |
| `backendTimeout` | Ready wait timeout (seconds) |
| `backendHealthCheck` | Health check endpoint path (must have leading `/`, default `/health`) |

> Legacy fields `backendPort`, `backendEntry`, `backendBinary`, `backendPreCommand`, etc. are no longer used by the new workflow; `migrateLegacyBackend()` automatically converts them to `backendStartCommand` when the plugin is loaded (completed in memory, not written back to the plugin file).

**Binary backends**: plugin directories live on shared storage, which is usually mounted `noexec`, so a startup script cannot `exec` a binary from the plugin directory (it fails with `Permission denied`). Copy the binary to an executable location such as `$TMPDIR`, `/tmp` or `$HOME` first. The backend must run both in the built-in proot (Debian / glibc) and in real Termux (bionic), so ship a **statically linked Linux aarch64 executable**; Android NDK bionic dynamic binaries lack `/system/bin/linker64` inside the Debian container.

### 5.5 Frontend-Backend Communication

The frontend uniformly calls through `UINPlugin.callBackendApi` proxy, the host sends HTTP requests to `http://127.0.0.1:<dynamicPort>/<path>`, the frontend does not need to worry about the actual port:

**Callback Mechanism (Must Read)**

The fourth parameter `callbackId` of `callBackendApi(path, method, body, callbackId)` is a **string** (not a callback function). The correct usage is to first register the callback function to `window.UINPluginCallbacks[callbackId]`; the host returns with a **JSON string** (like `{"success": true, "data": "..."}`), the JS side needs `JSON.parse` to parse:

```javascript
function callBackend() {
    const callbackId = 'cb_' + Date.now();
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    window.UINPluginCallbacks[callbackId] = function (res) {
        const data = JSON.parse(res);          // {success: bool, data: string}
        console.log('Backend response:', data);
        if (data.success) {
            // data.data is the backend response body string, may need JSON.parse again
        } else {
            console.error('Backend error:', data.data);
        }
        delete window.UINPluginCallbacks[callbackId];   // Clean up after use
    };
    UINPlugin.callBackendApi('/hello', 'GET', '', callbackId);
}
```

- `method`: `GET` / `POST` / `PUT` / `DELETE` (other values treated as GET)
- `body`: Request body for POST/PUT, host sends as `application/json`, pass `''` which becomes `'{}'`
- When backend is not ready, directly calls back `{"success": false, "data": "Backend not ready"}`
- When backend is ready, the host calls `window._onBackendReady(port)`; status can also be queried with `UINPlugin.getBackendStatus()` (returns `running:{port}` / `starting` / `unknown`)

> ℹ️ The example page generated by `simple_index.html.tmpl` includes the above call (`callBackend()` calls `/hello` and displays the response), scripts are already inlined in `index.html`, no longer generates `web/script.js`. Historical template `web/script.js` still uses `window.UINPluginCallbacks` to register callbacks per this contract.

### 5.6 Backend API Specification

The host communicates with the backend via HTTP; the backend must follow these conventions:

**Health Check**

- Path: Specified by `backendHealthCheck` (default `/health`), must have leading `/`
- Requirement: HTTP 200 response indicates readiness
- Detection method: Host first performs TCP port detection, then sends a **GET** request to the health check endpoint after the port is open

**Request Paths**

- `GET /`: Welcome page / status
- `POST /api/<endpoint>`: Business endpoint, request body is JSON, response is JSON (recommended convention)
- `GET|POST /stop`: Graceful shutdown endpoint called when the host stops the backend (real Termux processes cannot be terminated by the host, can only exit through this endpoint)

**Common Conventions**

- Response headers should include `Access-Control-Allow-Origin: *` (needed for frontend fetch direct connection)
- Listening address must be `127.0.0.1`
- Port is dynamically assigned by the host, injected via `$PORT` (no need to fix the port in the plugin)

**Environment Variable Injection**

| Variable | Description |
|----------|-------------|
| `PORT` | Actual listening port (dynamically assigned by host) |
| `PLUGIN_ID` | Plugin ID |
| `PLUGIN_DIR` | Backend directory: native is the plugin directory, inside proot container is `/plugins/{pluginId}` |
| `WORK_DIR` | Same as `PLUGIN_DIR` (host injects with `WORK_DIR=$baseDir`); built-in process-level default is `/storage/emulated/0/UIN_Tool`, but will be overridden by inline `export` in container/command |
| `PYTHONUNBUFFERED` | `1` (Python output flushes immediately) |
| `UIN_TOKEN` | Stop token; `/stop` requests must carry the `X-UIN-Token` header. Empty when not injected (legacy startup compatibility) |

**Environment Variable Injection Method (By Runtime Environment)**

- **Built-in Debian container (proot)**: Host injects via `ProcessBuilder` process environment (including `PORT`/`PLUGIN_ID`/`PLUGIN_DIR`/`WORK_DIR` and Termux-specific variables), then enters the container with `proot -L --kill-on-exit --sysvipc --change-id=0:0 -r <rootfs> -b /dev -b /proc -b /sys -b <pluginDir>:/plugins/<id> -- sh -lc "..."`; container inherits process environment. Backend actually runs inside the container, `PLUGIN_DIR`/`WORK_DIR` are `/plugins/{pluginId}`.
- **Real Termux Native**: Host launches `com.termux.RUN_COMMAND`, since the intent has **no environment variable channel**, the host inlines environment variables into the `sh -lc` command string (`export PORT=...; export PLUGIN_ID=...; cd <pluginDir> && <startup command>`).
- **Real Termux proot container**: Same as above, inlined into `sh -lc` then the shared supervisor runs the command inside the container (the container binds `<pluginsRoot>:/plugins` and backend commands run under `/plugins/<id>`).

**Runtime Environment Constraints (Real Termux)**

- Needs `allow-external-apps=true` set in real Termux (`.termux/termux.properties`), `termux-setup-storage` executed to grant storage permission, and `com.termux.permission.RUN_COMMAND` granted. Plugins are on shared storage (`/storage/emulated/0/UIN_Tool/plugins/`), Termux needs to be able to read this directory.
- Real Termux processes **cannot be terminated directly by the host across apps**. The host first asks the backend to respond to `/stop`; if it does not, the shared supervisor recursively kills the process tree by PID (`SharedSupervisor.requestStop`). Implementing `/stop` is therefore recommended but no longer the only way to stop a backend (the built-in Debian container also falls back to `SIGKILL` by process group).
- Real Termux backend cold startup is slower (especially proot containers), ready timeout has been relaxed to `max(backendTimeout, 60/120)`, the host will prompt when timeout occurs but **will not automatically kill already-started processes** (built-in container cleans up if the process has already exited).

**Backend Lifecycle**

- Plugin opens → Host auto-starts backend (`backendAutoStart: true`); real Termux managed by shared supervisor (see 5.2.5), first startup takes about 5s to initialize container/session, subsequent plugin startups are immediately available
- Ready detection: first TCP port detection (500ms connection timeout), then **GET** health check after port is open (not HEAD, to avoid 501), 200 response indicates readiness; retries every 200ms until timeout
- Plugin closes → Host calls `GET http://127.0.0.1:<port>/stop` for graceful shutdown (built-in Debian container additionally terminates by process group; real Termux killed recursively by supervisor by PID)
- Idle reclamation: Backend automatically stops after exceeding "idle reclamation timeout" (global setting, default 5 minutes, presets 3/5/10/15 minutes or custom arbitrary minutes; set to "Unlimited" to never auto-reclaim) without being called; WebView direct requests also refresh the timer to prevent premature reclamation. **Real Termux**: Managed by shared supervisor with independent timeout recursive process tree killing per plugin based on `idle/<key>.start` startup timestamps (does not depend on plugin implementing `/stop`); host only does port detection and state cleanup. When "Unlimited" is selected, no idle files are written, backend only stops when actively stopped


## VI. CUI Terminal Plugin Development (New in v4.5.0)

### 6.1 What is a CUI Plugin

**CUI plugins** (`uiType: "cui"`, Command-line User Interface) are plugins whose frontend is presented as a **full-screen terminal**: when the plugin opens, the host no longer renders pages or WebView, but directly launches a real terminal window (based on the built-in Debian container engine) to execute the startup command you configured in the plugin directory.

- Suitable for: command-line tools, script automation, interactive interpreters, service consoles, etc.
- The plugin page only shows a placeholder prompt; the real interface is the full-screen terminal
- The terminal can use the host's built-in bash, python3, and other commands
- The host injects `PLUGIN_ID`, `PLUGIN_DIR` and `WORK_DIR` automatically; when the plugin also declares a backend, the host starts it first and injects the actual port as `PORT`. Exporting the same names in the startup command overrides the defaults

### 6.2 Directory Structure and plugin.json

CUI plugin structure is very simple:

```
plugin.tpk
├── plugin.json        # Required
├── icon.png           # Optional
└── scripts/           # Scripts directory
    └── script.py      # Terminal startup script (example)
```

`plugin.json` key fields:

```json
{
    "pluginId": "com.example.cuitest",
    "version": 1,
    "versionName": "1.0.0",
    "minHostVersion": 1,
    "name": "CUI Terminal Test",
    "author": "UIN Tool",
    "description": "Demonstrates CUI mode",
    "icon": "icon.png",
    "mainClass": "",
    "apiLevel": 21,
    "uiType": "cui",
    "entry": "",
    "backend": "",
    "backendRuntime": "",
    "backendPort": 0,
    "backendEntry": "",
    "backendAutoStart": false,
    "backendKeepAlive": false,
    "backendPreCommand": "python3 scripts/script.py"
}
```

| Field | Description |
|-------|-------------|
| `uiType` | Fixed as `"cui"`, determines the host uses full-screen terminal flow |
| `entry` | CUI plugins have no page entry. You can point it at a shell script such as `scripts/monitor.sh`; when `backendPreCommand` is empty the host runs `sh <entry>` |
| `backendPreCommand` | **Startup command**: executed each time the plugin opens in the plugin directory with `bash -lc "<this command>"`. The host already injects `PLUGIN_ID` / `PLUGIN_DIR` / `WORK_DIR` and, when a backend exists, `PORT`; put only the command you actually want to run here |
| `backend` | Optional. Fill `""` for pure terminal; can also be combined with backend fields to simultaneously start an HTTP backend |
| `backendRuntime` | Reserved field; the host does not consume it. The actual runtime is chosen by the global settings in Manage > Backend Runtime Settings |

### 6.3 Create CUI Plugin (Wizard)

1. "Dev" > "Create Plugin" > Select "**CUI Terminal (Command-Line Interface)**"
2. Wizard has 4 steps: Basic Info > Plugin Icon > **Edit Terminal Script** > Generate Project Files
3. In the "Edit Terminal Script" step, you can click "Open Code Editor" to modify `scripts/script.py`
4. Basic Info step provides "**Startup Command**" input box:
   - Label: Startup Command (executed in terminal when plugin opens)
   - Default: `python3 scripts/script.py`
   - Empty defaults to `python3 scripts/script.py`
   - The host injects `PLUGIN_ID` / `PLUGIN_DIR` / `WORK_DIR` automatically; export them yourself in the command if you need different values

The wizard auto-generates a `scripts/script.py` example script (with `code.interact()` interactive interpreter):

```python
#!/usr/bin/env python3
# -*- coding: utf-8 -*-
# CUI plugin terminal example script, runs in terminal after plugin opens.
import os

print("=" * 48)
print(" CUI Plugin Terminal Started")
print("=" * 48)
print("Plugin ID : " + os.environ.get("PLUGIN_ID", "?"))
print("Plugin Dir: " + os.getcwd())
print("-" * 48)
print("Type exit or Ctrl-D to end session.")

import code
code.interact(banner="", local=locals())
```

### 6.4 Terminal Script Development

Scripts run with the plugin directory (`<PLUGIN_DIR>/<pluginId>`) as the working directory; information can be obtained via environment variables:

| Environment Variable | Description | How to Obtain |
|----------------------|-------------|---------------|
| `PLUGIN_ID` | Plugin ID | Injected by the host; can be overridden in the startup command |
| `PLUGIN_DIR` | Plugin directory | Injected by the host; can be overridden in the startup command |
| `PORT` | Actual backend port | Injected when the plugin declares a backend; absent for pure CUI |
| `PWD` | Current directory | Terminal defaults to plugin directory |

> The host injects `PLUGIN_ID` / `PLUGIN_DIR` / `WORK_DIR` before running `backendPreCommand`, plus `PORT` when a backend exists. Exporting them again in the startup command overrides the host values, so old plugins keep working unchanged.

Python example (with interactive REPL):

```python
#!/usr/bin/env python3
import os
import code

pid = os.environ.get("PLUGIN_ID", "?")
pdir = os.environ.get("PLUGIN_DIR", os.getcwd())
print("Plugin ID :", pid)
print("Plugin Dir:", pdir)
print("Type exit or Ctrl-D to end.")
code.interact(banner="", local=locals())
```

Shell example (run commands then exit):

```bash
# backendPreCommand example (the host already injected PLUGIN_ID / PLUGIN_DIR):
# bash scripts/run.sh
echo "Plugin Dir: $PLUGIN_DIR"
ls -la
python3 scripts/tool.py
```

The session stays in the terminal page after the script ends and closes when Enter is pressed (if the script does not end, the terminal remains open).

### 6.5 Runtime Flow and Lifecycle

1. User opens CUI plugin → `PluginHostActivity` displays placeholder view: "Opening full-screen terminal to execute command..."
2. Host selects execution environment based on global "Backend Runtime Settings": built-in Debian container uses the environment pipeline (once Debian is ready it enters the container); real Termux directly calls `RUN_COMMAND`
3. Starts a **full-screen terminal session** in the plugin directory with `sh -lc "<startup command>"`: the built-in environment launches `SimpleTerminalActivity` (PRoot container), real Termux goes through its `RUN_COMMAND` intent (no longer depends on overlay permission); the command comes from `backendPreCommand`, falls back to `sh <entry>`, and opens an interactive login Shell when both are empty
4. When the plugin also declares a backend (`backend: "other"` + `backendAutoStart`), the host **starts the backend first, obtains the actual port**, then opens the terminal and injects `PORT`; if the backend fails, the terminal still opens and the failure reason is shown
4. Terminal session survives independently of the plugin page: it stays open after the script/Shell exits and closes when Enter is pressed; closing the plugin page **does not** force-kill the terminal (the session is owned by the built-in terminal page itself; `TermuxService` was removed in 6.0.0 and no longer exists in the app)

### 6.6 CUI and Backend/Proot Relationship

- **Pure CUI**: `backend` left empty, only terminal, no HTTP backend
- **CUI + Backend**: `backend: "other"` + `backendStartCommand` + `backendAutoStart: true`; the host starts the backend first, then opens the terminal and injects `PORT`
- **CUI + Proot**: set the global backend runtime to Real Termux + Proot container or the built-in Debian container, and the startup command executes inside that container; suitable for scenarios needing an isolated environment

Note: the CUI `backendPreCommand` / `entry` field is a "startup command executed each time the plugin opens", semantically different from the `backendStartCommand` of a Web plugin backend (host executes in background with `sh -lc`, used to start HTTP service).

Requests made inside the CUI terminal do not pass through the host, so the host cannot refresh the last-activity time of the backend. A CUI plugin with a backend is therefore not recycled by the global idle timeout: stop it manually from Plugin Management after closing the terminal, or let it end when the app process exits.

---

## VII. Plugin Data Persistent Storage

### 7.1 Overview

v4.4.0 adds a complete plugin data persistent storage system; each plugin has an independent storage space, and data is automatically preserved when the plugin is updated.

### 7.2 Data Directory Structure

Plugin installation directory is at `/storage/emulated/0/UIN_Tool/plugins/{pluginId}/`:

```
/storage/emulated/0/UIN_Tool/plugins/
└── {pluginId}/
    ├── plugin.json          # Plugin configuration
    ├── plugin.dex           # Native plugin DEX
    ├── web/                 # Web plugin files
    │   ├── index.html
    │   ├── style.css
    │   └── script.js
    ├── data/                # Plugin file data directory (relative-path root, auto-created)
    │   ├── config.json
    │   ├── settings.txt
    │   └── images/
    └── cache/               # Plugin cache directory (auto-created)
        └── temp_*.dat
```

> **KV data is not in the plugin directory**: KV storage (`setStorage`/`putString`, etc.) is stored in the host app's private `SharedPreferences`, file name `plugin_data_{pluginId}` (cleared with the host on app uninstall). The `data/` directory only stores file-type data; the two are independent.
>
> When upgrading/reinstalling a plugin, the host first backs up `data/` to a temporary directory then restores it (ensuring user data is preserved); when uninstalling a plugin, `deleteAllPluginData()` deletes KV, `data/`, and `cache/` together.

### 7.3 Web Plugin Storage API

```javascript
// ============ KV Storage ============
// String
UINPlugin.setStorage('username', 'JohnDoe');
const name = UINPlugin.getStorage('username');

// Integer
UINPlugin.setStorageInt('score', 100);
const score = UINPlugin.getStorageInt('score', 0);

// Boolean
UINPlugin.setStorageBool('isLoggedIn', true);
const loggedIn = UINPlugin.getStorageBool('isLoggedIn', false);

// Float
UINPlugin.setStorageFloat('rating', 4.5);
const rating = UINPlugin.getStorageFloat('rating', 0);

// JSON
UINPlugin.setStorageJSON('config', JSON.stringify({theme: 'dark'}));
const config = JSON.parse(UINPlugin.getStorageJSON('config'));

// Delete
UINPlugin.removeStorage('temp');

// Clear
UINPlugin.clearStorage();

// Check key exists
const exists = UINPlugin.containsStorageKey('username');

// Get all keys
const keys = JSON.parse(UINPlugin.getStorageKeys());

// Get all data
const allData = JSON.parse(UINPlugin.getAllStorage());

// ============ Batch Operations ============
// Batch write
const batchData = {
    key1: 'value1',
    key2: 'value2',
    key3: 'value3'
};
UINPlugin.setStorageBatch(JSON.stringify(batchData));

// Batch read
const batchKeys = JSON.stringify(['key1', 'key2', 'key3']);
const batchResult = JSON.parse(UINPlugin.getStorageBatch(batchKeys));

// ============ File Operations ============
// Write file
UINPlugin.writeFile('notes.txt', 'Hello World');

// Read file
const content = UINPlugin.readFile('notes.txt');

// Delete file
UINPlugin.deleteFile('notes.txt');

// Check file exists
const fileExists = UINPlugin.fileExists('notes.txt');

// List files
const files = JSON.parse(UINPlugin.listFiles());

// Get file size
const size = UINPlugin.getFileSize('notes.txt');

// Clear cache
UINPlugin.clearCache();

// ============ Data Statistics ============
const stats = JSON.parse(UINPlugin.getStorageStats());
console.log('KV count:', stats.kvCount);
console.log('File count:', stats.fileCount);
console.log('Total size:', stats.totalFileSize);
console.log('Cache size:', stats.cacheSize);
console.log('Data version:', stats.dataVersion);

// ============ Data Import/Export ============
// Export data
const exported = UINPlugin.exportData();

// Import data
UINPlugin.importData(exported);
```

### 7.4 Native Plugin Storage API

The `context` received by native plugins in `onCreateView` is `PluginContext`, no need to construct it yourself:

```kotlin
val pctx = context as PluginContext

// ============ KV Storage (SharedPreferences: plugin_data_{pluginId}) ============
pctx.putString("key", "value")
val value = pctx.getString("key", "default")

pctx.putInt("count", 100)
val count = pctx.getInt("count", 0)

pctx.putLong("longKey", 123L)
val longVal = pctx.getLong("longKey", 0L)

pctx.putBoolean("enabled", true)
val enabled = pctx.getBoolean("enabled", false)

pctx.putFloat("floatKey", 1.5f)
val floatVal = pctx.getFloat("floatKey", 0f)

pctx.putJSON("config", JSONObject().apply { put("theme", "dark") })
val config = pctx.getJSON("config")

pctx.remove("temp")
pctx.clearAll()
val keys = pctx.getAllKeys()
val entries = pctx.getAllEntries()
val hasKey = pctx.contains("key")

// ============ File Storage (relative-path root = plugin data/) ============
pctx.writeFile("data.txt", "content")
val content = pctx.readFile("data.txt")
pctx.deletePluginFile("data.txt")
val files = pctx.listPluginFiles()
val fileExists = pctx.fileExists("data.txt")
val size = pctx.getPluginFileSize("data.txt")
pctx.clearPluginCache()                       // Clear cache directory
pctx.deleteAllPluginData()                    // Clear KV + data/ + cache/

// ============ Data Statistics ============
val stats = pctx.getStorageStats()            // kvCount/fileCount/totalFileSize/cacheSize
```

> Note: `PluginContext` provides several `@Deprecated` compatibility aliases (`getDataDir`→`getPluginDataDir`, `getCacheDir`→`getPluginCacheDir`, `listFiles`→`listPluginFiles`, `getFileSize`→`getPluginFileSize`, `clearCache`→`clearPluginCache`, `deleteFile`→`deletePluginFile`, `deleteAllData`→`deleteAllPluginData`); new code should use the new names directly to avoid confusion.

### 7.5 Data Migration

Data in the old `web_plugin_{pluginId}` SharedPreferences is automatically migrated to `plugin_data_{pluginId}` when `PluginContext` is created, with the old table cleared; no additional action needed from developers.

### 7.6 Data Version Management

```kotlin
// Get data version
val version = pctx.getDataVersion()

// Set data version
pctx.setDataVersion(2)

// Migration marker
pctx.markDataMigrated()       // Mark as migrated
```

---

## VIII. Plugin Security Model (since 7.1.0)

### 8.1 Declarative Permissions Removed

Since 7.1.0, plugins no longer request capabilities through the `permissions` field in `plugin.json`:

- The `permissions` field is still parsed, but it **no longer participates in any allow or deny decision**.
- The development wizard no longer generates the permissions field, and the plugin list and plugin detail page no longer show permission badges.
- Native plugins run in the host process with the host UID; CUI and backend plugins run under the host UID in Termux / proot. All of them can access all shared storage and run arbitrary commands.
- **A plugin with a backend is not limited by any capability checks**: the backend can read and write files, access the network and run commands directly, and the host cannot intercept it at the app layer.

### 8.2 Security Measures Kept by the Host

| Measure | Description |
|---|---|
| Install fingerprint | The source and hash are recorded on first install; later updates of the same plugin must match |
| Integrity check | Any program file changed after installation (including `plugin.json`) triggers an Ignore / Uninstall / Exit prompt before loading; Ignore trusts the current fingerprint, and another change prompts again |
| Private mirror | `plugin.json`, `web/`, `plugin.dex`, icons and other program files are copied to `filesDir/plugin_bundles/<id>/` and loaded from there; `data/`, `scripts/` and `backend/` stay on shared storage for proot / Termux |

These measures protect the **origin of the distributed package** and **the integrity of program files after installation**. They are not runtime isolation. Native plugins share the host process and UID; CUI and backend plugins are still the host UID in the kernel even inside proot. An installed plugin can therefore read and write `/data/data/<host package>`, including the trust list, integrity baseline, default signing key and the plugin private mirror. The signature system answers "who signed this package and has it changed since installation"; it cannot stop same-UID code from doing anything the host can do at runtime. Real isolation requires moving the plugin runtime to a separate UID (`isolatedProcess` or a companion app), which 7.1.0 does not implement.

### 8.3 Bridge Methods and System Permissions

`checkPermission` / `requestPermission` / `requestPermissions` are the **only supported permission bridge methods**. They probe or request **Android permissions held by the host itself**:

- The result only reflects system authorization, and is never denied because the plugin did not declare the permission in `plugin.json`.
- Normal permissions go through the system runtime permission dialog; special permissions guide the user to the system settings page.
- Storage probes answer according to the host actual capability; clipboard pseudo-permissions (`READ_CLIPBOARD` / `WRITE_CLIPBOARD`) are always available.
- Legacy names such as `checkCapability` and `hasPermission` are **not provided** by the bridge. Calling them raises a JavaScript error inside the plugin. Port the call to `checkPermission` instead.

### 8.4 Risk Notices

On app start, on installing a plugin without the official signature, and on the first run of such a plugin with a backend, the host shows a unified risk notice: a plugin can access all shared storage and run arbitrary commands, and a plugin with a backend is not limited by any capability checks. Install only when you trust the signing certificate.

---

## IX. Plugin Notice Feature

### 9.1 Overview

New feature in v4.2.0: plugins can declare a notice field in plugin.json, and the notice dialog is automatically displayed on first opening.

### 9.2 Configuration Method

```json
{
    "pluginId": "com.example.myplugin",
    "name": "My Plugin",
    "notice": "Welcome to my plugin!\n\nFeature Description:\n1. Click buttons to execute operations\n2. Data is automatically saved\n3. Supports import and export"
}
```

### 9.3 User Interaction

| Button | Behavior |
|--------|----------|
| Got it | Close dialog and **permanently ignore** this plugin's notice (same as Don't prompt again) |
| Don't prompt again | Permanently close this plugin's notice |
| Remind later | Close dialog, show again next time the plugin is opened |

---

## X. PluginInterface Detailed Reference

### 10.1 Method Description

Native plugins implement `com.UIN.Tool.plugin.PluginInterface`. The host loads `plugin.dex` via `DexClassLoader` and instantiates with `loadClass(mainClass).newInstance() as PluginInterface` (requires public class + public no-arg constructor), instances are cached in `WeakReference`; each time the plugin is opened, the loading process is re-executed.

| Method | Description | Host Actually Calls | Call Timing |
|--------|-------------|--------------------|----|
| onCreateView(context, container, savedInstanceState) | **Must implement**, creates plugin UI | Yes | When plugin opens (re-executes every time). `context` is actually `PluginContext`, `savedInstanceState` **is always null** (host hardcodes it), returned View is attached to host's full-screen container |
| onResume | Plugin resumes | Yes | When Activity resumes |
| onPause | Plugin pauses | Yes | When Activity pauses (switching away/lock screen) |
| onDestroy | Plugin destroyed | Yes | When Activity is destroyed (host first decides whether to stop backend based on `backendKeepAlive`, then destroys WebView, clears instance and ClassLoader cache) |
| onBackPressed | Back key interception | Yes | User presses back key; returning `true` means consumed, otherwise host first tries WebView `goBack()` then exits |
| onSaveInstanceState | Save state | **Not called** | Reserved. Host's onSaveInstanceState only saves pluginId and WebView state, does not forward to plugin |
| onActivityResult | Activity result | Yes | When `startActivityForResult` returns |
| onRequestPermissionsResult | Permission request result | Yes | When permission request completes |
| getPluginTitle | Return plugin page title | **Not called** | Reserved. Title needs to be set via `setPluginTitle()`/JS |
| getPluginMenuItems | Return menu item list | **Not called** | Reserved. `PluginMenuItem(id, title, icon, onClick)` data class is defined but host not connected |
| onHostEvent | Receive host events | Yes | Host event channel. Real event name is `"plugin_call_<method>"`, triggered by backend `callPlugin` with parameter Bundle |
| sendHostEvent | Send events to host | **Not called** | Reserved. No reverse bridge |
| getHostService | Get host service | **Not called** | Reserved, always returns null |
| isBackendRunning | Whether backend is running | **Not injected** | Reserved empty implementation |
| getBackendPort | Get backend port | **Not injected** | Reserved empty implementation |
| callBackendApi | Call backend API | **Not injected** | Reserved empty implementation |
| executeBackendTask | Execute backend task | **Not injected** | Reserved empty implementation |

> ⚠️ **Native plugins using backend**: The host **does not inject actual implementations** for `isBackendRunning`/`getBackendPort`/`callBackendApi`/`executeBackendTask`; calls are always no-ops. When native plugins need to access the backend, they should cast the host Activity via `PluginContext`'s `baseContext`:

```kotlin
val host = (context.baseContext as? com.UIN.Tool.plugin.PluginHostActivity)
host?.isBackendReady()                 // Boolean: whether backend is ready
host?.getBackendPort()                 // Int: backend port (0 if not ready)
host?.callBackendApi("/api/hello", "GET", null) { success, data -> }
```

> State preservation: `onCreateView`'s `savedInstanceState` is always null; after rotation/recreation, the host only reloads the plugin by pluginId. Plugin's own state needs to rely on KV persistence (`pctx.putString`, etc.) for preservation.

### 10.2 Complete Implementation Example

```kotlin
package com.example

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.UIN.Tool.plugin.PluginInterface
import com.UIN.Tool.plugin.PluginContext

class MainPlugin : PluginInterface {

    private var pctx: PluginContext? = null
    private var rootView: View? = null
    private var clickCount = 0

    override fun onCreateView(
        context: Context,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Get PluginContext for data storage
        pctx = context as? PluginContext

        val appContext = context.applicationContext
        val layout = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        // Read saved data
        clickCount = pctx?.getInt("click_count", 0) ?: 0

        val counterText = TextView(appContext).apply {
            text = "Click count: $clickCount"
            textSize = 16f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, 20)
        }

        val button = Button(appContext).apply {
            text = "Click Me"
            setBackgroundColor(0xFF37474F.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                clickCount++
                counterText.text = "Click count: $clickCount"
                // Save data
                pctx?.putInt("click_count", clickCount)
                Toast.makeText(context, "Clicked $clickCount times", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(counterText)
        layout.addView(button)

        rootView = layout
        return rootView
    }

    override fun onResume() { }
    override fun onPause() { }
    override fun onDestroy() { rootView = null }
    override fun onBackPressed(): Boolean = false
    override fun onSaveInstanceState(): Bundle? = null
}
```

### 10.3 Plugin Multi-Instance (New in v5.4.0)

The host isolates multiple running instances of the same plugin using "**instance keys**" (`pluginId:instanceId`), each instance has a globally unique `instanceId`.

**Default Behavior by Type**

| Plugin Type | Default Behavior | Description |
|-------------|-----------------|-------------|
| Web | **Supports multi-instance** | Each opening starts a new WebView instance; page state, injected JS interfaces, and dialogHost do not interfere |
| CUI | **Supports multi-instance** | Each opening starts a new foreground terminal session (distinguished by instance key) |
| Native | **Single instance** | Default reuses the same `PluginInterface` instance and View; after enabling "Native Plugin Multi-Instance (Experimental)" in "Development Tools", each opening creates a new independent instance and View (`ClassLoader` still shared) |

**Host Isolation Dimensions**:

- **Lifecycle callbacks**: `onPluginResume`/`onPluginPause`/`onPluginDestroy` etc. are all routed by instance key
- **WebView cache**: `PluginManager`'s instance WebView cache uses instance key as key; `onResume` only dispatches `resume` event to the current instance
- **JS interface**: Instances are distinguished via `PluginHostActivity.kt`'s `currentInstanceKey`; `PluginJSInterface.getInstanceId()` can get the current instance ID
- **Native instance**: `pluginInstances` cache default reuses by pluginId; after enabling native multi-instance, creates new instance each time with `newInstance()`

**Backend Multi-Instance (Backend Plugins)**:

| Backend Multi-Instance Mode | Behavior | Configuration |
|----------------------------|----------|---------------|
| **Per-instance isolation** (the only current mode) | Every plugin instance uses `pluginId:instanceId` as its backend key and starts an **independent backend process and port** (`PluginBackendManager.startBackendInstance` starts by instance key); plugin-level stop / status queries group all instance keys of that plugin by prefix | **No toggle** — the "Per-Instance Independent Backend Port" option does not exist in the code; whether a Web plugin can really multi-open is decided by "Keep Session on Close" (single-window dedup), see below |

> In multi-instance scenarios each instance's backend **owns its own `$PORT`** (exclusive to that instance), so a backend can tell which instance it belongs to via `$PORT`.

**Keep Session Single Window (v5.5.0)**: "Keep Session on Close" toggle is **enabled by default** — default single-window deduplication (for Web plugins with session retention on, only one background window is kept for the same plugin, repeated openings bring it to the foreground and end this startup, no more multi-instance, multi-task window only shows one). Users can explicitly disable it in "Development Tools", after which Web / CUI plugins create independent instances each time (supporting multi-instance).

---

## XI. JavaScript API Complete Reference (v4.5.0)

Web plugins call native capabilities through the host-injected global object **`UINPlugin`**, provided by `PluginJSInterface` (a total of **170+** `@JavascriptInterface` methods). All method return values marked as `String (JSON)` indicate that `JSON.parse` is needed on the JS side.

### 11.1 Basic API

**Universal Bridge `callHost(action, data)`**

```javascript
UINPlugin.callHost('toast', 'Short message');          // Toast notification
UINPlugin.callHost('toastLong', 'Long message');       // Long Toast
UINPlugin.callHost('finish', '');                       // Close plugin page
UINPlugin.callHost('log', 'Info');                      // Normal log
UINPlugin.callHost('logError', 'Error');                // Error log
UINPlugin.callHost('logWarning', 'Warning');            // Warning log
UINPlugin.callHost('alert', 'Alert content');           // Alert dialog
UINPlugin.callHost('confirm', 'Confirm content');       // Confirm dialog
UINPlugin.callHost('vibrate', '200');                   // Vibrate (milliseconds, requires VIBRATE permission)
UINPlugin.callHost('copy', 'Text to copy');             // Copy to clipboard
UINPlugin.callHost('openUrl', 'https://example.com');   // Open link
UINPlugin.callHost('share', 'Share content');           // System share
UINPlugin.callHost('setTitle', 'New title');            // Set plugin page title
UINPlugin.callHost('setFullscreen', 'true');            // Fullscreen (string true/false)
UINPlugin.callHost('setKeepScreenOn', 'true');          // Keep screen on (string true/false)
UINPlugin.callHost('sendNotification', 'Title,Message'); // Send notification
UINPlugin.callHost('takeScreenshot', '');               // Screenshot (requires storage permission, saves to downloads/screenshots/)
UINPlugin.callHost('openEditor', JSON.stringify({path: '/sdcard/a.txt'})); // Open the code editor (v6.2.0: file opens directly, directory opens browse mode; unknown extensions open as txt; optional project_dir attaches a project tree)
UINPlugin.callHost('x11', JSON.stringify({action: 'open', mode: 'app', command: 'gimp $1', file: '/sdcard/a.png', callbackId: 'x11-1'})); // v8.0.0: run a GUI program in the container and show it in the built-in viewer; actions: open/attach/stop/list/install

**Receipt API `UINPlugin.finish(json)`**

```javascript
UINPlugin.finish(JSON.stringify({
    refresh: true,
    focus: '/storage/emulated/0/a.txt',
    message: 'Processed 12 files'
}));
```

> Takes effect only once; `focus` must be a real readable file under shared storage or it is silently dropped; `message` limited to 200 chars; skipping it still triggers a default refresh on exit (`refresh=true` by default).
>
> "Finish and return" takes two calls: send the receipt with `UINPlugin.finish(json)`, then close the plugin page with `UINPlugin.callHost('finish', '')`. Calling only the former refreshes/notifies but does not exit the plugin.
```

**Dialogs / Loading (Since v4.4.4, popups unified through host Compose queue)**

```javascript
// Confirm dialog (callback JSON: {success, confirmed} or {ignored:true})
UINPlugin.showConfirmDialog('Title', 'Content', callbackId);

// Input dialog (callback JSON: {success, confirmed, value})
UINPlugin.showPromptDialog('Title', 'Hint', callbackId);

// Loading indicator (Toast form, not a real Loading layer)
UINPlugin.showLoading('Processing...');
UINPlugin.hideLoading();  // No-op, reserved
```

**Callback Mechanism**

Asynchronous methods (like `httpGet`, `requestPermission`, `startSensor`, `showConfirmDialog`) require passing a `callbackId`. The JS side registers the callback first, and the native side returns a **JSON string** on the main thread using `evaluateJavascript`:

```javascript
window.UINPluginCallbacks = window.UINPluginCallbacks || {};
const callbackId = 'cb_' + Date.now();
window.UINPluginCallbacks[callbackId] = function (resp) {
    const data = JSON.parse(resp);   // Native side returns JSON string
    console.log('Callback:', data);
    delete window.UINPluginCallbacks[callbackId];
};
UINPlugin.httpGet('https://example.com', callbackId);
```

**Host-Injected JS Hooks**

| Hook | Trigger Timing | Description |
|------|---------------|-------------|
| `window._onUINPluginReady()` | After page load complete, interface injected | Can safely call `UINPlugin.*` |
| `window._onBackendReady(port)` | Backend ready | Parameter is the actual listening port |

**External Content Reception (openWith, New in v5.4.0)**

Content passed to this plugin from system "Share / Open with other apps" or third-party app explicit intents can be read via `UINPlugin.getOpenData()` (returns **JSON string**, returns `{}` when no data). The host also injects `window.UINOpenData` (same content string) and `window.getOpenData()` (equivalent function):

```javascript
// Read external open content
const openData = JSON.parse(UINPlugin.getOpenData() || '{}');
if (openData.kind === 'url') {
    console.log('Received link:', openData.url);
} else if (openData.kind === 'file') {
    console.log('Received file:', openData.name);
    console.log('Local path:', openData.filePath);
    console.log('Container path:', openData.containerPath);
} else if (openData.kind === 'text') {
    console.log('Received text:', openData.text);
}
```

Field structure (including `kind` / `type` / `when` / `mime` / `url` / `text` / `uri` / `name` / `filePath` / `files` / `streamCount` and "text vs link" discrimination, `.incoming/` naming rules), host receiving Action/MIME lists, and the entry points external apps use to deliver content are described in **12.3.4 External Content Reception (openWith)**.

**Outbound Intents (Since v4.5.0)**

Web plugins can also initiate system intents; the two are equivalent (`callHost` and `@JavascriptInterface` direct methods both available):

```javascript
UINPlugin.callHost('openUrl', 'https://example.com'); // ACTION_VIEW, opens link in system browser/app
UINPlugin.openUrl('https://example.com');             // Same as above (@JavascriptInterface)
UINPlugin.callHost('share', 'Share content');          // ACTION_SEND text/plain, shows share panel
UINPlugin.share('Share content');                      // Same as above
```

> `openUrl` parameter is a bare URL (opens with `ACTION_VIEW` automatically); `share` parameter is plain text (`EXTRA_TEXT`). Intent relay (openWith) received external content is independent of these sending APIs.

### 11.2 Storage API

Storage is plugin-private KV (SharedPreferences `plugin_data_{pluginId}`):

| API | Description | Return Value |
|-----|-------------|--------------|
| setStorage(key, value) | Store string | void |
| getStorage(key) | Read string | String |
| setStorageInt(key, value) | Store integer | void |
| getStorageInt(key, default) | Read integer | Int |
| setStorageLong(key, value) | Store long integer | void |
| getStorageLong(key, default) | Read long integer | Long |
| setStorageBool(key, value) | Store boolean | void |
| getStorageBool(key, default) | Read boolean | Boolean |
| setStorageFloat(key, value) | Store float | void |
| getStorageFloat(key, default) | Read float | Float |
| setStorageJSON(key, json) | Store JSON (internally validated before writing) | void |
| getStorageJSON(key) | Read JSON (returns `"{}"` if no value) | String |
| removeStorage(key) | Delete key | void |
| clearStorage() | Clear all KV | void |
| containsStorageKey(key) | Check key existence | Boolean |
| getAllStorage() | Get all key-value pairs | String (JSON) |
| getStorageKeys() | Get all keys | String (JSON array) |
| getAllKeys() | Same as getStorageKeys | String (JSON array) |
| getAllData() | Same as getAllStorage | String (JSON) |
| setStorageBatch(jsonData) | Batch write (JSON object, stores each key as string) | Boolean |
| getStorageBatch(keys) | Batch read (pass JSON array, returns {key:value}) | String (JSON) |

### 11.3 File System API

File sandbox: the root for **relative paths** is the plugin `data/` directory; absolute paths may point to files under shared storage. Security: the host rejects `..`, `/../`, absolute paths that escape the shared-storage root, and validates canonicalPath prefixes to prevent directory traversal; a single `readFile`/`readFileBytes` call reads at most 20 MB.

| API | Description | Return Value |
|-----|-------------|--------------|
| writeFile(fileName, content) | Write text file | Boolean |
| readFile(fileName) | Read text (returns null if not exists) | String |
| deleteFile(fileName) | Delete file | Boolean |
| fileExists(fileName) | Check file existence | Boolean |
| listFiles() | List file names under data/ root | String (JSON array) |
| getFileList(directory) | List specified directory (empty=data/ root), returns name/path/size/isFile/isDirectory/lastModified per item | String (JSON array) |
| getFileSize(fileName) | File size | Long |
| getFileInfo(fileName) | File info (name/path/size/isFile/isDirectory/exists/lastModified/canRead/canWrite/canExecute) | String (JSON) |
| isDirectory(fileName) | Whether it is a directory | Boolean |
| createDir(dirName) | Create directory | Boolean |
| deleteDir(dirName) | Delete directory | Boolean |
| renameFile(oldName, newName) | Rename | Boolean |
| copyFile(srcName, dstName) | Copy (overwrite mode) | Boolean |
| moveFile(srcName, dstName) | Move | Boolean |
| exists(path) | Check path existence | Boolean |
| clearCache() | Clear plugin cache/ directory | void |
| clearPluginCache() | Same as clearCache | void |

A Web plugin download is capped at **200 MiB**. Relative destinations are written under plugin `data/`; absolute destinations must satisfy shared-storage path restrictions.

Use `callHost('pickFiles', ...)` to open the multi-file picker. Multiple selection returns a `uris` array rather than the single-selection `uri` field. The callback payload remains a JSON string: `{ok:true, uris:[...]}`; cancellation returns `{ok:false, uris:[], error:"user_cancelled"}`.

### 11.4 Network Request API

```javascript
// HTTP requests (require INTERNET permission): success is true only for a final 2xx response whose body was read successfully
UINPlugin.httpGet(url, callbackId);
UINPlugin.httpPost(url, jsonBody, callbackId);   // application/json
UINPlugin.httpPut(url, jsonBody, callbackId);
UINPlugin.httpDelete(url, callbackId);

// Download file (up to 200 MiB; relative paths use plugin data/, absolute paths follow shared-storage restrictions)
UINPlugin.downloadFile(url, fileName, callbackId);

// Ping (ping -c 1 -W 5 in thread, falls back to isReachable on failure; callback contains host/ip/time)
UINPlugin.ping(host, callbackId);

// DNS resolution (callback {"success":bool,"host":"...","ips":[]})
UINPlugin.resolveDns(host, callbackId);
UINPlugin.dns(host, callbackId);        // Same as resolveDns
const ips = JSON.parse(UINPlugin.dnsLookup(host)); // Synchronous DNS resolution

// Network status
const net = JSON.parse(UINPlugin.getNetworkInfo());  // connected/type/subtype/isWifi/isMobile
UINPlugin.isNetworkAvailable();
UINPlugin.isWifiConnected();
UINPlugin.isMobileConnected();
UINPlugin.getIpAddress();   // Non-loopback IPv4, returns "0.0.0.0" on failure
const wifi = JSON.parse(UINPlugin.getWifiInfo());    // ssid/bssid/rssi/linkSpeed/frequency/ip/networkId
UINPlugin.getSignalStrength();                       // WiFi RSSI, -100 when not connected
const op = JSON.parse(UINPlugin.getOperatorInfo());  // Carrier/Sim info
```

Non-2xx HTTP responses retain `statusCode` and `data`. Network errors, body read failures, or response bodies over **20 MiB** return `{"success":false,"error":"..."}`; these errors do not guarantee status or body fields.

### 11.5 Device Info API

```javascript
// Plugin and host info
const plugin = JSON.parse(UINPlugin.getPluginInfo());   // All plugin.json fields
const pluginVersion = UINPlugin.getPluginVersion();     // Plugin versionName
const pluginVersionCode = UINPlugin.getPluginVersionCode(); // Plugin version
const appVersion = UINPlugin.getAppVersion();           // Host versionName
const appVersionCode = UINPlugin.getAppVersionCode();   // Host versionCode
const hostVersion = UINPlugin.getHostVersion();         // = getAppVersion()

// Device identifiers
const androidId = UINPlugin.getAndroidId();        // ANDROID_ID
const deviceId = UINPlugin.getDeviceId();          // Requires READ_PHONE_STATE, returns "permission_denied" if unauthorized
const serial = UINPlugin.getSerialNumber();        // Build.getSerial()
const mac = UINPlugin.getMacAddress();
const fingerprint = UINPlugin.getFingerprint();    // Build.FINGERPRINT
const hw = JSON.parse(UINPlugin.getHardwareInfo());    // hardware/board/bootloader/radio/cpu_abi/...
const bootTime = UINPlugin.getBootTime();
const uptime = UINPlugin.getUptime();

// Device basic info
const model = UINPlugin.getDeviceModel();
const version = UINPlugin.getAndroidVersion();
const api = UINPlugin.getApiLevel();
const density = UINPlugin.getScreenDensity();
const device = JSON.parse(UINPlugin.getDeviceInfo());  // android/api/device/manufacturer/brand/.../packageName
const screen = JSON.parse(UINPlugin.getScreenSize());  // width/height/widthDp/heightDp

// Memory
const totalMem = UINPlugin.getTotalMemory();
const freeMem = UINPlugin.getFreeMemory();
const mem = JSON.parse(UINPlugin.getMemoryUsage());    // total/used/free/percentage

// CPU and build info
const cpuInfo = UINPlugin.getCpuInfo();     // cat /proc/cpuinfo raw text
const buildInfo = JSON.parse(UINPlugin.getBuildInfo());

// Time / Language
UINPlugin.getCurrentTime();                 // "yyyy-MM-dd HH:mm:ss"
UINPlugin.getCurrentTimestamp();            // System.currentTimeMillis()
UINPlugin.getSystemTime();                  // Same as getCurrentTimestamp
UINPlugin.getTimezone();                    // TimeZone ID
UINPlugin.getTimezoneOffset();              // Timezone offset (hours)
UINPlugin.isDaylightSaving();               // Whether daylight saving time
UINPlugin.getSystemLanguage();              // Locale.language
UINPlugin.getSystemCountry();               // Locale.country
UINPlugin.getLocale();                      // Locale.toString()
UINPlugin.getDisplayLanguage();             // Locale.displayLanguage

// Device storage (internal storage partition)
UINPlugin.getTotalStorage();
UINPlugin.getFreeStorage();
UINPlugin.getUsedStorage();
UINPlugin.getStoragePercentage();

// App management
UINPlugin.isAppInstalled('com.example.app');
UINPlugin.getAppName('com.example.app');
UINPlugin.getAppVersion('com.example.app');  // Specified app's versionName
UINPlugin.openApp('com.example.app');        // Launch app
const appInfo = JSON.parse(UINPlugin.getAppInfo());  // Host's own packageName/versionName/.../sharedUserId
```

### 11.6 Sensor API

| API | Description | Return Value |
|-----|-------------|--------------|
| getAccelerometer() | Accelerometer (sensor info, not real-time value) | String (JSON) |
| getGyroscope() | Gyroscope | String (JSON) |
| getLightSensor() | Light sensor | String (JSON) |
| getProximitySensor() | Proximity sensor | String (JSON) |
| getMagneticField() | Magnetic field sensor | String (JSON) |
| getOrientation() | Orientation sensor | String (JSON) |
| getPressureSensor() | Pressure sensor | String (JSON) |
| getTemperatureSensor() | Temperature sensor | String (JSON) |
| getHumiditySensor() | Humidity sensor | String (JSON) |
| getAvailableSensors() | Available sensor boolean table (accelerometer/gyroscope/magnetic/light/proximity/pressure) | String (JSON) |

**Continuous Real-time Callbacks**

```javascript
// Start monitoring (type supports accelerometer/gyroscope/magnetic/light/proximity/pressure)
// On successful start, first callbacks {"success":true,...}, then onSensorChanged continuously callbacks x/y/z or lux/distance/pressure/values + timestamp/accuracy
UINPlugin.startSensor('accelerometer', callbackId);

// Stop monitoring
UINPlugin.stopSensor();
```

### 11.7 System API

```javascript
// Open system pages
UINPlugin.openSettings();
UINPlugin.openAppSettings();        // This app's details page
UINPlugin.openWifiSettings();
UINPlugin.openBluetoothSettings();
UINPlugin.openLocationSettings();
UINPlugin.openUrl('https://example.com');  // Open any link
UINPlugin.share('Share content');

// Status queries
UINPlugin.isAirplaneModeOn();
UINPlugin.isBluetoothOn();
UINPlugin.isWifiOn();
UINPlugin.isMobileDataOn();
UINPlugin.isLocationOn();
UINPlugin.isNfcOn();
UINPlugin.isAutoRotateOn();
UINPlugin.isDndOn();
UINPlugin.isDarkMode();

// Screen
const brightness = UINPlugin.getScreenBrightness();  // Returns -1 on error
UINPlugin.getAutoBrightness();                       // Whether auto brightness
const displayInfo = JSON.parse(UINPlugin.getDisplayInfo()); // width/height/density/xdpi/...
const fontScale = UINPlugin.getFontScale();

// Battery (unique battery method)
const battery = JSON.parse(UINPlugin.getBatteryInfo()); // level/isCharging/status

// Audio
const volume = UINPlugin.getVolume();
const maxVolume = UINPlugin.getMaxVolume();
const volumePct = UINPlugin.getVolumePercentage();
const hasHeadphones = UINPlugin.isHeadphonesConnected();

// Clipboard
UINPlugin.setClipboard('text');
UINPlugin.copyToClipboard('text');  // Same as setClipboard
UINPlugin.getClipboard();
UINPlugin.paste();                  // Same as getClipboard
UINPlugin.clearClipboard();

// Notifications (channel plugin_notification_channel; Android 13+ requires notification permission)
UINPlugin.sendNotification('Title', 'Message');
UINPlugin.cancelNotification(id);

// Plugin page control
UINPlugin.setTitle('New title');
UINPlugin.setFullscreen(true);
UINPlugin.setKeepScreenOn(true);
UINPlugin.takeScreenshot();         // Requires storage permission, saves to downloads/screenshots/
UINPlugin.getPluginDir();           // Plugin root directory absolute path
UINPlugin.getPluginDataDir();       // Plugin data directory absolute path (relative-path root of writeFile/readFile = data/ under the plugin dir; use it to build the real on-disk path when handing a written file to the host, e.g. openEditor; absolute paths may point to shared storage)
UINPlugin.getBackendStatus();       // "running:{port}" / "starting" / "unknown"
```

### 11.8 System Permission API

> Since 7.1.0 these methods only **probe or request the host system permissions** and no longer validate the `permissions` declared in `plugin.json`.

```javascript
// Check whether the host already holds this Android permission (regular + special)
UINPlugin.checkPermission('android.permission.CAMERA');

// Request a single system permission (callback {"success":bool, ...})
// A single ungranted special permission opens system settings and immediately returns success:false; recheck with checkPermission after returning
UINPlugin.requestPermission('android.permission.CAMERA', callbackId);

// Batch request permissions (JSON array string; special permissions show guidance and are rechecked when the host resumes)
UINPlugin.requestPermissions('["android.permission.CAMERA","android.permission.RECORD_AUDIO"]', callbackId);
```

An already-granted batch may return only `success` and `message`; when requests are needed, `results` lists only permissions processed in that round.

> A plugin is not denied just because it did not declare the permission in `plugin.json`; storage probes answer according to the host actual capability, and clipboard pseudo-permissions are always available.

### 11.9 Backend Communication API

```javascript
// Get backend status
const status = UINPlugin.getBackendStatus();   // "running:{port}" / "starting" / "unknown"

// Call backend API (request to 127.0.0.1 host dynamic port {path}, GET/POST/PUT/DELETE, callback {"success":bool,"data":...})
UINPlugin.callBackendApi('/api/compute', 'POST', JSON.stringify({
    expression: 'sum([1,2,3,4,5])'
}), callbackId);

// Check backend ready
function isBackendReady() {
    const status = UINPlugin.getBackendStatus();
    return status && status.startsWith('running:');
}
```

### 11.10 Data Statistics API

```javascript
// Get storage statistics
const stats = JSON.parse(UINPlugin.getStorageStats());
// stats.kvCount, stats.fileCount, stats.totalFileSize, stats.cacheSize, stats.dataVersion

// Get plugin data size
const size = UINPlugin.getPluginDataSize();

// Get data version
const version = UINPlugin.getDataVersion();

// Clear all plugin data (KV + data/ + cache/)
UINPlugin.clearAllPluginData();

// Export data (returns JSON: {pluginId,pluginName,version,exportTime,data:{...}})
const exported = UINPlugin.exportData();

// Import data
UINPlugin.importData(exported);
```

### 11.11 Location & Event API

**Location** (requires `ACCESS_FINE_LOCATION` or `ACCESS_COARSE_LOCATION`, see 13.2; returns `"permission_denied"` when not granted):

```javascript
// Get current location (synchronous, returns a JSON string)
// Fields: latitude, longitude, accuracy, altitude, speed, bearing, provider, time
const loc = JSON.parse(UINPlugin.getLocation());

// Reverse geocoding: lat/lng -> address (synchronous, returns JSON: address, country, ...)
const addr = JSON.parse(UINPlugin.getAddress(loc.latitude, loc.longitude));
```

**Events (host -> page)**:

```javascript
// Dispatch a custom event to the page: the host runs window.dispatchEvent(new CustomEvent(name, {detail}))
// data may be a JSON object/array (passed through as-is) or a plain string (escaped)
UINPlugin.sendEvent('backend_status', JSON.stringify({ ready: true }));

// The page receives it with the standard DOM API
window.addEventListener('backend_status', (e) => {
    console.log('event data:', e.detail);
});
```

> ⚠️ `UINPlugin.addEventListener(eventName, callbackId)` is a **stub**: it only ever calls back `{"success":false,"error":"unsupported_use_window_addEventListener"}`, and the host never pushes events to the page. The real event channel is `sendEvent` (-> `window.dispatchEvent`); on the page side always receive with `window.addEventListener`.

**Other bridge methods**:

```javascript
const instanceId = UINPlugin.getInstanceId();  // current multi-instance ID (for distinguishing instances)
UINPlugin.cancelVibration();                    // stop an ongoing vibration (pairs with callHost('vibrate'))
UINPlugin.callPlugin('some_method', '{}');      // reserved: cross-plugin call; the host currently only logs it, no actual dispatch
```

---

### 11.12 Graphical Session API (x11)

New in 8.0.0. `callHost('x11', ...)` starts an X session inside the selected container and shows it in the built-in viewer. The host owns Xvfb, x11vnc and the viewer; the plugin never starts X and never needs `DISPLAY`.

```javascript
UINPlugin.callHost('x11', JSON.stringify({
    action: 'open',                 // open | attach | stop | list | install
    mode: 'app',                    // app | desktop
    command: 'gimp $1',             // $1 is replaced with the quoted file path
    file: '/storage/emulated/0/a.png',
    title: 'GIMP',
    width: 1280, height: 800,
    callbackId: 'x11-1'
}));

window.UINPluginCallbacks = window.UINPluginCallbacks || {};
window.UINPluginCallbacks['x11-1'] = function (json) {
    const r = JSON.parse(json);
    // first: { ok, sessionId, port, display, mode, backend }
    // later: { event: 'exited' | 'failed' | 'stopped', sessionId, ... }
};
```

- `open` starts a session and opens the viewer; the first callback is `{ ok, sessionId, port, display, mode, backend }`. `attach` shows the current session, `stop` ends it, `list` returns `{ ok, apps: [{ name, exec, comment }] }`, and `install` only installs the graphical packages.
- The first launch installs Xvfb, x11vnc, xdotool, xterm, openbox and fonts, so it needs network access.
- A plugin may ship its own programs or deb packages. Install them in the plugin start script, not through the host: `apt-get install -y /storage/emulated/0/UIN_Tool/plugins/<id>/pkg/app.deb`. Inside a proot-distro container the plugin folder is mounted at `/plugins/<id>/...`; shared storage is bound as well.
- Shared storage is noexec: copy ELF binaries into the container and run `chmod +x` there. Shell scripts can run in place with `sh <path>`.
- The host does not verify the architecture, signature or license of packages that a plugin brings. Use arm64 packages and keep the distribution risk on the plugin side.
- There is no separate graphical plugin type. X11 is a host capability, so any web plugin or backend plugin can call it; native plugins have no `callHost` and should use a web shell instead.
- Optional `backend`: `builtin`, `termux` or `termux_proot`; when omitted the global backend setting is used. `list` and `install` accept it too.
- The Termux backends require Termux plus the `com.termux.permission.RUN_COMMAND` permission, and `termux_proot` needs a container created with `proot-distro`.
- Session output goes to the app log, which is visible on the log page. Termux backends also write `/storage/emulated/0/UIN_Tool/.uin/logs/backend_<key>.log`.

---

## XII. Packaging and Importing

### 12.1 Packaging Methods

Method 1: Use the wizard to package

1. Click "Create Plugin" on the "Dev" page
2. Complete configuration according to the wizard
3. In the "Signing key" step on the last page, choose the default key or import your own JKS / PKCS12
4. Click "Finish"
5. The system generates the TPK and writes a JAR v1 signature
6. Location: /storage/emulated/0/UIN_Tool/tpk/

Method 2: Manual packaging

1. Organize plugin files into a folder
2. Ensure there is a plugin.json and necessary files
3. Compress to ZIP format
4. Rename with .tpk extension
5. Add a JAR v1 signature with `jarsigner` (or a key exported from the wizard)

> An unsigned TPK can still be installed, but the install prompt marks it as unsigned; a signed plugin cannot be updated by an unsigned package. Always sign a manually built package.

> Native plugin exception: there is no usable DEX compiler in the app, so the wizard fails at the packaging step and deletes stale output. It does not generate a placeholder `plugin.dex` or a TPK. Use Method 2 for native plugins and place a real `plugin.dex` yourself.

### 12.2 File Structure

Native plugin

```
plugin.tpk
├── plugin.json      # Required
├── icon.png         # Optional
├── plugin.dex       # Required (must be a real DEX; the app no longer generates a placeholder)
├── src/             # Optional
└── res/             # Optional
```

> ⚠️ In-app compilation is unavailable: the wizard fails and deletes stale output for native plugins, so no TPK is produced. Compile a real `plugin.dex` on PC and package it manually as described in 12.1, Method 2.

Web plugin (without backend)

```
plugin.tpk
├── plugin.json      # Required
├── icon.png         # Optional
└── web/             # Required
    ├── index.html   # Required
    ├── style.css    # Optional
    └── script.js    # Optional
```

Web plugin (with backend)

```
plugin.tpk
├── plugin.json      # Required
├── icon.png         # Optional
└── web/             # Required
    ├── index.html   # Required
    ├── style.css    # Optional
    └── script.js    # Optional
```

> ✅ **Since v5.2.0, the packager recursively packages the entire project directory**: `web/`, `scripts/`, `scripts/backend/server.py`, `start.sh`, `res/`, `src/`, and any resources are all included in the TPK (skipping hidden files and `.tpk` output). Included files and directories must not be symbolic links; detection fails packaging, so materialize them as real files or directories first. Web plugins without `web/index.html` auto-generate a default page as fallback.
>
> ℹ️ Web plugin's `entry` must point to an HTML page (`web/index.html`). Since v5.1.0, the wizard correctly generates `entry: "web/index.html"` when creating "WebView + Backend" plugins, no manual modification needed (older wizard versions sometimes incorrectly pointed to backend script paths, newly generated plugins no longer have this issue after upgrading).

CUI plugin (new in v4.5.0)

```
plugin.tpk
├── plugin.json      # Required (uiType: "cui")
├── icon.png         # Optional
└── scripts/         # Scripts directory
    └── script.py    # Terminal startup script
```

> Packaging rules (`packageTpk`, since v5.2.0): Recursively packages the entire project directory — explicitly adds `plugin.json`, `icon.png`, `README.md`, real `plugin.dex` (validated by the `dex\n` magic; packaging aborts when no real DEX exists), then recursively includes `web/`, `scripts/`, `res/`, `src/`, etc. all directories; skips hidden files and `.tpk` output to avoid duplicate entries. Web plugins without `web/index.html` auto-generate a default page as fallback.

### 12.3 plugin.json Complete Fields

`plugin.json` is the heart of the plugin, located in the `.tpk` package root directory. The host parses this file via `PluginInfo.fromJson()`, so **field names must exactly match the table below** (case-sensitive).

#### 12.3.1 Complete Example

A complete example of a Web plugin with Python backend + Proot container:

```json
{
    "pluginId": "com.example.myplugin",
    "version": 2,
    "versionName": "2.1.0",
    "minHostVersion": 1,
    "name": "My Plugin",
    "author": "Developer",
    "description": "Plugin description",
    "notice": "Notice shown on first open",
    "icon": "icon.png",
    "mainClass": "com.example.MainPlugin",
    "updateUrl": "https://github.com/UIN-Tool-Plugins/myplugin",
    "category": "Tools",
    "uiType": "web",
    "entry": "web/index.html",
    "backend": "other",
    "backendStartCommand": "sh scripts/start.sh",
    "backendStartEntry": "scripts/start.sh",
    "backendAutoStart": true,
    "backendTimeout": 30,
    "backendHealthCheck": "/health",
    "openWith": {
        "enabled": true,
        "label": "My Receiver",
        "mimeTypes": "text/*",
        "acceptText": true,
        "acceptUrl": true,
        "acceptFile": true
    }
}
```

> The above is the **complete fields generated by the wizard** (since v5.5.0 no longer includes `apiLevel`/`dependencies`/`backendKeepAlive`/`backendMaxRetries`/`backendLogLevel`/`maxMemory`/`maxCpuTime`/`maxConcurrentTasks`; these fields can still be manually written in plugin.json, see 12.3.3 / 12.3.5).

#### 12.3.2 Basic Information Fields

| Field | Type | Default | Required | Detailed Description |
|-------|------|---------|----------|---------------------|
| `pluginId` | string | `""` | Yes | **Plugin unique identifier**, reverse domain name format (e.g., `com.example.myplugin`). Used for plugin directory name, data isolation, startup routing; cannot be changed arbitrarily after installation. |
| `version` | int | `1` | Yes | Numeric version number, used for version comparison (upgrade detection). Must increment when upgrading the plugin. |
| `versionName` | string | `1.0.0` | Yes | Version name displayed to users. |
| `minHostVersion` | int | `1` | Yes | Minimum host version number (compared with host Build version); prompts host upgrade if not met. |
| `name` | string | `""` | Yes | Plugin display name, appears in plugin list, terminal title, shortcuts, etc. |
| `author` | string | `""` | No | Plugin author. |
| `description` | string | `""` | No | Plugin functionality description, displayed on the plugin management page. |
| `notice` | string | `""` | No | Plugin notice. Automatically shown in a popup on first plugin open; "Got it" or "Don't prompt again" suppresses it permanently, while "Remind later" shows it again on the next open. |
| `icon` | string | `icon.png` | No | Icon filename, relative to plugin root (recommended 128x128 PNG). |
| `mainClass` | string | `""` | Native Yes | **Native plugin entry class full class name** (e.g., `com.example.MainPlugin`). Host loads via `DexClassLoader` then instantiates with `loadClass(mainClass).newInstance() as PluginInterface`. Leave empty for Web/CUI plugins. |
| `updateUrl` | string | `""` | No | Plugin update page URL, displayed as metadata only; the host does not check for updates with it. |
| `apiLevel` | int | `21` | No | Minimum device Android API level (compared with `Build.VERSION.SDK_INT`; lower values are rejected at install). |
| `category` | string | `uncategorized` | No | Plugin category name, used for category display on the plugin management page (the default key is `uncategorized`, rendered as "Uncategorized" per language). |
| `sourceId` | string | `""` | No | Written by the host: the **source ID** this plugin was installed from (pairs with source management to record which repo/mirror it came from); empty for manually imported plugins. Generally maintained by the host, do not write manually. |
| `signature` | string | `""` | No | **Removed from the model/parser in 6.2.0**: writing this field is ignored, the host no longer reads or writes it. From 7.1.0 the install identity is the **TPK JAR v1 signing certificate**: an update must keep the same signer (a changed signer shows a strong warning, and an unsigned package cannot update a signed plugin); post-install file tampering is checked separately by the directory integrity fingerprint. |
| `uiType` | string | `native` | Yes | Frontend type: `native` (native View), `web` (WebView), `cui` (full-screen terminal). Determines the host's loading branch. |
| `entry` | string | `web/index.html` | Web Yes | Web plugin entry page (relative to plugin root, host loads with `file://<pluginDir>/<entry>`). Leave empty for CUI. Must point to an HTML page; correctly generated since v5.1.0 wizard, older plugins with `entry` pointing to script path need manual correction. |
| `permissions` | string | `""` | No | **Deprecated**. Since 7.1.0 it no longer participates in any allow or deny decision; it is only parsed for old plugins, and the wizard no longer generates it. Old values still accept either a comma-separated string or a JSON array. |
| `dependencies` | string | `""` | No | Dependency plugin ID list. **Both formats acceptable** (comma-separated string or JSON array). The host only logs missing items during install; it does not block install or startup. |
| `frontendConfig` | object | `{}`` | No | **Reserved field**. Read and written as JSON normally (parsing and serialization are both implemented), but the host has **no consumers** — filling it produces no behavior; not recommended for now. |

#### 12.3.3 Backend Configuration Fields

> Since v5.1.0, backend is unified to "startup command" mode (`backendStartCommand`); legacy language-based startup fields (`backendPort`/`backendEntry`/`backendBinary`/`backendPreCommand`, etc.) are no longer used in the new workflow, and are automatically converted to `backendStartCommand` by `migrateLegacyBackend()` when the plugin is loaded. The runtime environment is globally configured in "Backend Runtime Settings" on the "Manage" page. The wizard can configure `backendStartCommand`, `backendTimeout`, `backendHealthCheck` (since v5.5.0, wizard is streamlined, no longer provides "Backend Keep-Alive" input field).

| Field | Type | Default | Required | Detailed Description |
|-------|------|---------|----------|---------------------|
| `backend` | string | `""` | No | Backend type: `other` (unified startup command mode). Leave empty means no backend. Legacy values (`python`/`node`/`php`, etc.) are automatically migrated to `other` on loading. |
| `backendStartCommand` | string | `""` | web+backend Yes | **Startup command**: host executes with `sh -lc` in the plugin directory (dependency detection + start backend). Defaults to `sh scripts/start.sh` when empty. Host injects `$PORT`, `$PLUGIN_ID`, `$PLUGIN_DIR`, `$WORK_DIR`. |
| `backendStartEntry` | string | `scripts/start.sh` | No | Relative path of the startup script within the plugin directory. |
| `backendAutoStart` | boolean | `true` | No | Whether to auto-start the backend when opening the plugin. |
| `backendTimeout` | int | `30` | No | Backend ready wait timeout (seconds). Actual effective value is relaxed based on runtime environment (see 5.6): built-in Debian container always proot container → `max(backendTimeout, 120)` seconds; real Termux proot → `max(backendTimeout, 120)` seconds; real Termux native → `max(backendTimeout, 60)` seconds. |
| `backendHealthCheck` | string | `/health` | No | Health check endpoint path. Host polls this path and 200 response indicates readiness. |
| `backendMaxRetries` | int | `3` | No | **Reserved field**. Model declared, participates in JSON read/write, but host currently has no retry logic (prompts on failure, does not auto-retry). |
| `backendLogLevel` | string | `info` | No | **Reserved field**. Model declared, participates in JSON read/write, but host currently does not switch log level based on it (logs are fixed output, does not read this value). |
| `backendKeepAlive` | boolean | `false` | No | Whether to keep backend running after plugin closes. When `true`, host does not stop backend in onDestroy. |
| `backendEnv` | object | `{}`` | No | Read and written as JSON normally; the host injects it into the backend process environment (`ProcessBuilder` env): the **built-in Debian container (proot) inherits it and it takes effect**; **real Termux uses the `RUN_COMMAND` intent with no environment variable channel, so `backendEnv` does not pass through** — in that environment write the variables directly into `backendStartCommand` (e.g., `export KEY=value; ...`). |

> Legacy fields (**all are parsed** and drive `getInstallCommand()` / `getCheckCommand()` / `getBackendCommand()`, and are auto-migrated to `backendStartCommand` on load; not recommended for new plugins): `backendRuntime` (`termux`/`proot`), `backendPort`, `backendEntry`, `backendPreCommand`, `backendBinary`, `backendInstallCmd`, `backendCheckCmd`, `backendPhpDocRoot`, `backendJavaClass`, `backendJavaJar`, `backendArgs`.

#### 12.3.4 External Content Reception (openWith, New in v5.4.0)

`openWith` (intent relay) declares that this plugin can receive **text, links, files** passed from the system "Share / Open with other apps". After declaration, the plugin appears in the system share panel's "UIN Tool" entry and the in-app "Select Receiving Plugin" relay page. **Since v5.5.0, the wizard "Basic Information" page can directly configure** (toggle + receiver name + MIME type + text/link/file reception toggle).

```json
"openWith": {
    "enabled": true,
    "label": "Writing Assistant",
    "mimeTypes": "text/*,application/pdf",
    "acceptText": true,
    "acceptUrl": true,
    "acceptFile": true
}
```

| Field | Type | Default | Required | Detailed Description |
|-------|------|---------|----------|---------------------|
| `enabled` | boolean | `true` | No | Whether to enable receiving external content. When `false`, the plugin does not appear in the relay page or system share entry. |
| `label` | string | `""` | No | Display name in the relay page (empty uses plugin `name`). |
| `mimeTypes` | string | `""` | No | Supported file MIME types, **comma-separated string or JSON array both acceptable** (e.g., `"text/*,application/pdf"`; since v5.5.0, `parseStringList()` is compatible with both formats, old versions only recognized comma strings). Matching rules: rule `*/*` always matches; rule ending with `/*` (e.g., `text/*`) compares by type prefix (case-insensitive, rule value lowercased); otherwise exact match; passing empty MIME or empty rule list containing `*/*` means accepting any. |
| `acceptText` | boolean | `true` | No | Whether to accept plain text (`ACTION_SEND`'s `EXTRA_TEXT`). |
| `acceptUrl` | boolean | `true` | No | Whether to accept URLs/links (auto-identifies `http(s)`, `magnet:`, or `Patterns.WEB_URL`). |
| `acceptFile` | boolean | `true` | No | Whether to accept files (`content://` / `file://`, including `SEND_MULTIPLE` multi-select). |

**Matching rules**: The relay page first filters by "content type" (`file` / `text` / `url`) checking `enabled` and `accept*` toggles, then by MIME exact/wildcard matching (rule `*/*` always matches; `xxx/*` matches by category prefix, case-insensitive; otherwise exact match; passing empty MIME, empty rule list, or containing `*/*` means accepting any). The candidate list is always shown, even when only 1 plugin matches; when no matches, the relay page shows "No installed plugins can receive this content"; when multiple matches, displays a candidate list with **real-time search** (filtering by `label` / `pluginId` / `description`), user clicks to open.

**File landing**: Direct paths are preferred. After the user selects a plugin, the host resolves the real file behind the shared content first. When the current backend can see that file (the built-in proot mounts shared storage at the original path by default, and real Termux shares the host file system), the openData JSON receives the original path: `filePath` and `containerPath` are both that absolute path and `incomingName` is the original filename. Nothing is copied and no size limit applies, so the plugin edits the original file.
- **Copy fallback**: The host copies into the plugin directory's `.incoming/` only when it cannot resolve a real path for a `content://` item, the file sits in another app private directory, or the backend cannot see the path (real Termux with proot, or built-in proot with the shared-storage bind disabled). In that case `filePath` points to the copy and `containerPath` is `/plugins/<id>/.incoming/<filename>`.
- **Naming rule**: `<timestamp>_<sanitized original filename>`; illegal characters `\ / : * ? " < > |` and whitespace are uniformly replaced with `_`, max 120 characters retained, preventing same-name/path-character files from overwriting each other.
- The copy fallback handles at most 50 files. When copy fails (URI expired / no read permission), the corresponding file retains the original `uri` but has no `filePath` / `containerPath`. `.incoming/` **does not auto-clean**: Web plugins can call `deleteFile` with an absolute path under shared storage, or leave cleanup to the **backend process** (inside proot container: `rm -f /plugins/<id>/.incoming/*`); native plugins can use `getPluginDir()` to access and clean up themselves.

**openData JSON structure** (host injected, read-only by plugin):

| Top-level Field | Type | Description |
|-----------------|------|-------------|
| `kind` / `type` | string | Content type: `file` / `text` / `url` |
| `when` | long | Reception timestamp |
| `mime` | string | MIME declared by sender's intent (from `intent.type`); for `kind=file`, guesses by filename extension if not declared |
| `url` | string | Link when `kind=url` |
| `text` | string | Plain text when `kind=text`; when `kind=url`, if sender also attached `EXTRA_TEXT` along with the link, it is also included |
| `uri` / `name` | string | Original Uri (string) and display filename when `kind=file` |
| `filePath` | string | When `kind=file`, the absolute path the backend can see: the original path when direct access works, or the `.incoming/` copy path on fallback |
| `incomingName` / `containerPath` | string | Filename and backend-visible path: the original name and path when direct access works, or the `.incoming/` filename and container path on fallback (`kind=file`) |
| `files` | array | Array for multi-file (`SEND_MULTIPLE`), each item contains `uri` / `name` / `mime` / `filePath` / `incomingName` / `containerPath` |
| `streamCount` | int | File count (multi-select) |

> **"Text vs link" discrimination**: If the shared plain text is identified as a link (`Patterns.WEB_URL` full string match, or starts with `http://` / `https://` / `magnet:`), the host classifies it as `kind` / `type = url` and sets the `url` field to that text; otherwise classifies as `kind=text`. That is, "sharing a link" vs "sharing text" is automatically distinguished before entering the plugin.

**Reading methods**:
- **Web plugin**: Host injects `window.UINOpenData` (JSON string) and `window.getOpenData()` (equivalent function, returns JSON string) when WebView is created; both return `'{}'` when no data. Can also call `UINPlugin.getOpenData()` (`@JavascriptInterface`, equivalent return, returns `{}` when no data), then `JSON.parse()` to read.
- **Native plugin**: When the view is loaded, the host calls `PluginInterface.onHostEvent("host.open", Bundle)`, Bundle contains `instanceId`, `openDataJson` (JSON string, may be null), `multiInstanceEnabled`.
- Data is only passed with the **current session**, **not persisted**; re-opening the plugin (without new intent) returns `{}` from `getOpenData()`.

**Host-received Intent-filter list** (declared in `AndroidManifest.xml` by `PluginOpenDispatchActivity`):

| Action | MIME | Scenario |
|--------|------|----------|
| `ACTION_SEND` | `text/*` | Share plain text / link |
| `ACTION_SEND` | `*/*` | Share any single file |
| `ACTION_SEND_MULTIPLE` | `*/*` | Share multiple files |
| `ACTION_VIEW` | `*/*` (plus a second filter with bare `content` / `file` schemes and no MIME) | "Open with other apps" for any file |

**External apps directly invoking a plugin (not supported)**

`PluginHostActivity` is declared as `exported="false"`, so third-party apps cannot send an explicit intent to it. External apps dispatch content through `PluginOpenDispatchActivity` (`ACTION_SEND` / `ACTION_SEND_MULTIPLE` / `ACTION_VIEW`), and the relay page lets the user pick a plugin. The `plugin_id` / `instance_id` / `open_data` extras are for in-app use only.

#### 12.3.5 Resource Limit Fields

> **Reserved fields**: Model declared and participates in JSON read/write, but host currently does not enforce. Since v5.5.0, the development wizard **no longer provides** these input fields, nor writes them to wizard-generated plugin.json; they can still be retained when manually writing plugin.json.

| Field | Type | Default | Detailed Description |
|-------|------|---------|---------------------|
| `maxMemory` | int | `512` | Backend memory limit (MB, reserved, not currently enforced). |
| `maxCpuTime` | int | `60` | Backend CPU time limit (seconds, reserved, not currently enforced). |
| `maxConcurrentTasks` | int | `5` | Concurrent task limit (reserved, not currently enforced). |

#### 12.3.6 Minimum Configuration for Each Type

**Native Plugin**

```json
{
    "pluginId": "com.example.native",
    "name": "Native Example",
    "version": 1,
    "versionName": "1.0.0",
    "uiType": "native",
    "mainClass": "com.example.MainPlugin"
}
```

**Web Plugin (Without Backend)**

```json
{
    "pluginId": "com.example.web",
    "name": "Web Example",
    "version": 1,
    "versionName": "1.0.0",
    "uiType": "web",
    "entry": "web/index.html"
}
```

**Web Plugin (With Backend)**

```json
{
    "pluginId": "com.example.webapi",
    "name": "Web Backend Example",
    "version": 1,
    "versionName": "1.0.0",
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

**CUI Plugin**

```json
{
    "pluginId": "com.example.cui",
    "name": "CUI Example",
    "version": 1,
    "versionName": "1.0.0",
    "uiType": "cui",
    "entry": "",
    "backendPreCommand": "python3 scripts/script.py"
}
```

### 12.4 Export Built-in Templates (v4.5.0)

Click "**Export Template**" on the "Dev" page; the app copies built-in packaged plugins from `assets/test_plugins/` (bundled in both debug and release builds) to `/storage/emulated/0/UIN_Tool/templates/` and auto-generates a `README.txt` description. These templates can be directly imported for experience, covering CUI terminal, custom backend, Termux backend, full API test, native plugin, Web pure frontend, and other types.

> These test plugins are signed with the public test key `tools/test-keys/test-plugins-v2.jks` (see the README in that directory for the alias and password). That key is not an official trust anchor in either build type, so importing a test plugin asks for confirmation as an unknown signature. Only plugins signed with the official release certificate are treated as official.

> All built-in templates now use the current bridge API: toasts and alerts go through `UINPlugin.callHost('toast' / 'alert', ...)`, and permission probes go through `UINPlugin.checkPermission(...)`. They no longer call legacy methods such as `showToast` / `showAlert` / `checkCapability` / `hasPermission`.

> The template signing key has also changed. If an older built-in template is already installed, updating it shows a signer-changed prompt and requires confirmation once.

| Template File | Description |
|---------------|-------------|
| `com.example.cuitest.tpk` | CUI terminal plugin example (full-screen terminal executing scripts) |
| `com.example.othertest.tpk` | Custom backend plugin example (other mode, startup command launched) |
| `com.example.termuxtest.tpk` | Debian backend plugin example (Python backend) |
| `com.test.allapi.tpk` | Full API test plugin |
| `com.uin.compression.tpk` | File compression tool plugin example (Web + backend) |
| `NativeTestPlugin.tpk` | Native plugin example |
| `web_plugin_template.tpk` | Web pure frontend plugin template (no backend, no `plugin.dex`/`src/`) |

---

## XIII. Publishing to Plugin Repository

### 13.1 Repository Requirements

| Requirement | Description |
|-------------|-------------|
| Repository name | Recommended to be the plugin ID (e.g., `com.example.myplugin`) |
| Repository description | Recommended to be the plugin name |
| Index file | `source.json` at the repository root (the host fetches it using the source owner/repo/branch, cached for about 5 minutes) |
| Plugin entries | A `plugins` array with at least `pluginId`, `name`, `version`, `versionName`, and `tpkPath` |
| TPK location | `tpkPath` is relative to the repository root; the download URL is the source base URL plus `tpkPath` |
| Download size | Repository downloads include 512 MiB size checks; resumed responses with unknown length do not guarantee this cap for the final combined file |
| Icon | `iconPath` points to the icon (PNG); also provide `iconSha256` (lowercase hex) when possible. The host verifies the downloaded bytes and neither shows nor caches a mismatch |
| Repository visibility | Must be public |

> Note: the host **no longer pages through repositories one by one** — plugin lists come from **source indexes** (each source maintains its own `source.json`, which the host pulls and aggregates via `SourceIndexFetcher`, ~5-minute cache, entries carry official / community trust levels); only the app’s own update check calls the GitHub Releases API (`per_page=30`).

### 13.2 Publishing Steps

1. Create a public GitHub repository (it can live in the UIN-Tool-Plugins organization); the repository name is recommended to be the plugin ID
2. Upload the `.tpk` (for example `plugins/<pluginId>/<version>.tpk`)
3. Maintain the `plugins` array in `source.json` at the repository root with `pluginId`, `name`, `version`, `versionName`, `tpkPath`, `iconPath`, and related fields
4. Add the repository as a source in Manage > Plugin Sources (or submit it to the official or community source)
5. For a new release, increment `version` and update `tpkPath`; the host compares `version` to detect updates
6. GitHub Release tags and assets are used only for the **app's own** update check and do not participate in plugin distribution

---

## XIV. Terminal Features

### 14.1 Overview

UIN Tool includes a complete terminal environment; core engine is based on the built-in Debian container (proot).

### 14.2 Terminal Features

| Feature | Description |
|---------|-------------|
| Shell | Default bash; zsh, fish, etc. need `apt install` to install |
| Package Manager | `apt`/`dpkg` (Debian's package management, standard Debian repositories) |
| Development Tools | gcc, clang, make, git |
| Script Languages | Python, Node.js, Ruby, etc. (install with `apt install`) |
| Network Tools | curl, wget, openssh |
| Multi-Session | Multiple terminal sessions running simultaneously |

Terminal environment variables (built-in PRoot container, see `ProotRuntime`): `HOME=/root`, `PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin`, etc.; the rootfs is mounted inside the app private directory, and the session is owned by `SimpleTerminalActivity`, so page destruction/recreation does not interrupt it. **Note**: `HOME=/data/data/com.UIN.Tool/files/home`, `PREFIX=.../files/usr`, `PATH=$PREFIX/bin` are legacy variables of the **external Termux** backend and are not used by the built-in terminal.

### 14.3 Common Commands

```bash
# Update package sources (Debian repository)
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

---

## XV. UI Personalization Development

### 15.1 Color System

```kotlin
val uiConfig = UIConfig.getInstance()

// Get color
val primaryColor = uiConfig.getPrimaryColor()
val textPrimaryColor = uiConfig.getTextPrimaryColor()

// Update color
uiConfig.updateColor("primary", "#FF1A3A4A")

// Save configuration
uiConfig.saveConfig()
```

### 15.2 Color Configuration Items

| Category | Color Items |
|----------|-------------|
| Primary Colors | primary, primary_dark, primary_light, accent |
| Auxiliary Colors | success, warning, error, info |
| Text Colors | text_primary, text_secondary, text_hint, text_primary_inverse |
| Background Colors | background, surface, surface_variant |
| Border Colors | divider, glass_background, disabled |
| System bars / navigation | status_bar, navigation_bar, nav_selected, nav_unselected |

### 15.3 Shape Configuration

```kotlin
// Get corner radius
val cornerRadius = uiConfig.getCardCornerRadius()
val buttonRadius = uiConfig.getButtonCornerRadius()

// Update corner radius
uiConfig.updateShape("cardCornerRadius", 16)
uiConfig.updateShape("buttonCornerRadius", 12)
```

### 15.4 Effects and Skin Configuration (Updated in v8.3.0)

| Effect | Description |
|--------|-------------|
| Skin | Default (Material 3), Neumorphism, Miuix (experimental) and Liquid Glass are four peers; selecting one switches the whole app. Miuix and Liquid Glass inherit the current palette and effects on first entry, then save independent settings (Liquid Glass new in v8.3.0) |
| Gradient Background | Global gradient background, supports single/multi-select modes and 6-direction settings (new in v5.3.0) |
| Glass Effect | Frosted glass texture UI components (semi-transparent background, no border, no shadow) |
| Neumorphism Style | Soft concave-convex light-shadow effect UI components (new in v5.6.0, mutually exclusive with glass effect) |
| Ripple Effect | Click ripple feedback toggle |
| Translucent Effect Transparency | Glass effect / Neumorphism effect alpha transparency adjustment (new in v5.6.0) |

**Skin switching (updated in v8.3.0)**:

- The entry is "Manage" > "UI Personalization" > "Style". Four style cards are shown side by side; selecting one switches the whole app and the four are mutually exclusive
- Default / Neumorphism / Miuix / Liquid Glass each keep their own configuration (colours, shapes, fonts and so on), so switching never overwrites another style; language, tab order, widgets and gradient are global and follow the switch
- **Miuix and Liquid Glass are form skins, not fixed palettes**: they inherit the current palette and effects on first entry, then restore their own settings; global light/dark mode and gradient remain shared
- Miuix form language includes a centred large-title top bar that collapses on scroll, capsule buttons, squircle cards and dialogs, larger type, press-to-sink feedback, elastic overscroll, pull-to-refresh and a fast scrollbar
- Liquid Glass includes backdrop sampling, capsule buttons, 24dp cards, 28dp dialogs, 16dp fields and a 1dp highlight edge; Android 12 adds blur, Android 13 adds refraction, and Android 11 or below uses translucent theme colours. Disabling the glass effect stops backdrop sampling
- Liquid Glass uses a versioned shape preset so future preset updates can migrate saved shape settings
- The legacy `enableMiuix` / `enableNeumorphism` switches remain compatible: turning one on selects the matching style, and the settings page keeps them mutually exclusive
- The system navigation bar follows the page background by default; the custom `navigation_bar` colour is used only when the user has explicitly changed it

### 15.5 Multilingual Support (New in v5.6.0)

Supports directly switching display language within the app (Chinese/English, etc.) without changing the system language. Language configuration participates in save/reset/export/import.

---

## XVI. Debugging Tips

### 16.1 Log Output

Native plugin:

```kotlin
import com.UIN.Tool.log.Logger

Logger.i("TAG", "Info")
Logger.e("TAG", "Error", exception)
```

Web plugin:

```javascript
UINPlugin.callHost('log', 'Debug info');
console.log('Console output');
```

Backend Python:

```python
print("Debug info")
```

### 16.2 Viewing Runtime Logs

· View in "Manage" > "Development Tools" (includes runtime logs and developer options)
· Crash logs are auto-saved; the next time you open the app, it automatically jumps to this page
· Log location: /storage/emulated/0/UIN_Tool/logs/

### 16.3 WebView Remote Debugging

1. Open chrome://inspect in Chrome browser
2. Select the target device and WebView page to set breakpoints and inspect console / network

> **Note**: this app does **not** enable `setWebContentsDebuggingEnabled`, so standard chrome://inspect currently **cannot discover** this app’s WebView. To debug plugin pages prefer the **logcat source** in "Manage" > "Runtime Logs" (it captures exceptions libraries write straight to logcat).

---

## XVII. FAQ

### 17.1 Q1-Q15

Q1: Plugin import fails?

Possible reasons: file is not a valid .tpk format, missing plugin.json, JSON format error, signature verification failed.

Q2: Native plugin compilation fails?

Current status: native plugin compilation is temporarily disabled. It is recommended to use Web plugins instead.

Q3: Web plugin changes not taking effect?

After modifying HTML/CSS/JS in a Web plugin, close and reopen the plugin; no recompilation needed.

Q4: Plugin cannot call host permissions?

Since 7.1.0 plugins no longer declare permissions. When a plugin needs a system permission, the host raises the system runtime permission dialog; you can also view and request the host app own permissions in "Manage" > "App permissions".

Q5: How to debug plugins?

Use Logger to output logs and view them in "Manage" > "Runtime Logs" (including the logcat source). This app does not enable WebView remote debugging, so chrome://inspect cannot discover plugin pages.

Q6: Where is plugin data stored?

Data is stored in /storage/emulated/0/UIN_Tool/plugins/{pluginId}/data/ directory, KV data is stored in SharedPreferences.

Q7: Will updating a plugin lose data?

No. The data/ directory is automatically preserved when updating plugins, user data is not lost.

Q8: Is plugin permission status persisted?

There is no separate plugin permission status any more. Declarative plugin permissions are removed, and what a plugin can use depends only on whether the host already holds the matching Android system permission.

Q9: What APIs do Web plugins support?

Supports 170+ APIs, covering storage, files, network, device info, sensors, system operations, permissions, etc.

Q10: How to export plugin data?

Web plugins can use UINPlugin.exportData() to export all data as JSON format.

Q11: How to clear plugin data?

Web plugins can use UINPlugin.clearStorage() and UINPlugin.clearCache().

Q12: How to reset plugin permissions?

There is nothing left to reset. Since 7.1.0 declarative permissions are removed, and the old interfaces (`getPermissionState` / `setPermissionState` / `clearPermissionState` and so on) only remain for compatibility and no longer take effect. To revoke a system permission, change the host app permission in the system settings.

Q13: How do CUI plugin scripts get the plugin ID and directory?

The host injects `PLUGIN_ID`, `PLUGIN_DIR` and `WORK_DIR` automatically (plus `PORT` when a backend exists), so scripts can use them directly. Export them in the startup command only to override the values.

Q14: How to export built-in plugin templates?

Click "Export Template" on the "Dev" page; the 7 built-in packaged plugins will be copied to `/storage/emulated/0/UIN_Tool/templates/`, and a README.txt will be generated.

Q15: Export template keeps showing "Exporting..."?

This issue existed in older versions, fixed in v4.5.0: export now runs on a background thread, automatically resetting state when complete.

---

## XVIII. Best Practices

### 18.1 Naming Conventions

· Plugin ID: Reverse domain name, e.g., com.example.myplugin
· Class name: PascalCase, e.g., MainPlugin
· Package name: Consistent with plugin ID

### 18.2 Performance Optimization

· Avoid time-consuming operations in onCreateView
· Use coroutines for async tasks
· Web plugins optimize images and CSS selectors
· Stop sensors promptly after use

### 18.3 Data Storage Best Practices

· Use setStorageJSON for complex data structures
· Regularly clean up cache data
· Do not store sensitive data in plaintext
· Use exportData and importData to backup user data
· Pay attention to data compatibility when upgrading plugin versions

### 18.4 Security

· Do not store sensitive information in plaintext
· Validate input data
· Use HTTPS
· Validate file paths to prevent directory traversal

### 18.5 Version Management

· Use semantic versioning
· Maintain the correct `version` and `tpkPath` in `source.json`

---

## XIX. File Manager

The file manager is a built-in file page opened from the File entry in the sidebar. It supports dual panes, browsing inside archives, a recycle bin, remote FTP and HTTP, background tasks, and several built-in viewers. This chapter describes actual behavior; plugin APIs are covered in earlier chapters.

### 19.1 Layout and Navigation

- **Top bar**: the menu button opens the sidebar. The title shows the full path of the active pane; tap it to jump to a path, long-press to copy the path.
- **Top-right menu**: refresh, search, filter, sort by, add or remove bookmark, set as home, swap panes, settings, exit the file manager.
- **Bottom bar**: back, forward, new, sync (sync the current pane to the other pane), up one level. In multi-select mode it switches to select all, invert selection, exit selection, and select same type.
- **Sidebar**: three sections — Storage (an internal storage card with used and total), Open (editor, terminal, extract installed packages), and Manage (background tasks, recycle bin, settings, remote management).
- **Dual panes**: the default layout can be single or dual pane. The divider ratio can be fixed, variable (remembered after dragging), or default (reset on every entry).
- **Single pane**: the back key can go up one level first or exit directly, and the last directory can be remembered.
- **Root scope**: Settings offers Root scope with Internal storage or `/`. Restricted `Android/data` and `Android/obb` are read directly through an equivalent path, and when `/`, `/data`, or `/data/app` cannot list its first level, the tree is rebuilt from mount points and installed package paths so known subdirectories stay browsable.

### 19.2 Browsing, Sorting, and Filtering

- **Sorting**: by name, size, date, or type, with ascending or descending order and directories first. Sorting can apply to the current folder only.
- **Filter bar**: filters the current pane only and applies as you type, without recursion. Plain text matches by name, `/pattern/` uses a regular expression, and a leading `!` inverts the match.
- **Search**: optional subfolder recursion, case sensitivity, regular expressions, file content matching, and minimum or maximum byte size. The result count can be capped or unlimited. The result panel offers Search in results, which filters by **name only**.
- **Hidden entries**: system hidden entries (dot-prefixed) and manually hidden entries (from the long-press menu) are controlled separately.
- **Bookmarks and history**: the menu adds or removes a bookmark for the current folder; bookmarks and visit history live in the sheet opened by swiping up from the bottom bar, grouped together.

### 19.3 File Operations

- **Action menu**: long-press a file or folder to open it. Actions include copy, move, delete, rename, properties, select, share, open with, compare, hide, and bookmark, plus compress, extract, and add to archive when the file type allows.
- **Copy and move**: in dual-pane mode a short tap sends the selection straight to the current folder of the other pane. When there is a single pane, the other pane is not writable, both panes show the same folder, or the other pane is inside an archive, the app falls back to pick up, navigate to the target folder, then paste, with a paste button at the bottom right. A long press always picks up.
- **Batch rename**: use a template (`#p` stem, `#e` extension, `#n` number, `#z` padded number, `#f` full name, `##` literal hash) or find and replace (with regular expressions and `$1` capture groups), and optionally change case. A preview runs first; empty names, slashes, duplicates, and existing names are rejected.
- **Properties**: name, parent folder, type, size, modified time, and MIME. Long-press any row to copy that value. Text files also show line and character counts.
- **Overwrite backup**: when enabled, a file that would be overwritten is copied to the recycle bin first, keeping the latest 200 copies within a 2 GB total limit.

### 19.4 Recycle Bin

- Enabled by default. Deleted files go to `/sdcard/UIN_Tool/trash/deleted/<id>/` instead of disappearing.
- The limit is **500 items / 4 GB**; the oldest items are removed first when the limit is exceeded.
- Supports restore (under a new name if the original path is taken), permanent delete, and emptying the bin, including overwrite backups.
- When the recycle bin is disabled, delete becomes permanent by default; items already in the bin can still be restored.

### 19.5 Archives and Extraction

- **Writable formats**: zip (password, splitting, and appending entries to an existing archive) and 7z (password and encrypted file names; new archives only, existing 7z archives cannot be modified).
- **Read-only formats**: rar and the tar family (`.tar`, `.gz`, `.bz2`, `.xz`, `.zst`).
- Opening an archive enters **in-archive browsing**. Text entries can be opened in the built-in editor and written back to the original archive, optionally keeping a `.bak` copy first. Encrypted archives require a password.
- **Extraction target**: the other pane, a new folder, or a custom directory. Timestamps can be preserved, and the source archive can be deleted after extraction.
- Nested archives cannot be entered directly; extract the outer archive first.

### 19.6 Remote Management

- Two independent services, FTP and HTTP. Each can be started and stopped, with its own port, shared directory, account, and password. An empty shared directory defaults to `UIN_Tool/share`, not the whole internal storage.
- If no account or password is set, the app generates a random password before starting and shows it once; the UI also warns that FTP/HTTP transmit credentials in plaintext.
- **HTTP**: browse folders, download files (with `Range` support, so video seeking works), select items and download them as a zip, create folders, and upload through a web form.
- **FTP**: connect with an FTP client on a computer.
- A persistent notification appears while a service runs, and the connection log is always available.

### 19.7 Task Center

- Long-running copy, move, compress, and extract operations can be sent to the background.
- The background tasks list in the sidebar shows running operations with progress and a cancel action.
- Completion and failure are reported; name conflicts are asked one by one.

### 19.8 File Comparison

- Compare two files, two folders, or two archives.
- **Modes**: FAST (size and time), NORMAL (block checksums), EXACT (byte by byte or hash). Very large files are protected by a budget and produce a warning.
- **Text view**: differences only, ignore case, ignore whitespace, and jump to the previous or next difference.
- **Folder comparison**: lists identical, differing, left-only, and right-only files.
- **Archive comparison**: compares entry content hashes; encrypted archives must be opened with a password first.

### 19.9 Built-in Viewers and Open With

- **Markdown**: rendered in the built-in reader; a `.md` file on disk opens directly.
- **Images**: pinch zoom, double-tap zoom, left and right paging within the folder, EXIF orientation, and GIF or animated playback.
- **Fonts**: preview family and style, browse glyphs by code point, and jump to a code point.
- **Keystore**: view JKS, PKCS12, and BKS, and convert between formats.
- **Hex**: page through and edit binary content.
- **APK**: package name, version, SDK levels, permissions, signing certificate, and verification result. Extract installed packages from the sidebar.
- **Open with**: long-press and choose Open with to use a built-in viewer, the built-in editor, locate in the file manager, hand the file to a plugin, or pass it to a Linux graphical app in the container. Long-press a plugin or Linux app row to make it the suffix default; Open-with management adjusts candidates and defaults.

### 19.10 Settings

| Group | Items |
|-------|-------|
| Browse | Default start directory, default layout (single or dual pane), pane ratio, default sort and order, row density, search result limit, show system hidden entries, show manually hidden entries, multi-line file names, recycle bin, overwrite backup |
| Back | Back key behavior (go up first or exit directly), remember last directory |
| Misc | Root scope (internal storage or root `/`), read-only archive hint, `.bak` backup before writing, clear cache |
| Extraction | Speed level, keep timestamps, extraction target, delete source archive after extraction (set in the extraction dialog) |

---

## XX. Graphical Plugin Development (Xvfb + VNC)

Since v8.0.0 the host ships a graphical session capability: Xvfb inside the container provides a virtual display, x11vnc turns it into VNC, and the built-in viewer shows it. Plugins never start X and never need a VNC client.

### 20.1 Layers

| Layer | Location | Responsibility |
|-------|----------|----------------|
| Session engine | `gui/GuiSessionManager.kt` | Backend selection, package install, display/port allocation, process launch, state and progress |
| Script generation | `gui/GuiScripts.kt` + `assets/gui/*.sh` | Builds install / session / app-list scripts and fills placeholders |
| RFB client | `gui/vnc/RfbClient.kt`, `VncConnection.kt` | Handshake, frame decoding, input sending, reconnect |
| Viewer | `ui/screen/gui/` | Compose page, gestures, toolbar, trackpad, clipboard |
| Plugin bridge | `x11()` in `plugin/PluginJSInterface.kt` | Turns `callHost('x11', ...)` into `GuiSessionManager` calls |

Key constraints:

- Only one active session at a time; starting a new one replaces the old one.
- Leaving the viewer does not end the session; `GuiSessionService` keeps it alive as a foreground service.
- VNC listens on loopback only and has no password; plugins neither receive nor need one.
- Input messages go through the single `rfb-writer-<port>` thread; never write to the socket from Compose's main thread.

### 20.2 Session State Machine

`GuiSessionState` flows as:

```
Idle → Preparing → Ready → Exited
                 ↘ Failed
```

- During `Preparing`, `GuiSessionManager.progress` streams install/startup output and the launcher shows it line by line.
- `Ready` carries a `GuiSession` (id, display, port, backend, mode, size, command).
- `Exited` / `Failed` carry an exit code or error plus the log tail; the viewer shows them in place instead of jumping back.
- `GuiSessionManager.restart(context)` reuses the last request; plugins use `attach` to return to the current session.

### 20.3 Scripts and Installation Rules

All scripts live in `app/src/main/assets/gui/` and must be POSIX `sh`, not bash:

| File | Purpose |
|------|---------|
| `provision_builtin.sh` | Debian / proot-distro: rewrite sources, `apt-get update`, pre-fix dpkg, install graphical packages |
| `provision_termux.sh` | Termux local: `pkg install x11-repo`, Xvfb, x11vnc, openbox, xterm |
| `session.sh` | Start Xvfb and x11vnc, wait for the port, run `__MAIN_COMMAND_BLOCK__`, clean up on exit |
| `list_apps.sh` | Read `.desktop` files and print them separated by `@@FILE` |
| `install_desktop.sh` | Install a full desktop (XFCE / LXDE) |

`GuiScripts.session()` replaces `__PROVISION_SCRIPT__`, `__DISPLAY__`, `__PORT__`, `__WIDTH__`, `__HEIGHT__` and `__MAIN_COMMAND_BLOCK__`. In desktop mode the main block prefers an installed XFCE / LXDE, falls back to openbox, and degrades to "wait for X" when no window manager exists.

`session.sh` writes `DISPLAY` and `XDG_RUNTIME_DIR` to `${TMPDIR:-/tmp}/.uin-session-env-<display>`, and desktop mode also appends `DBUS_SESSION_BUS_ADDRESS`, `XDG_CURRENT_DESKTOP` and friends. `GuiScripts.appInSession()` sources that snapshot before starting a program, so programs opened from the program panel share the same display and session bus instead of exiting immediately when no bus is found.

The built-in container launches through `ProotRuntime` and must enable link2symlink (`-l` + `PROOT_L2S_DIR=<rootfs>/.l2s`); otherwise dpkg fails in app-private storage because `link(2)` is denied. Termux backends dispatch scripts through `SharedSupervisor`; `termux_proot` containers are managed by proot-distro.

Full desktops (XFCE / LXDE) also idempotently add `adwaita-icon-theme`, `hicolor-icon-theme`, `librsvg2-common`, `shared-mime-info` and `dbus-x11` during provisioning, then rebuild the gdk-pixbuf loader and mime caches (installing `libgdk-pixbuf2.0-bin` when `gdk-pixbuf-query-loaders` is missing). Without them `xfce4-panel` logs `Could not load a pixbuf from icon theme`, libwnck hits an assertion and the process aborts, which users see as a black desktop. Before launching, the session exports `XDG_CURRENT_DESKTOP` / `XDG_SESSION_TYPE=x11` / `DESKTOP_SESSION` and starts a session bus through `dbus-launch` (without it xfce4-session logs `org.a11y.Bus` / ConsoleKit warnings), and disables the xfwm4 compositor via `xfconf-query` because it is unusable under Xvfb. Desktop stdout and stderr go to `$logdir/uin-desktop.log`; if the process exits within 15 seconds or returns non-zero, the session prints the tail of that log and falls back to Openbox.

### 20.4 Calling from a Plugin

See [11.12 Graphical Session API (x11)](#1112-graphical-session-api-x11) for the full field and callback reference. Minimal example:

```javascript
UINPlugin.callHost('x11', JSON.stringify({
    action: 'open',
    mode: 'app',                 // app | desktop
    command: 'gimp $1',          // $1 is replaced with the quoted file path
    file: '/storage/emulated/0/a.png',
    width: 1280, height: 800,
    backend: 'builtin',          // optional; follows the global setting
    callbackId: 'x11-1'
}));

window.UINPluginCallbacks = window.UINPluginCallbacks || {};
window.UINPluginCallbacks['x11-1'] = function (json) {
    const r = JSON.parse(json);
    // First: { ok, sessionId, port, display, mode, backend }
    // Later: { event: 'exited' | 'failed' | 'stopped', ... }
};
```

- Five actions: `open` / `attach` / `stop` / `list` / `install`.
- After a successful `open` the host opens the viewer itself; the plugin does not navigate.
- `install` only installs packages and does not start a session, which is useful for warming up on first run.
- Native plugins have no `callHost`; use a Web plugin shell, or call `GuiSessionManager` directly (not recommended, since lifecycle handling is on you).

### 20.5 Adding a Desktop Environment

Adding a desktop environment takes three steps:

1. Add an enum value with an `id` to `GuiDesktopProfile`.
2. Add the Debian and Termux package names in `GuiScripts.installDesktop()`.
3. Add the start command to `startCommand` in `GuiScripts.session()`.

Notes:

- The start command must block until the desktop exits (`startxfce4` and `startlxde` do); do not background it and return, or the script will tear down X immediately.
- A running desktop writes `${TMPDIR:-/tmp}/.uin-de-<display>`; `appInSession` sees that marker and does not add openbox, avoiding a fight over window borders.
- Both markers and `.uin-wm-<display>` live in `TMPDIR`, so they expire naturally when the container restarts.
- Every backend supports full desktops: Termux local uses `pkg`, while the built-in container and `termux_proot` use `apt` inside the container (so proot needs a Debian / Ubuntu based rootfs). When adding a desktop environment, make sure the backend provides its start command (`startxfce4` / `startlxde`); the session script detects it and falls back to Openbox when missing.

### 20.6 Debugging

- Log tags: `GuiSessionManager` (lifecycle) and `GuiExec` (script output).
- Full script logs for the built-in backend are in `cacheDir/gui/*.log`; Termux backends write `/storage/emulated/0/UIN_Tool/.uin/logs/backend_<key>.log`.
- The host allocates the port; use the `port` from the callback and never hard-code 5900.
- `VncConnection` reconnects automatically (up to 12 times, backing off 400/800/1500/3000 ms); `retryNow()` forces an immediate retry.
- Common failures: container not initialised (`container_not_ready`), Termux permission missing (`supervisor_not_ready`), interrupted dpkg (the log contains `dpkg was interrupted`, and the launcher/viewer offers a fix entry).
- A program from the program panel that fails to start: the viewer checks whether it exits non-zero within 1.5 s and shows the first lines of the output in a hint at the bottom; the full log tag is `GuiExec` with an `[app:<name>]` prefix.
- App lists and installed desktops are cached in memory per backend; switching Termux backends renders the cache first and only re-reads when it is empty or you tap Refresh.

---

## XXI. Technical Support

### 21.1 Contact Information

| Channel | Contact Info |
|---------|-------------|
| Email | undefinedinvalidnull@outlook.com |
| GitHub | https://github.com/Undefined-Invalid-Null/UIN-Tool |
| Plugin Repository | https://github.com/UIN-Tool-Plugins |
| QQ Group | 511875883 |

---

Document Information

| Item | Info |
|------|------|
| Document Version | 8.3.0 |
| Corresponding App Version | v8.3.0 (Build 32) |
| Last Updated | December 13, 2026 |

---

© 2026 UIN Team. All Rights Reserved.
