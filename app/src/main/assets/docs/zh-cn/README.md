# UIN Tool 开发文档

## 版本信息

| 项目 | 信息 |
|------|------|
| 文档版本 | 8.3.0 |
| 对应应用版本 | v8.3.0 (Build 32) |
| 最后更新 | 2026年12月13日 |

> **签名变更（7.0.0 起）**：本版改用新的签名密钥。从旧版覆盖安装会被系统拒绝（提示「应用未安装」或签名不一致），请先卸载旧版再安装；卸载会清除应用数据，请提前备份。

---

## 📑 目录

### 一、快速开始
- [1.1 创建插件](#11-创建插件)
- [1.2 配置插件信息](#12-配置插件信息)
- [1.3 编写代码](#13-编写代码)
- [1.4 编译与打包](#14-编译与打包)
- [1.5 导入运行](#15-导入运行)

### 二、插件类型
- [2.1 对比表格](#21-对比表格)
- [2.2 如何选择](#22-如何选择)

### 三、原生插件开发
- [3.1 基本结构](#31-基本结构)
- [3.2 宿主控件（UinViews）](#32-宿主控件uinviews)
- [3.3 布局示例](#33-布局示例)
- [3.4 访问插件资源](#34-访问插件资源)
- [3.5 插件数据存储 API](#35-插件数据存储-api)

### 四、Web 插件开发（无后端）
- [4.1 目录结构](#41-目录结构)
- [4.2 plugin.json 配置](#42-pluginjson-配置)
- [4.3 HTML 模板示例](#43-html-模板示例)
- [4.4 JavaScript 示例](#44-javascript-示例)
- [4.5 宿主主题同步（CSS 变量）](#45-宿主主题同步css-变量---uin)

### 五、Web 插件开发（带后端）
- [5.1 概述](#51-概述)
- [5.2 后端运行设置（全局）](#52-后端运行设置全局)
  - [5.2.1 后端实现](#521-后端实现)
  - [5.2.2 后端环境（仅实体 Termux）](#522-后端环境仅实体-termux)
  - [5.2.3 空闲自动回收](#523-空闲自动回收)
  - [5.2.4 实体 Termux 初始化命令](#524-实体-termux-初始化命令)
  - [5.2.5 实体 Termux 共享 Supervisor](#525-实体-termux-共享-supervisor)
  - [5.2.6 运行环境如何被使用](#526-运行环境如何被使用)
- [5.3 启动命令与后端文件](#53-启动命令与后端文件)
- [5.4 plugin.json 配置](#54-pluginjson-配置)
- [5.5 前端与后端通信](#55-前端与后端通信)
- [5.6 后端 API 规范](#56-后端-api-规范)

### 六、CUI 终端插件开发（v4.5.0 新增）
- [6.1 CUI 插件是什么](#61-cui-插件是什么)
- [6.2 目录结构与 plugin.json](#62-目录结构与-pluginjson)
- [6.3 创建 CUI 插件（向导）](#63-创建-cui-插件向导)
- [6.4 终端脚本开发](#64-终端脚本开发)
- [6.5 运行流程与生命周期](#65-运行流程与生命周期)
- [6.6 CUI 与后端/Proot 的关系](#66-cui-与后端proot-的关系)

### 七、插件数据持久化存储（v4.4.0 新增）
- [7.1 概述](#71-概述)
- [7.2 数据目录结构](#72-数据目录结构)
- [7.3 Web 插件存储 API](#73-web-插件存储-api)
- [7.4 原生插件存储 API](#74-原生插件存储-api)
- [7.5 数据迁移](#75-数据迁移)
- [7.6 数据版本管理](#76-数据版本管理)

### 八、插件安全模型（7.1.0 起）
- [8.1 声明式权限已删除](#81-声明式权限已删除)
- [8.2 宿主保留的安全措施](#82-宿主保留的安全措施)
- [8.3 桥方法与系统权限](#83-桥方法与系统权限)
- [8.4 风险提示](#84-风险提示)

### 九、插件说明功能
- [9.1 概述](#91-概述)
- [9.2 配置方法](#92-配置方法)
- [9.3 用户交互](#93-用户交互)

### 十、PluginInterface 接口详解
- [10.1 方法说明](#101-方法说明)
- [10.2 完整实现示例](#102-完整实现示例)
- [10.3 插件多开（v5.4.0 新增）](#103-插件多开v540-新增)

### 十一、JavaScript API 完整参考（v4.5.0）
- [11.1 基础 API](#111-基础-api)
- [11.2 存储 API](#112-存储-api)
- [11.3 文件系统 API](#113-文件系统-api)
- [11.4 网络请求 API](#114-网络请求-api)
- [11.5 设备信息 API](#115-设备信息-api)
- [11.6 传感器 API](#116-传感器-api)
- [11.7 系统 API](#117-系统-api)
- [11.8 系统权限 API](#118-系统权限-api)
- [11.9 后端通信 API](#119-后端通信-api)
- [11.10 数据统计 API](#1110-数据统计-api)
- [11.11 位置与事件 API](#1111-位置与事件-api)

- [11.12 图形会话 API（x11）](#1112-图形会话-apix11)

### 十二、打包与导入
- [12.1 打包方式](#121-打包方式)
- [12.2 文件结构](#122-文件结构)
- [12.3 plugin.json 完整字段](#123-pluginjson-完整字段)
  - [12.3.4 外部内容接收（openWith）](#1234-外部内容接收openwithv540-新增)
- [12.4 导出内置模板](#124-导出内置模板v450)

### 十三、发布到插件仓库
- [13.1 仓库要求](#131-仓库要求)
- [13.2 发布步骤](#132-发布步骤)

### 十四、终端功能
- [14.1 概述](#141-概述)
- [14.2 终端特性](#142-终端特性)
- [14.3 常用命令](#143-常用命令)

### 十五、UI 个性化开发
- [15.1 颜色系统](#151-颜色系统)
- [15.2 颜色配置项](#152-颜色配置项)
- [15.3 形状配置](#153-形状配置)
- [15.4 特效与皮肤配置](#154-特效与皮肤配置v820-更新)
- [15.5 多语言支持](#155-多语言支持v560-新增)

### 十六、调试技巧
- [16.1 日志输出](#161-日志输出)
- [16.2 查看运行日志](#162-查看运行日志)
- [16.3 WebView 远程调试](#163-webview-远程调试)

### 十七、常见问题
- [17.1 Q1-Q15](#171-q1-q15)

### 十八、最佳实践
- [18.1 命名规范](#181-命名规范)
- [18.2 性能优化](#182-性能优化)
- [18.3 数据存储最佳实践](#183-数据存储最佳实践)
- [18.4 安全性](#184-安全性)
- [18.5 版本管理](#185-版本管理)

### 十九、文件管理器
- [19.1 界面与导航](#191-界面与导航)
- [19.2 浏览、排序与过滤](#192-浏览排序与过滤)
- [19.3 文件操作](#193-文件操作)
- [19.4 回收站](#194-回收站)
- [19.5 压缩包与解压](#195-压缩包与解压)
- [19.6 远程管理](#196-远程管理)
- [19.7 任务中心](#197-任务中心)
- [19.8 文件对比](#198-文件对比)
- [19.9 内置查看器与打开方式](#199-内置查看器与打开方式)
- [19.10 设置项](#1910-设置项)

### 二十、图形插件开发（Xvfb + VNC）
- [20.1 分层结构](#201-分层结构)
- [20.2 会话状态机](#202-会话状态机)
- [20.3 脚本与安装约定](#203-脚本与安装约定)
- [20.4 插件调用](#204-插件调用)
- [20.5 扩展桌面环境](#205-扩展桌面环境)
- [20.6 调试与排查](#206-调试与排查)

### 二十一、技术支持
- [21.1 联系方式](#211-联系方式)

---

## 一、快速开始

### 1.1 创建插件

1. 打开 UIN Tool App
2. 点击底部导航栏的「**开发**」标签
3. 点击「**创建插件**」按钮
4. 选择前端类型：
   - **原生 UI**：Android View 原生界面
   - **纯 WebView**：仅 HTML/CSS/JS，无后端
   - **WebView + 后端**：HTML/CSS/JS + 后端服务
   - **CUI 终端**：全屏终端中运行脚本（v4.5.0 新增）
5. 如选择「WebView + 后端」，向导中填写**后端启动命令**（默认 `sh scripts/start.sh`），后端运行环境在「管理」页的「后端运行设置」中全局配置（内置 Debian 容器 / 实体 Termux）
6. 按照向导完成配置

### 1.2 配置插件信息

向导「基本信息」页可配置以下字段（`plugin.json` 中均有对应字段）：

| 字段 | 说明 | 示例 | 必填 |
|------|------|------|------|
| 插件ID | 唯一标识符，域名倒序格式 | com.example.myplugin | ✅ |
| 插件名称 | 在列表中显示的名称 | 我的插件 | ✅ |
| 作者 | 开发者名称 | 张三 | ❌ |
| 描述 | 插件功能说明 | 这是一个示例插件 | ❌ |
| 插件说明 | 首次打开显示的说明（notice） | 欢迎使用！ | ❌ |
| 版本号 | 数字版本，用于版本比较 | 1 | ✅ |
| 版本名 | 显示版本号 | 1.0.0 | ✅ |
| 主类名 | 入口类的完整路径（原生插件） | com.example.MainPlugin | ✅ |
| 入口文件 | Web 插件入口（Web 插件） | web/index.html | ✅ |
| 权限 | 已删除；字段仅兼容旧插件 | — | ❌ |
| 最低宿主版本 | 最低宿主版本号 | 1 | ❌ |
| 分类 | 插件分类名 | 工具 | ❌ |
| 更新地址 | 插件更新检测地址 | https://.../plugin.json | ❌ |
| 后端启动命令 | Web+后端 插件的启动命令（`sh -lc` 执行） | sh scripts/start.sh | Web+后端✅ |
| 后端超时 | 后端就绪等待超时（秒） | 30 | ❌ |
| 健康检查路径 | 后端就绪探测端点 | /health | ❌ |
| 接收外部内容 | 是否出现在系统分享 / 「用其他应用打开」选择中（openWith） | 关 | ❌ |
| 接收者名称 | openWith 中转页显示名（留空用插件名） | 编写助手 | ❌ |
| MIME 类型 | openWith 支持的文件类型（逗号分隔） | text/*,application/pdf | ❌ |
| 接收类型 | openWith 接受文本 / 链接 / 文件 | 全开 | ❌ |

> 图标、插件代码、资源文件在向导后续步骤中配置。`signature` 字段已随 6.2.0 移除（7.1.0 起安装身份改由 TPK 的 JAR v1 签名承担），勿再写入。
>
> v5.5.0 起向导字段精简：不再提供「最大内存 / 最长 CPU 时间 / 最大并发任务数（资源限制）、依赖项、API 级别、后端保活」等输入项（这些字段不写向导生成的 plugin.json；`backendMaxRetries`/`backendLogLevel`/`backendEnv` 等为预留字段，见 12.3.3）。「插件说明（notice）」保留。

### 1.3 编写代码

根据选择的插件类型，编写对应的代码。详见下方各章节。

### 1.4 编译与打包

**原生插件（当前状态）**
- 应用内编译功能不可用：向导会直接报错并删除旧产物，**不会生成 TPK**
- 如需原生插件，请在 PC 端编译出真实 `plugin.dex` 后按 12.1 的方式二手动打包

**Web 插件（推荐）**
- 无需编译：修改 HTML/CSS/JS 后直接生效
- 向导会自动生成空白模板文件

**带后端的 Web 插件**
- 向导生成 `scripts/start.sh`（启动命令）与 `scripts/backend/server.py`（后端服务，内置 http.server）
- 无需额外编译
- v5.2.0 起打包器**递归整包项目目录**：`web/`、`scripts/`、`scripts/backend/server.py`、`start.sh` 及任意资源全部打入 TPK，无需再手动放置后端文件

### 1.5 导入运行

1. 点击底部「**管理**」→「**插件管理**」
2. 点击「**导入**」选择生成的 TPK 文件
3. 等待导入完成
4. 在「**工具**」页面中点击插件运行

---

## 二、插件类型

### 2.1 对比表格

| 特性 | 原生插件 | 纯 Web 插件 | Web + 后端插件 | CUI 终端插件 |
|------|----------|-------------|----------------|--------------|
| 开发语言 | Kotlin/Java | HTML/CSS/JS | HTML/CSS/JS + 启动命令（如 Python） | Python/Shell 脚本 |
| UI 开发方式 | 代码动态创建 | HTML 布局 | HTML 布局 | 全屏终端 |
| 开发效率 | 中等 | 高 | 高 | 高 |
| 运行性能 | 高 | 中等 | 中等 | 高 |
| 热更新 | 需重新编译 | 无需编译 | 无需编译 | 无需编译 |
| 后端支持 | 无 | 无 | 统一启动命令模式（`backendStartCommand`），运行环境全局设定 | 可选（见 6.6） |
| 数据持久化 | ✅ PluginContext | ✅ UINPlugin API | ✅ UINPlugin API | ✅ 脚本内自行处理 |
| 学习成本 | 需懂 Android | 懂前端即可 | 懂前端 + 后端 | 懂脚本即可 |
| 编译方式 | 需要编译 | 无需编译 | 无需编译 | 无需编译 |
| 适用场景 | 需要访问系统 API | 快速原型/已有 Web 项目 | 需要后端计算 | 命令行工具/脚本 |

### 2.2 如何选择

| 场景 | 推荐类型 |
|------|----------|
| 需要访问 Android 系统 API | 原生插件 |
| 快速原型开发 | Web 插件 |
| 已有 Web 项目 | Web 插件 |
| 需要后端计算或数据处理 | Web + 后端插件 |
| 需要持久化存储数据 | Web 插件（使用 setStorage） |
| 需要调用 Linux 命令 | Web + Python/Node.js |
| 命令行工具 / 脚本自动化 / 交互式 REPL | CUI 终端插件 |

---

## 三、原生插件开发

### 3.1 基本结构

7.1.0 起原生插件界面统一使用宿主 `UinViews`：颜色、圆角、字号与间距都来自 `UinTheme`，深色与换肤自动跟随。不要再手写色值，也不要直接 `new Button(context)` 套系统默认样式。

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

        val card = UinViews.card(context, "示例插件", "所有控件都来自宿主")
        val counter = UinViews.text(
            context,
            "点击次数：0",
            UinTheme.getColorTextSecondary(context),
            UinTheme.getTextBodySize(context).toFloat()
        )
        val button = UinViews.button(context, "点我", UinViews.BUTTON_PRIMARY)
        button.setOnClickListener {
            clickCount++
            counter.text = "点击次数：$clickCount"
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

> `PluginContext` 同时是回执入口：完成操作后调用 `(context as PluginContext).finish(Bundle().apply { putBoolean("refresh", true) })`，宿主会刷新列表并按需定位文件。

### 3.2 宿主控件（UinViews）

| 方法 | 返回 | 说明 |
|------|------|------|
| `text(context, value, color, sizePx)` | TextView | 普通文本，颜色与字号由主题给出 |
| `card(context, title, subtitle)` | LinearLayout | 卡片容器，标题左侧带主题色竖条 |
| `button(context, label, role)` | Button | 统一按钮；role 取 `BUTTON_PRIMARY` / `BUTTON_OUTLINE` / `BUTTON_TEXT` / `BUTTON_DESTRUCTIVE` |
| `input(context, hint, password)` | EditText | 输入框，聚焦时切换到主题色描边 |
| `checkbox(context, label)` | CheckBox | 复选框 |
| `toggle(context, label)` | Switch | 开关 |
| `slider(context, max, value)` | SeekBar | 滑杆 |
| `progress(context, max, value)` | ProgressBar | 横向进度条 |
| `dropdown(context, items, selectedIndex, onSelected)` | LinearLayout | 下拉选择，PopupWindow 自绘；`onSelected` 用 `UinViews.OnItemSelected` |
| `segmented(context, options, selectedIndex, onSelected)` | LinearLayout | 分段选择；`onSelected` 用 `UinViews.OnSegmentSelected` |
| `divider(context)` | View | 1dp 分隔线 |
| `chip(context, label, color)` | TextView | 小标签 / 徽标 |
| `listItem(context, avatar, title, subtitle, trailing, onClick)` | View | 列表项，整行可点 |
| `shape(fill, radius)` / `shapeWithStroke(fill, stroke, radius, width)` | GradientDrawable | 统一圆角底与描边 |
| `ripple(color, content)` / `alpha(color, factor)` / `dp(context, value)` | GradientDrawable / Int / Int | 涟漪底、颜色透明度、dp 转 px 的工具方法 |

> 颜色统一从 `UinTheme` 取：`getColorPrimary`、`getColorTextPrimary`、`getColorSurface`、`getColorDivider` 等；尺寸用 `UinTheme.dp(context, x)`。`Spinner` 已不再导出，下拉请使用 `dropdown`。> 颜色统一从 `UinTheme` 取：`getColorPrimary`、`getColorTextPrimary`、`getColorSurface`、`getColorDivider` 等；尺寸用 `UinTheme.dp(context, x)`。`Spinner` 已不再导出，下拉请使用 `dropdown`。

### 3.3 布局示例

```kotlin
val card = UinViews.card(context, "设置", null)

card.addView(UinViews.text(
    context, "选择模式", UinTheme.getColorTextSecondary(context),
    UinTheme.getTextCaptionSize(context).toFloat()
))
card.addView(UinViews.segmented(
    context,
    arrayOf("简洁", "完整"),
    0
) { index -> /* 切换模式 */ })

card.addView(UinViews.divider(context))
card.addView(UinViews.input(context, "输入名称", false))
card.addView(UinViews.checkbox(context, "记住这次选择"))

card.addView(UinViews.button(context, "保存", UinViews.BUTTON_PRIMARY).apply {
    setOnClickListener {
        // 读取输入框与复选框的状态
    }
})

page.addView(card)
```

### 3.4 访问插件资源

`onCreateView` 的 `context` 参数实为 `PluginContext`（继承 `ContextWrapper`），可直接强转后访问插件目录、插件资源和数据：

```kotlin
// 获取插件目录（插件安装目录绝对路径，勿用 context.filesDir）
val pctx = context as PluginContext
val pluginDir = pctx.getPluginDir()                 // /storage/emulated/0/UIN_Tool/plugins/{pluginId}
val pluginDataDir = pctx.getPluginDataDir()         // .../data/（文件沙箱，自动创建）
val pluginCacheDir = pctx.getPluginCacheDir()       // .../cache/（自动创建）

// 读取插件安装目录下文件
val configFile = File(pctx.getPluginFilePath("config.json"))
if (configFile.exists()) {
    val content = configFile.readText()
}

// 读取图片（icon.png 位于插件安装目录）
val iconFile = File(pctx.getPluginFilePath("icon.png"))
if (iconFile.exists()) {
    val bitmap = BitmapFactory.decodeFile(iconFile.absolutePath)
    imageView.setImageBitmap(bitmap)
}

// 插件资源（res/ 与安装目录经 AssetManager 挂载，可直接访问）
val res = pctx.resources               // 已重定向到插件资源
val assets = pctx.assets                // 含插件目录 + 插件 res/
```

> ⚠️ `PluginContext` 覆写了 `getDataDir()`/`getCacheDir()`（废弃别名返回插件 data/ 与 cache/），也覆写了 `getAssets()`/`getResources()`（重定向到插件目录）。它**没有**覆写 `getFilesDir()`——返回的是宿主 App 内部 files 目录，**不是**插件目录，请勿用它定位插件文件。

**调用宿主代码编辑器（v6.2.0 新增）**

原生插件可直接拉起宿主内置代码编辑器（`PluginEditorApi`，静态方法，任何 Context 均可，含 `PluginContext`）：

```kotlin
import com.UIN.Tool.plugin.PluginEditorApi

// 打开单个文件（未知后缀/无后缀一律按纯文本打开）
PluginEditorApi.openEditor(context, "/storage/emulated/0/notes/a.txt")

// 打开目录（浏览模式：项目树 + 自动打开首个文本文件）
PluginEditorApi.openEditor(context, "/storage/emulated/0/myproject")

// 打开文件并同时挂上项目树（左侧可切换同项目其他文件）
PluginEditorApi.openFile(context, "/sdcard/myproject/a.md", "/sdcard/myproject")

// 仅以项目浏览方式打开目录（等价 openEditor(dir)）
PluginEditorApi.openProject(context, "/sdcard/myproject")
```

返回 `Boolean`（false = 参数为空或启动失败）。Web 插件走同一能力：`UINPlugin.callHost('openEditor', JSON.stringify({path: "…", project_dir: "…"}))`（`path` 指向目录时为浏览模式，`project_dir` 可选、给文件时挂项目树）。
> ⚠️ `writeFile`/`readFile` 的**相对路径**根是插件**数据目录**（插件目录下 `data/`），不是 `getPluginDir()` 顶层 —— 打开「自己写过的文件」请用 `UINPlugin.getPluginDataDir()`（Web）或 `pctx.getPluginDataDir()`（原生）拼出真实落盘路径，否则宿主按顶层路径找不到文件（编辑器显示「未打开文件」空态）。绝对路径可以指向共享存储根目录内的文件；单次 `readFile`/`readFileBytes` 最多读 20 MB。

### 3.5 插件数据存储 API

`onCreateView` 收到的 `context` 已经是 `PluginContext`，无需自行构造；以下 API 均基于该实例：

```kotlin
// 获取 PluginContext（onCreateView 中可直接用传入的 context）
val pctx = context as PluginContext

// ============ KV 存储（SharedPreferences: plugin_data_{pluginId}）============
pctx.putString("username", "JohnDoe")
val username = pctx.getString("username", "Guest")

pctx.putInt("score", 100)
val score = pctx.getInt("score", 0)

pctx.putLong("longKey", 123456789L)          // 长整数
val longVal = pctx.getLong("longKey", 0L)

pctx.putBoolean("isLoggedIn", true)
val isLoggedIn = pctx.getBoolean("isLoggedIn", false)

pctx.putFloat("floatKey", 3.14f)             // 浮点
val floatVal = pctx.getFloat("floatKey", 0f)

val json = JSONObject().apply {
    put("theme", "dark")
    put("fontSize", 14)
}
pctx.putJSON("config", json)
val config = pctx.getJSON("config")

pctx.remove("temp_data")                      // 删除键
val exists = pctx.contains("username")        // 检查键
val keys = pctx.getAllKeys()                  // 全部键
val entries = pctx.getAllEntries()            // 全部键值
pctx.clearAll()                               // 清空全部 KV

// ============ 文件存储（相对路径根目录 = 插件 data/）============
pctx.writeFile("notes.txt", "Hello World")    // 写文本（自动检查磁盘空间）
val content = pctx.readFile("notes.txt")      // 读文本，不存在返回 null
pctx.writeFileBytes("bin.dat", byteArrayOf(1, 2, 3))  // 写字节
val bytes = pctx.readFileBytes("bin.dat")     // 读字节

pctx.deletePluginFile("notes.txt")            // 删除文件
val files = pctx.listPluginFiles()            // 列出 data/ 下文件名
val fileExists = pctx.fileExists("notes.txt")
val size = pctx.getPluginFileSize("notes.txt")

// ============ 缓存管理 ============
pctx.clearPluginCache()                       // 删除并重建 cache/

// ============ 全部数据清理 ============
pctx.deleteAllPluginData()                    // 清空 KV + 删除 data/ + cache/

// ============ 数据统计 ============
val stats = pctx.getStorageStats()
println("KV数量: ${stats.kvCount}")
println("文件数量: ${stats.fileCount}")
println("总大小: ${stats.totalFileSize}")
println("缓存大小: ${stats.cacheSize}")

// ============ 数据版本管理 ============
pctx.setDataVersion(2)                        // 写入版本号
val dataVersion = pctx.getDataVersion()       // 读取（默认 0）
pctx.markDataMigrated()                       // 标记已迁移
val migrated = pctx.isDataMigrated()

// ============ 权限状态（已废弃） ============
// 7.1.0 起插件声明式权限已删除；以下接口仅为二进制兼容保留，调用不产生任何效果。
val state = pctx.getPermissionState()         // 返回旧的兼容值，不再参与判断
pctx.setPermissionState(1)                    // 仅写入兼容值
pctx.shouldShowPermissionDialog()             // 返回值不再驱动任何弹窗
pctx.getPermissionStateDescription()          // 兼容描述
pctx.clearPermissionState()                   // 清除兼容值
```

---

## 四、Web 插件开发（无后端）

### 4.1 目录结构

```
your-plugin/
├── plugin.json          # 插件配置文件（必需）
├── icon.png             # 插件图标（建议 128x128）
└── web/                 # Web 资源目录（必需）
    ├── index.html       # 主页面（必需）
    ├── style.css        # 样式文件（可选）
    └── script.js        # JavaScript 文件（可选）
```

### 4.2 plugin.json 配置

```json
{
    "pluginId": "com.example.webplugin",
    "version": 1,
    "versionName": "1.0.0",
    "minHostVersion": 1,
    "name": "Web插件示例",
    "author": "开发者名称",
    "description": "这是一个Web插件示例",
    "notice": "欢迎使用 Web 插件！",
    "icon": "icon.png",
    "mainClass": "",
    "apiLevel": 21,
    "uiType": "web",
    "entry": "web/index.html"
}
```

### 4.3 HTML 模板示例

```html
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>我的Web插件</title>
    <link rel="stylesheet" href="style.css">
</head>
<body>
    <div class="container">
        <h1>我的插件</h1>
        <button onclick="showToast()">显示提示</button>
        <button onclick="closePlugin()">关闭插件</button>
        <button onclick="saveData()">保存数据</button>
        <button onclick="loadData()">读取数据</button>
    </div>
    <script src="script.js"></script>
</body>
</html>
```

### 4.4 JavaScript 示例

```javascript
// ============ 基础功能 ============
function showToast() {
    UINPlugin.callHost('toast', 'Hello from WebView!');
}

function closePlugin() {
    UINPlugin.callHost('finish', '');
}

// ============ 存储 API ============
function saveData() {
    UINPlugin.setStorage('username', 'JohnDoe');
    UINPlugin.setStorageInt('score', 100);
    UINPlugin.setStorageJSON('config', JSON.stringify({theme: 'dark'}));
    UINPlugin.callHost('toast', '数据已保存');
}

function loadData() {
    const name = UINPlugin.getStorage('username');
    const score = UINPlugin.getStorageInt('score', 0);
    const config = JSON.parse(UINPlugin.getStorageJSON('config'));
    UINPlugin.callHost('toast', `用户: ${name}, 分数: ${score}`);
}

// ============ 文件操作 ============
function saveFile() {
    UINPlugin.writeFile('notes.txt', 'Hello World');
    UINPlugin.callHost('toast', '文件已保存');
}

function readFile() {
    const content = UINPlugin.readFile('notes.txt');
    UINPlugin.callHost('toast', '内容: ' + content);
}

// ============ 批量操作 ============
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
    console.log('批量读取:', result);
}

// ============ 存储统计 ============
function getStats() {
    const stats = JSON.parse(UINPlugin.getStorageStats());
    UINPlugin.callHost('toast', `KV: ${stats.kvCount}, 文件: ${stats.fileCount}`);
}

// ============ 生命周期 ============
document.addEventListener('DOMContentLoaded', () => {
    console.log('Web 插件已加载');
});

window.addEventListener('resume', () => { console.log('插件恢复'); });
window.addEventListener('pause', () => { console.log('插件暂停'); });
window.addEventListener('destroy', () => { console.log('插件销毁'); });
```

### 4.5 宿主主题同步（CSS 变量 `--uin-*`）

宿主在插件页面**加载完成时**注入一段 `<style id="uin-theme-style">`，把当前主题配色暴露为 `:root` 上的 CSS 变量，插件网页用 `var(--uin-*)` 即可跟随应用主题（深浅色切换后需重新加载页面才会刷新）：

| 变量 | 含义 |
|---|---|
| `--uin-primary` / `--uin-primary-dark` / `--uin-primary-light` / `--uin-accent` | 主色系与强调色 |
| `--uin-success` / `--uin-warning` / `--uin-error` / `--uin-info` | 语义色 |
| `--uin-text-primary` / `--uin-text-secondary` / `--uin-text-hint` | 文本色 |
| `--uin-background` / `--uin-surface` / `--uin-surface-variant` / `--uin-divider` | 背景、表面与分割线 |
| `--uin-glass-background` / `--uin-disabled` | 玻璃背景、禁用色 |
| `--uin-button-radius` / `--uin-card-radius` / `--uin-input-radius` | 圆角（单位 px，来自形状配置） |

```css
/* 示例：按钮跟随宿主主题 */
.btn {
    background: var(--uin-primary);
    color: var(--uin-background);
    border-radius: var(--uin-button-radius);
}
```

---

## 五、Web 插件开发（带后端）

### 5.1 概述

Web 插件可启动 Termux 后端服务，提供计算、数据处理、系统命令执行等能力。v5.1.0 起后端运行架构重构为**统一的「启动命令」模式**：

· 所有后端插件统一走 `backend: "other"` + `backendStartCommand` 单一路径，不再按语言解释器（python/node/php/…）区分启动方式
· 运行环境由用户在软件内**全局设定**（内置 Debian 容器 / 实体 Termux），插件无需关心
· 宿主执行 `sh -lc "<启动命令>"`，并注入 `$PORT`、`$PLUGIN_ID`、`$PLUGIN_DIR`、`$WORK_DIR` 等环境变量
· 旧式后端（`backend: "python"` 等语言后端）在加载时自动迁移为启动命令模式，无需改动已发布插件

### 5.2 后端运行设置（全局）

在「管理」页点击「**后端运行设置**」进入独立设置页面，可**全局配置所有后端插件的运行环境**，持久化于 `uin_backend_prefs`，对所有 Web + 后端 / CUI 插件生效。

> ⚠️ v5.2.0 起「后端运行设置」已从弹窗改为**独立页面**（`BackendSettingsActivity`），仅存在于管理页；开发页不再提供入口。

#### 5.2.1 后端实现

| 设置项 | 选项 | 说明 |
|------|------|------|
| **后端实现** | **内置 Debian 容器**（默认） | 使用应用**内置的 Debian 容器**（无需安装任何东西），通过 **Proot 共享 Debian 容器**（固定容器名 `debian`）运行插件后端，实现环境隔离 |
| | **实体 Termux** | 调用外部安装的 **Termux**（`com.termux`）的 `RUN_COMMAND` 服务运行插件后端，适合需要原生 Termux 生态（pip/npm 等）的场景 |

- **内置 Debian 容器**：首装无需联网，Debian rootfs 从应用 assets 离线恢复（约 42MB，一次性解压）；首次安装耗时不涉及网络
- **实体 Termux**：需要设备已安装 Termux，并完成一次初始化（见 5.2.4 初始化命令），否则启动失败会弹出引导

#### 5.2.2 后端环境（仅实体 Termux）

| 设置项 | 选项 | 说明 |
|------|------|------|
| **后端环境** | **Termux 本机** | 直接在 Termux 原生环境中运行启动命令 |
| | **Proot 容器** | 在 Proot 容器中运行（如 `debian`、`ubuntu` 等），容器名可配置 |

- 选择 Proot 容器时需填写**容器名**（默认 `debian`）
- 内置 Debian 容器**强制**走 Proot Debian 容器，此设置项不适用

#### 5.2.3 空闲自动回收

| 设置项 | 选项 | 说明 |
|------|------|------|
| **空闲回收超时** | 3 / 5 / 10 / 15 分钟（默认 5）/ 无限 | 后端空闲超过该时长自动停止，节省资源；活动请求会刷新计时；支持自定义任意分钟数，选「无限」则永不自动回收 |

- 停止时优先调用约定的 HTTP `/stop` 端点优雅退出（推荐在启动脚本里实现，见 5.6）
- **内置 Debian 容器**：额外按进程组 `SIGKILL` 终止
- **实体 Termux**：空闲回收由共享 supervisor 统一管理（见 5.2.5），按各插件 `idle/<key>.start` 启动时间戳独立超时递归杀进程树，**不依赖插件实现 `/stop`**；宿主只做端口探测与状态清理

#### 5.2.4 实体 Termux 初始化命令

选择实体 Termux 时，设置页面底部会显示「**初始化命令**」卡片，点击右上角复制图标可一键复制（命令由 `BackendConfig.buildRealTermuxSetupCode()` 统一生成，与插件运行时的引导提示共用同一实现）：

```sh
mkdir -p ~/.termux; grep -q '^allow-external-apps=true' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps=true' >> ~/.termux/termux.properties; termux-setup-storage; termux-reload-settings 2>/dev/null || true
# 仅当运行环境为「实体 Termux + Proot 容器」时追加：
proot-distro install <容器名>
```

该命令会依次完成：
1. 在 `~/.termux/termux.properties` 写入 `allow-external-apps=true`（允许外部应用通过 `RUN_COMMAND` 拉起 Termux）
2. 执行 `termux-setup-storage` 授权存储访问
3. `termux-reload-settings` 重载配置
4. （仅 Proot 环境）执行 `proot-distro install <容器名>` 安装容器
> 启动失败时宿主会自动探测缺失项并给出对应引导（`allow-external-apps`、`termux-setup-storage`、`RUN_COMMAND` 权限）。

#### 5.2.5 实体 Termux 共享 Supervisor

实体 Termux（proot 或本机模式）改用**单个常驻共享 supervisor**：容器/会话只初始化一次，所有插件后端作为 supervisor 的子进程运行，后续插件启动省掉 proot 初始化开销（冷启动约 5s）。内置 Debian 容器（debian，约 2s）保持不变（每插件独立 proot）。

- 通信协议（控制目录 `<plugins根>/.uin/`）：`cmd/<key>.cmd`（启动命令）、`pid/<key>`（后端 PID）、`stop/<key>`（停止请求）、`rc/<key>.rc`（退出码/停止原因）、`done/`（已处理命令归档）、`idle/<key>`（空闲分钟数）、`idle/<key>.start`（启动时间戳）、`alive`（supervisor 存活标记）、`host_alive`（宿主心跳，每 30s touch，超时 300s supervisor 自退）、`shutdown`（退出标记）、`keep_alive`（后台保活标记）
- proot 启动：`proot-distro login <container> --bind '<plugins根>:/plugins' --bind '/storage/emulated/0:/storage/emulated/0' -- sh -lc 'sh /plugins/.uin/supervisor.sh /plugins'`
- 本机启动：`sh '<plugins根>/.uin/supervisor.sh' '<plugins根>'`
- 空闲回收：supervisor 按各插件 `idle/<key>.start` 启动时间戳独立超时递归杀进程树；`kill -0 $pid` 检测进程存活
- 宿主存活期间 supervisor 常驻；宿主退出时写 `shutdown` 标记，supervisor 自退
- 软件启动时后台自动预热 supervisor（`prewarm`），保存后端设置时同样触发
- 后端设置页新增「共享调度器」状态卡（RUN_COMMAND 权限 + supervisor 存活状态）
- **后台保活**（可选）：开启后 supervisor 不再因宿主进程被杀而退出，配合电池优化豁免 + 通知栏 + Shizuku/Dhizuku 权限保持后台存活

#### 5.2.6 运行环境如何被使用

插件打开后，宿主按全局设置选择执行路径：

- **内置 Debian 容器**：`proot -L --kill-on-exit --sysvipc --change-id=0:0 -r <debian_rootfs> -b /dev -b /proc -b /sys -b <pluginDir>:/plugins/<id> -- sh -lc "<启动命令>"`，插件目录以**可写**绑定挂载进容器
- **实体 Termux + Termux 本机**：`/bin/bash -lc "<启动命令>"`（工作目录 = 插件目录）
- **实体 Termux + Proot 容器**：由共享 supervisor 在容器内执行；容器以 `proot-distro login <容器名> --bind <plugins根>:/plugins --bind /storage/emulated/0:/storage/emulated/0 -- sh -lc "sh /plugins/.uin/supervisor.sh /plugins"` 启动，单个后端的命令在 `/plugins/<id>` 工作目录中执行

三种路径都会通过 `sh -lc` 注入 `$PORT`、`$PLUGIN_ID`、`$PLUGIN_DIR`、`$WORK_DIR` 环境变量，插件无需感知运行环境。

### 5.3 启动命令与后端文件

向导生成的后端插件包含以下文件：

```
your-plugin/
├── plugin.json
├── icon.png
├── web/
│   └── index.html          # 前端页面（脚本已内联，不再生成 script.js）
└── scripts/
    ├── start.sh            # 启动命令入口（宿主以 sh -lc 执行）
    └── backend/
        └── server.py       # 后端服务示例（读 $PORT，含 /health、/stop 端点）
```

`scripts/start.sh` 模板（由 `backend/start.sh.tmpl` 渲染）：

```sh
#!/usr/bin/env sh
# <插件名> 后端启动脚本
# 由 UIN Tool 用 sh -lc 执行：依赖检测 + 启动后端
# 宿主已注入环境变量：PORT（动态端口）、PLUGIN_ID、PLUGIN_DIR、WORK_DIR
set -e
cd "$(dirname "$0")"
# ---- 依赖检测：动态查找解释器，环境无关（使用 apt） ----
if ! command -v python3 >/dev/null 2>&1; then
    echo "[start.sh] python3 not found, installing..."
    apt install -y python3 || {
        # 失败原因必须落到 stderr，宿主才能采集到「为什么没起来」
        echo "[start.sh] failed to install python3, exit" >&2
        exit 1
    }
fi
echo "[start.sh] starting backend on 127.0.0.1:${PORT:-8000}"
exec python3 backend/server.py
```

`scripts/backend/server.py` 模板（由 `backend/server.py.tmpl` 渲染，内置 `http.server`，无第三方依赖）：

```python
#!/usr/bin/env python3
import json, os, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8000"))
PLUGIN_ID = os.environ.get("PLUGIN_ID", "")
# 宿主注入的停止令牌；未注入时保持兼容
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

### 5.4 plugin.json 配置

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

| 字段 | 说明 |
|------|------|
| `backend` | 固定为 `"other"` |
| `backendStartCommand` | **启动命令**：宿主以 `sh -lc` 在插件目录执行；留空时默认 `sh scripts/start.sh` |
| `backendStartEntry` | 启动脚本在插件目录内的路径（默认 `scripts/start.sh`） |
| `backendAutoStart` | 打开插件时是否自动启动后端 |
| `backendTimeout` | 就绪等待超时（秒） |
| `backendHealthCheck` | 健康检查路径（必须带前导 `/`，默认 `/health`） |

> 旧式字段 `backendPort`、`backendEntry`、`backendBinary`、`backendPreCommand` 等不再被新式流程使用；插件加载时 `migrateLegacyBackend()` 会自动把它们转换为 `backendStartCommand`（内存中完成，不写回插件文件）。

**二进制后端**：插件目录在共享存储上通常以 `noexec` 挂载，启动脚本不能直接 `exec` 插件目录里的二进制（会得到 `Permission denied`）。先把二进制复制到 `$TMPDIR`、`/tmp` 或 `$HOME` 这类可执行目录再运行。后端要同时跑在内置 proot（Debian / glibc）和实体 Termux（bionic）里，因此二进制应为**静态链接的 Linux aarch64 可执行文件**；Android NDK 的 bionic 动态产物在 Debian 容器里缺少 `/system/bin/linker64`。

### 5.5 前端与后端通信

前端统一通过 `UINPlugin.callBackendApi` 代理调用，宿主代发 HTTP 请求到 `http://127.0.0.1:<动态端口>/<path>`，前端无需关心实际端口：

**回调机制（必读）**

`callBackendApi(path, method, body, callbackId)` 的第四参 `callbackId` 是**字符串**（不是回调函数）。正确用法是先把回调函数注册到 `window.UINPluginCallbacks[callbackId]`，宿主返回时会以 **JSON 字符串**形式调用它（形如 `{"success": true, "data": "..."}`），JS 端需 `JSON.parse` 解析：

```javascript
function callBackend() {
    const callbackId = 'cb_' + Date.now();
    window.UINPluginCallbacks = window.UINPluginCallbacks || {};
    window.UINPluginCallbacks[callbackId] = function (res) {
        const data = JSON.parse(res);          // {success: bool, data: string}
        console.log('后端响应:', data);
        if (data.success) {
            // data.data 为后端返回的响应体字符串，可能需再次 JSON.parse
        } else {
            console.error('后端错误:', data.data);
        }
        delete window.UINPluginCallbacks[callbackId];   // 用完清理
    };
    UINPlugin.callBackendApi('/hello', 'GET', '', callbackId);
}
```

- `method`：`GET` / `POST` / `PUT` / `DELETE`（其他值按 GET 处理）
- `body`：POST/PUT 的请求体，宿主以 `application/json` 发送，传 `''` 时用 `'{}'`
- 后端未就绪时直接回调 `{"success": false, "data": "后端未就绪"}`
- 后端就绪时宿主会调用 `window._onBackendReady(port)`；状态也可用 `UINPlugin.getBackendStatus()` 查询（返回 `running:{port}` / `starting` / `unknown`）

> ℹ️ `simple_index.html.tmpl` 生成的示例页面内置了上述调用（`callBackend()` 调用 `/hello` 并展示响应），脚本已内联在 `index.html` 中，不再生成 `web/script.js`。历史模板 `web/script.js` 仍按本契约使用 `window.UINPluginCallbacks` 注册回调。

### 5.6 后端 API 规范

宿主通过 HTTP 与后端通信，后端必须遵守以下约定：

**健康检查**

- 路径：`backendHealthCheck` 指定（默认 `/health`），必须带前导 `/`
- 要求：返回 HTTP 200 即视为就绪
- 检测方式：宿主先做 TCP 端口探测，端口打开后再发 **GET** 请求健康检查端点

**请求路径**

- `GET /`：欢迎页/状态
- `POST /api/<接口>`：业务接口，请求体为 JSON，响应为 JSON（推荐约定）
- `GET|POST /stop`：宿主停止后端时调用的优雅退出端点（实体 Termux 进程无法被宿主终止，只能靠此端点退出）

**公共约定**

- 响应头建议带 `Access-Control-Allow-Origin: *`（前端 fetch 直连需要）
- 监听地址必须是 `127.0.0.1`
- 端口由宿主动态分配，通过 `$PORT` 注入（无需在插件中固定端口）

**环境变量注入**

| 变量 | 说明 |
|------|------|
| `PORT` | 实际监听端口（宿主动态分配） |
| `PLUGIN_ID` | 插件 ID |
| `PLUGIN_DIR` | 后端所在目录：本机为插件目录，proot 容器内为 `/plugins/{pluginId}` |
| `WORK_DIR` | 与 `PLUGIN_DIR` 一致（宿主以 `WORK_DIR=$baseDir` 注入）；内置进程级默认 `/storage/emulated/0/UIN_Tool`，但会被容器/命令内联的 `export` 覆盖 |
| `PYTHONUNBUFFERED` | `1`（Python 输出即时刷新） |
| `UIN_TOKEN` | 停止令牌；`/stop` 请求需带 `X-UIN-Token` 头，未注入时为空（兼容旧启动方式） |

**环境变量注入方式（按运行环境）**

- **内置 Debian 容器（proot）**：宿主通过 `ProcessBuilder` 进程环境注入（含 `PORT`/`PLUGIN_ID`/`PLUGIN_DIR`/`WORK_DIR`），再以 `proot -L --kill-on-exit --sysvipc --change-id=0:0 -r <debian_rootfs> -b /dev -b /proc -b /sys -b <插件目录>:/plugins/<id> -- sh -lc "..."` 进入容器；容器继承进程环境。后端实际运行时位于容器内，`PLUGIN_DIR`/`WORK_DIR` 为 `/plugins/{pluginId}`。
- **实体 Termux 本机**：宿主发起 `com.termux.RUN_COMMAND`，由于 intent **无环境变量通道**，宿主会把环境变量内联进 `sh -lc` 命令字符串（`export PORT=...; export PLUGIN_ID=...; cd <插件目录> && <启动命令>`）。
- **实体 Termux proot 容器**：同上，在 `sh -lc` 内联注入后由共享 supervisor 在容器内执行（容器启动时绑定 `<插件根>:/plugins`，后端命令在 `/plugins/<id>` 下运行）。

**运行环境约束（实体 Termux）**

- 需在实体 Termux 中设置 `allow-external-apps=true`（`.termux/termux.properties`）、执行 `termux-setup-storage` 授予存储权限，并授予 `com.termux.permission.RUN_COMMAND`。插件位于共享存储（`/storage/emulated/0/UIN_Tool/plugins/`），Termux 需能读取该目录。
- 实体 Termux 的进程**无法被宿主跨应用直接终止**，宿主会先请求后端响应 `/stop`；若未响应，则由共享 supervisor 按 PID 递归杀进程树（`SharedSupervisor.requestStop`）。因此 `/stop` 推荐实现，但不再是唯一停止手段（内置 Debian 容器还会按进程组 `SIGKILL` 兜底）。
- 实体 Termux 后端冷启动较慢（尤其 proot 容器），就绪超时已按 `max(backendTimeout, 60/120)` 放宽，超时未就绪时宿主会提示但**不会自动杀掉已启动的进程**（内置版若进程已退出则会清理）。

**后端生命周期**

- 插件打开 → 宿主自动启动后端（`backendAutoStart: true`）；实体 Termux 由共享 supervisor 统一管理（见 5.2.5），首次启动约 5s 初始化容器/会话，后续插件启动即时可用
- 就绪判定：先做 TCP 端口探测（500ms 连接超时），端口打开后再发 **GET** 健康检查（不用 HEAD，避免 501），返回 200 即视为就绪；每 200ms 重试直到超时
- 插件关闭 → 宿主调用 `GET http://127.0.0.1:<port>/stop` 优雅退出（内置 Debian 容器额外按进程组终止进程；实体 Termux 由 supervisor 按 PID 递归杀进程树）
- 空闲回收：后端超过「空闲回收超时」（全局设置，默认 5 分钟，预设 3/5/10/15 分钟或自定义任意分钟数；设为「无限」则永不自动回收）未被调用时自动停止；WebView 直连请求也会刷新计时，防止误回收。**实体 Termux**：由共享 supervisor 按各插件 `idle/<key>.start` 启动时间戳独立超时递归杀进程树（不依赖插件实现 `/stop`）；宿主只做端口探测与状态清理。「无限」时不写 idle 文件，后端只在主动停止时结束


## 六、CUI 终端插件开发（v4.5.0 新增）

### 6.1 CUI 插件是什么

**CUI 插件**（`uiType: "cui"`，Command-line User Interface）是前端以**全屏终端**形式呈现的插件：插件打开后，宿主不再渲染页面或 WebView，而是直接拉起一个真实的终端窗口（基于内置 Termux 引擎），在插件目录中执行你配置的启动命令。

- 适合：命令行工具、脚本自动化、交互式解释器、服务控制台等
- 插件页面只显示一个占位提示，真正的界面就是全屏终端
- 终端中可以使用宿主自带的 bash、python3 等命令
- 宿主会自动注入 `PLUGIN_ID`、`PLUGIN_DIR`、`WORK_DIR`；插件还声明了后端时，会先启动后端并把实际端口注入 `PORT`。启动命令里再 export 同名变量可覆盖宿主的默认值

### 6.2 目录结构与 plugin.json

CUI 插件结构非常简单：

```
plugin.tpk
├── plugin.json        # 必需
├── icon.png           # 可选
└── scripts/           # 脚本目录
    └── script.py      # 终端启动脚本（示例）
```

`plugin.json` 关键字段：

```json
{
    "pluginId": "com.example.cuitest",
    "version": 1,
    "versionName": "1.0.0",
    "minHostVersion": 1,
    "name": "CUI终端测试",
    "author": "UIN Tool",
    "description": "演示 CUI 模式",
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

| 字段 | 说明 |
|------|------|
| `uiType` | 固定为 `"cui"`，决定宿主走全屏终端流程 |
| `entry` | CUI 插件没有页面入口。可填一个 shell 脚本（如 `scripts/monitor.sh`）；`backendPreCommand` 为空时宿主执行 `sh <entry>` |
| `backendPreCommand` | **启动命令**：插件每次打开时，在插件目录中执行 `bash -lc "<此命令>"`。宿主已自动注入 `PLUGIN_ID` / `PLUGIN_DIR` / `WORK_DIR` / （有后端时的）`PORT`，这里只需写真正要运行的命令 |
| `backend` | 可选。填 `""` 表示纯终端；也可配合后端字段同时启动一个 HTTP 后端 |
| `backendRuntime` | 预留字段，宿主不消费；实际执行环境由「管理 → 后端运行设置」的全局配置决定 |

### 6.3 创建 CUI 插件（向导）

1. 「开发」→「创建插件」→ 选择「**CUI 终端（命令行界面）**」
2. 向导共 4 步：基本信息 → 插件图标 → **编辑终端脚本** → 生成项目文件
3. 在「编辑终端脚本」步骤中，可以点击「打开代码编辑器」修改 `scripts/script.py`
4. 基本信息步骤中提供「**启动命令**」输入框：
   - 标签：启动命令（插件打开时在终端中执行）
   - 默认值：`python3 scripts/script.py`
   - 留空时默认执行 `python3 scripts/script.py`
   - 宿主会自动注入 `PLUGIN_ID` / `PLUGIN_DIR` / `WORK_DIR`；需要时也可以在命令里自行 export 覆盖

向导会自动生成一个 `scripts/script.py` 示例脚本（含 `code.interact()` 交互式解释器）：

```python
#!/usr/bin/env python3
# -*- coding: utf-8 -*-
# CUI 插件终端示例脚本，插件打开后在此终端中运行。
import os

print("=" * 48)
print(" CUI 插件终端已启动")
print("=" * 48)
print("插件 ID : " + os.environ.get("PLUGIN_ID", "?"))
print("插件目录: " + os.getcwd())
print("-" * 48)
print("输入 exit 或 Ctrl-D 结束会话。")

import code
code.interact(banner="", local=locals())
```

### 6.4 终端脚本开发

脚本会以插件目录（`<PLUGIN_DIR>/<pluginId>`）为工作目录运行，可通过环境变量获取信息：

| 环境变量 | 说明 | 获取方式 |
|----------|------|----------|
| `PLUGIN_ID` | 插件 ID | 宿主自动注入，可在启动命令中覆盖 |
| `PLUGIN_DIR` | 插件目录 | 宿主自动注入，可在启动命令中覆盖 |
| `PORT` | 后端实际端口 | 插件声明后端时由宿主注入；纯 CUI 没有 |
| `PWD` | 当前目录 | 终端默认就是插件目录 |

> 宿主会在执行 `backendPreCommand` 前自动注入 `PLUGIN_ID` / `PLUGIN_DIR` / `WORK_DIR`，有后端时还会注入 `PORT`。启动命令里再写 `export` 会覆盖宿主值，老插件按原样继续工作。

Python 示例（带交互式 REPL）：

```python
#!/usr/bin/env python3
import os
import code

pid = os.environ.get("PLUGIN_ID", "?")
pdir = os.environ.get("PLUGIN_DIR", os.getcwd())
print("插件 ID :", pid)
print("插件目录:", pdir)
print("输入 exit 或 Ctrl-D 结束。")
code.interact(banner="", local=locals())
```

Shell 示例（直接跑命令后退出）：

```bash
# backendPreCommand 示例（宿主已注入 PLUGIN_ID / PLUGIN_DIR）：
# bash scripts/run.sh
echo "插件目录: $PLUGIN_DIR"
ls -la
python3 scripts/tool.py
```

脚本结束后会话保留在终端页，按回车关闭（脚本未结束时终端保持打开）。

### 6.5 运行流程与生命周期

1. 用户打开 CUI 插件 → `PluginHostActivity` 显示占位视图：「正在打开全屏终端执行命令...」
2. 宿主按全局「后端运行设置」选择执行环境：内置 Debian 容器走环境流水线（Debian 就绪后进入容器）；实体 Termux 直接调用 `RUN_COMMAND`
3. 以 `sh -lc "<启动命令>"` 在插件目录启动**全屏终端会话**：内置环境拉起 `SimpleTerminalActivity`（PRoot 容器），实体 Termux 走其 `RUN_COMMAND` intent（不再依赖悬浮窗权限）；启动命令优先用 `backendPreCommand`，为空时执行 `sh <entry>`，两者都为空则以登录 Shell 打开交互式会话
4. 插件同时声明了后端（`backend: "other"` + `backendAutoStart`）时，宿主**先启动后端、拿到实际端口**，再拉起终端并把 `PORT` 注入会话；后端启动失败仍会打开终端并提示失败原因
4. 终端会话独立于插件页存活：脚本/Shell 退出后会话保留，按回车关闭；插件页关闭**不会**强制杀死终端（会话由内置终端页自身管理；`TermuxService` 已随 6.0.0 移除，应用内不再有该服务）

### 6.6 CUI 与后端/Proot 的关系

- **纯 CUI**：`backend` 留空，只有终端，无 HTTP 后端
- **CUI + 后端**：`backend: "other"` + `backendStartCommand` + `backendAutoStart: true`，宿主先启动后端，拿到实际端口后再拉起终端并注入 `PORT`
- **CUI + Proot**：把全局后端运行环境设为「实体 Termux + Proot 容器」或内置 Debian，启动命令即在容器内执行，适合需要隔离环境的场景

注意：CUI 的 `backendPreCommand` / `entry` 是「每次打开都执行的启动命令」，与 Web 插件后端的 `backendStartCommand`（宿主后台 `sh -lc` 执行，用于启动 HTTP 服务）语义不同。

CUI 终端里的请求不经过宿主，宿主无法据此刷新后端的「最近活动时间」。因此带后端的 CUI 插件不会按全局空闲时长自动回收：终端关闭后可在「插件管理」里手动停止后端，或退出 App 时随进程结束。

---

## 七、插件数据持久化存储

### 7.1 概述

v4.4.0 新增完整的插件数据持久化存储系统，每个插件拥有独立的存储空间，数据在插件更新时自动保留。

### 7.2 数据目录结构

插件安装目录位于 `/storage/emulated/0/UIN_Tool/plugins/{pluginId}/`：

```
/storage/emulated/0/UIN_Tool/plugins/
└── {pluginId}/
    ├── plugin.json          # 插件配置
    ├── plugin.dex           # 原生插件 DEX
    ├── web/                 # Web 插件文件
    │   ├── index.html
    │   ├── style.css
    │   └── script.js
    ├── data/                # ✅ 插件文件数据目录（相对路径根，自动创建）
    │   ├── config.json
    │   ├── settings.txt
    │   └── images/
    └── cache/               # ✅ 插件缓存目录（自动创建）
        └── temp_*.dat
```

> **KV 数据不在插件目录中**：KV 存储（`setStorage`/`putString` 等）存放在宿主应用私有 `SharedPreferences`，文件名 `plugin_data_{pluginId}`（应用卸载时随宿主清除）。`data/` 目录只存文件类数据，两者互相独立。
>
> 升级/重装插件时宿主会把 `data/` 先备份到临时目录再还原（保证用户数据保留）；卸载插件时 `deleteAllPluginData()` 连同 KV、`data/`、`cache/` 一并删除。

### 7.3 Web 插件存储 API

```javascript
// ============ KV 存储 ============
// 字符串
UINPlugin.setStorage('username', 'JohnDoe');
const name = UINPlugin.getStorage('username');

// 整数
UINPlugin.setStorageInt('score', 100);
const score = UINPlugin.getStorageInt('score', 0);

// 布尔值
UINPlugin.setStorageBool('isLoggedIn', true);
const loggedIn = UINPlugin.getStorageBool('isLoggedIn', false);

// 浮点数
UINPlugin.setStorageFloat('rating', 4.5);
const rating = UINPlugin.getStorageFloat('rating', 0);

// JSON
UINPlugin.setStorageJSON('config', JSON.stringify({theme: 'dark'}));
const config = JSON.parse(UINPlugin.getStorageJSON('config'));

// 删除
UINPlugin.removeStorage('temp');

// 清空
UINPlugin.clearStorage();

// 检查键存在
const exists = UINPlugin.containsStorageKey('username');

// 获取所有键
const keys = JSON.parse(UINPlugin.getStorageKeys());

// 获取所有数据
const allData = JSON.parse(UINPlugin.getAllStorage());

// ============ 批量操作 ============
// 批量写入
const batchData = {
    key1: 'value1',
    key2: 'value2',
    key3: 'value3'
};
UINPlugin.setStorageBatch(JSON.stringify(batchData));

// 批量读取
const batchKeys = JSON.stringify(['key1', 'key2', 'key3']);
const batchResult = JSON.parse(UINPlugin.getStorageBatch(batchKeys));

// ============ 文件操作 ============
// 写入文件
UINPlugin.writeFile('notes.txt', 'Hello World');

// 读取文件
const content = UINPlugin.readFile('notes.txt');

// 删除文件
UINPlugin.deleteFile('notes.txt');

// 检查文件存在
const fileExists = UINPlugin.fileExists('notes.txt');

// 列出文件
const files = JSON.parse(UINPlugin.listFiles());

// 获取文件大小
const size = UINPlugin.getFileSize('notes.txt');

// 清理缓存
UINPlugin.clearCache();

// ============ 数据统计 ============
const stats = JSON.parse(UINPlugin.getStorageStats());
console.log('KV数量:', stats.kvCount);
console.log('文件数量:', stats.fileCount);
console.log('总大小:', stats.totalFileSize);
console.log('缓存大小:', stats.cacheSize);
console.log('数据版本:', stats.dataVersion);

// ============ 数据导入导出 ============
// 导出数据
const exported = UINPlugin.exportData();

// 导入数据
UINPlugin.importData(exported);
```

### 7.4 原生插件存储 API

原生插件在 `onCreateView` 中收到的 `context` 即为 `PluginContext`，无需自行构造：

```kotlin
val pctx = context as PluginContext

// ============ KV 存储（SharedPreferences: plugin_data_{pluginId}）============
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

// ============ 文件存储（相对路径根 = 插件 data/）============
pctx.writeFile("data.txt", "content")
val content = pctx.readFile("data.txt")
pctx.deletePluginFile("data.txt")
val files = pctx.listPluginFiles()
val fileExists = pctx.fileExists("data.txt")
val size = pctx.getPluginFileSize("data.txt")
pctx.clearPluginCache()                       // 清缓存目录
pctx.deleteAllPluginData()                    // 清 KV + data/ + cache/

// ============ 数据统计 ============
val stats = pctx.getStorageStats()            // kvCount/fileCount/totalFileSize/cacheSize
```

> 注：`PluginContext` 提供了一批 `@Deprecated` 兼容别名（`getDataDir`→`getPluginDataDir`、`getCacheDir`→`getPluginCacheDir`、`listFiles`→`listPluginFiles`、`getFileSize`→`getPluginFileSize`、`clearCache`→`clearPluginCache`、`deleteFile`→`deletePluginFile`、`deleteAllData`→`deleteAllPluginData`），新代码请直接使用新名，避免混淆。

### 7.5 数据迁移

旧版 `web_plugin_{pluginId}` SharedPreferences 中的数据会在创建 `PluginContext` 时自动迁移到 `plugin_data_{pluginId}` 并清空旧表，无需开发者额外操作。

### 7.6 数据版本管理

```kotlin
// 获取数据版本
val version = pctx.getDataVersion()

// 设置数据版本
pctx.setDataVersion(2)

// 迁移标记
pctx.markDataMigrated()       // 标记已完成迁移
val migrated = pctx.isDataMigrated()
```

---

## 八、插件安全模型（7.1.0 起）

### 8.1 声明式权限已删除

7.1.0 起，插件不再通过 `plugin.json` 的 `permissions` 字段申请能力：

- `permissions` 字段仍会被解析，但**不再参与任何放行或拒绝判断**。
- 开发向导不再生成权限字段，插件详情页与插件列表不再显示权限徽章。
- 原生插件与宿主同进程、同 UID；CUI 与后端插件在 Termux / proot 中以宿主 UID 运行。它们都可以访问全部共享存储、执行任意命令。
- **带后端的插件不受任何能力限制**：后端可直接读写文件、访问网络、执行命令，宿主无法在应用层拦截。

### 8.2 宿主保留的安全措施

| 措施 | 说明 |
|---|---|
| 安装包指纹 | 首次安装记录来源与哈希；同一插件后续更新必须匹配 |
| 完整性校验 | 安装后任何程序文件（含 `plugin.json`）被改，加载前都会提示「忽略 / 卸载 / 退出」；忽略后信任当前指纹，再改会重新提示 |
| 私有镜像 | `plugin.json`、`web/`、`plugin.dex`、图标等程序文件复制到 `filesDir/plugin_bundles/<id>/` 并从那里加载；`data/`、`scripts/`、`backend/` 留在共享目录供 proot / Termux 使用 |

以上措施保护的是**分发包的来源**和**安装后程序文件的完整性**，不是运行时隔离。原生插件与宿主同进程、同 UID；CUI / 后端插件即使套了 proot，内核里仍是宿主 UID。因此已安装的插件可以读写 `/data/data/<宿主包名>`，包括信任表、完整性基线、默认签名密钥和插件私有镜像。签名体系能回答「包是谁签的、装进来后有没有被换过」，不能阻止同 UID 的代码在运行时做任何宿主能做的事。真正隔离需要把插件运行时放进独立 UID（`isolatedProcess` 或独立伴生应用），7.1.0 没有实现。

### 8.3 桥方法与系统权限

`checkPermission` / `requestPermission` / `requestPermissions` 是**唯一受支持的权限桥方法**，用于探测或请求**宿主自身的 Android 权限**：

- 结果只反映系统授权状态，不会因为插件未在 `plugin.json` 中声明而拒绝。
- 普通权限走系统运行时权限弹窗；特殊权限引导用户去系统设置页手动开启。
- 存储类探测按宿主实际能力回答；剪贴板伪权限（`READ_CLIPBOARD` / `WRITE_CLIPBOARD`）恒为可用。
- 桥不再提供 `checkCapability` / `hasPermission` 等旧名字。调用它们会在插件里抛 JavaScript 错误，请改用 `checkPermission`。

### 8.4 风险提示

开屏、安装没有官方签名的插件、首次运行带后端的这类插件时，宿主会展示统一风险提示：插件可访问全部共享存储、执行任意命令，带后端的插件不受任何能力限制。只在你信任签名证书时安装。

---

## 九、插件说明功能

### 9.1 概述

v4.2.0 新增功能：插件可在 plugin.json 中声明 notice 字段，首次打开时自动显示说明弹窗。

### 9.2 配置方法

```json
{
    "pluginId": "com.example.myplugin",
    "name": "我的插件",
    "notice": "欢迎使用我的插件！\n\n功能说明：\n1. 点击按钮执行操作\n2. 数据自动保存\n3. 支持导出导入"
}
```

### 9.3 用户交互

| 按钮 | 行为 |
|------|------|
| 知道了 | 关闭弹窗，并**永久忽略**该插件的说明（与「不再提示」等效） |
| 不再提示 | 永久关闭该插件的说明 |
| 稍后提醒 | 关闭弹窗，下次打开再次显示 |

---

## 十、PluginInterface 接口详解

### 10.1 方法说明

原生插件实现 `com.UIN.Tool.plugin.PluginInterface`。宿主通过 `DexClassLoader` 加载 `plugin.dex` 后 `loadClass(mainClass).newInstance() as PluginInterface` 实例化（要求 public 类 + public 无参构造器），实例缓存在 `WeakReference` 中，每次打开插件都会重新走一遍加载流程。

| 方法 | 说明 | 宿主实际调用 | 调用时机 |
|------|------|--------------|----------|
| onCreateView(context, container, savedInstanceState) | **必须实现**，创建插件 UI | ✅ | 插件打开时（每次打开都会重新执行）。`context` 实为 `PluginContext`，`savedInstanceState` **恒为 null**（宿主硬编码传入），返回的 View 会挂到宿主全屏容器 |
| onResume | 插件恢复 | ✅ | Activity onResume 时 |
| onPause | 插件暂停 | ✅ | Activity onPause 时（切走/锁屏） |
| onDestroy | 插件销毁 | ✅ | Activity onDestroy 时（宿主先按 `backendKeepAlive` 决定是否停后端，再销毁 WebView、清空实例与 ClassLoader 缓存） |
| onBackPressed | 返回键拦截 | ✅ | 用户按返回键；返回 `true` 表示消费，否则宿主先试 WebView `goBack()` 再退出 |
| onSaveInstanceState | 保存状态 | ❌ **不调用** | 预留。宿主 onSaveInstanceState 只保存 pluginId 与 WebView 状态，不转发给插件 |
| onActivityResult | Activity 结果 | ✅ | `startActivityForResult` 返回时 |
| onRequestPermissionsResult | 权限请求结果 | ✅ | 权限请求完成时 |
| getPluginTitle | 返回插件页标题 | ❌ **不调用** | 预留。标题需用 `setPluginTitle()`/JS 设置 |
| getPluginMenuItems | 返回菜单项列表 | ❌ **不调用** | 预留。`PluginMenuItem(id, title, icon, onClick)` 数据类已定义但宿主未接入 |
| onHostEvent | 接收宿主事件 | ✅ | 宿主事件通道。真实事件名为 `"plugin_call_<method>"`，由后端 `callPlugin` 触发并携带参数 Bundle |
| sendHostEvent | 发送事件给宿主 | ❌ **不调用** | 预留。无反向桥接 |
| getHostService | 获取宿主服务 | ❌ **不调用** | 预留，永远返回 null |
| isBackendRunning | 后端是否运行中 | ❌ **不注入** | 预留空实现 |
| getBackendPort | 获取后端端口 | ❌ **不注入** | 预留空实现 |
| callBackendApi | 调用后端 API | ❌ **不注入** | 预留空实现 |
| executeBackendTask | 执行后端任务 | ❌ **不注入** | 预留空实现 |

> ⚠️ **原生插件使用后端**：`isBackendRunning`/`getBackendPort`/`callBackendApi`/`executeBackendTask` 这四个方法宿主**不会注入实际实现**，调用永远是空操作。原生插件需要访问后端时，应通过 `PluginContext` 的 `baseContext` 强转宿主 Activity：

```kotlin
val host = (context.baseContext as? com.UIN.Tool.plugin.PluginHostActivity)
host?.isBackendReady()                 // Boolean：后端是否就绪
host?.getBackendPort()                 // Int：后端端口（未就绪为 0）
host?.callBackendApi("/api/hello", "GET", null) { success, data -> }
```

> 状态保持：`onCreateView` 的 `savedInstanceState` 恒为 null，旋转/重建后宿主仅按 pluginId 重新加载插件，插件自身状态需依赖 KV 持久化（`pctx.putString` 等）保存。

### 10.2 完整实现示例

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
        // 获取 PluginContext 用于数据存储
        pctx = context as? PluginContext

        val appContext = context.applicationContext
        val layout = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 50, 50, 50)
        }

        // 读取保存的数据
        clickCount = pctx?.getInt("click_count", 0) ?: 0

        val counterText = TextView(appContext).apply {
            text = "点击次数: $clickCount"
            textSize = 16f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, 20)
        }

        val button = Button(appContext).apply {
            text = "点击我"
            setBackgroundColor(0xFF37474F.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener {
                clickCount++
                counterText.text = "点击次数: $clickCount"
                // 保存数据
                pctx?.putInt("click_count", clickCount)
                Toast.makeText(context, "点击了 $clickCount 次", Toast.LENGTH_SHORT).show()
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

### 10.3 插件多开（v5.4.0 新增）

宿主以「**实例键**」（`pluginId:instanceId`）隔离同一插件的多个运行实例，每个实例拥有全局唯一的 `instanceId`。

**各类型默认行为**

| 插件类型 | 默认行为 | 说明 |
|----------|----------|------|
| Web | **支持多开** | 每次打开启动新 WebView 实例，页面状态、注入的 JS 接口、dialogHost 互不干扰 |
| CUI | **支持多开** | 每次打开启动新的前台终端会话（实例键区分） |
| 原生 | **单实例** | 默认复用同一 `PluginInterface` 实例与 View；在「开发工具」→「原生插件多开（实验性）」开启后，每次打开新建独立实例与 View（`ClassLoader` 仍共享） |

**宿主隔离维度**：

- **生命周期回调**：`onPluginResume`/`onPluginPause`/`onPluginDestroy` 等均按实例键路由
- **WebView 缓存**：`PluginManager` 的实例 WebView 缓存以实例键为键；`onResume` 时只向当前实例投递 `resume` 事件
- **JS 接口**：实例通过 `PluginHostActivity.kt` 的 `currentInstanceKey` 区分，`PluginJSInterface.getInstanceId()` 可获取当前实例 ID
- **原生实例**：`pluginInstances` 缓存默认按 pluginId 复用；开启原生多开后每次 `newInstance()`

**后端多实例（后端插件）**：

| 后端多开模式 | 行为 | 配置 |
|--------------|------|------|
| **按实例隔离**（当前唯一模式） | 每个打开的插件实例以 `插件ID:实例ID` 作为后端键，各自启动**独立的后端进程与端口**（`PluginBackendManager.startBackendInstance` 按实例键启动）；插件级「停止 / 状态查询」按键前缀归组到该插件的全部实例 | **无开关** —— 代码中并不存在「每实例独立后端端口」选项；Web 插件能否真正多开由「关闭时保留会话」（单窗口去重）决定，见下 |

> 多开时每个实例的后端**各持有一个自己的 `$PORT`**（该实例独享），后端可通过 `$PORT` 区分自己属于哪个实例。

**保留会话单窗口（v5.5.0）**：「关闭时保留会话」开关默认**开启**——默认启用单窗口去重（Web 插件开启保留会话时，同一插件**只保留一个后台窗口**，重复打开会把已有窗口带到前台并结束本次启动，不再多开实例，多任务窗口仅显示一个）。用户可在「开发工具」中显式关闭后，Web / CUI 插件每次打开都是独立实例（支持多开）。

---

## 十一、JavaScript API 完整参考（v4.5.0）

Web 插件通过宿主注入的全局对象 **`UINPlugin`** 调用原生能力，由 `PluginJSInterface` 提供（共 **170+** 个 `@JavascriptInterface` 方法）。所有方法返回值若为 `String (JSON)` 表示需在 JS 端 `JSON.parse`。

### 11.1 基础 API

**通用桥 `callHost(action, data)`**

```javascript
UINPlugin.callHost('toast', '短消息');          // Toast 提示
UINPlugin.callHost('toastLong', '长消息');       // 长 Toast
UINPlugin.callHost('finish', '');                // 关闭插件页面
UINPlugin.callHost('log', '信息');               // 普通日志
UINPlugin.callHost('logError', '错误');          // 错误日志
UINPlugin.callHost('logWarning', '警告');        // 警告日志
UINPlugin.callHost('alert', '提示内容');         // 提示弹窗
UINPlugin.callHost('confirm', '确认内容');       // 确认弹窗
UINPlugin.callHost('vibrate', '200');            // 振动（毫秒，需 VIBRATE 权限）
UINPlugin.callHost('copy', '要复制的文本');      // 复制到剪贴板
UINPlugin.callHost('openUrl', 'https://example.com'); // 打开链接
UINPlugin.callHost('share', '分享内容');         // 系统分享
UINPlugin.callHost('setTitle', '新标题');        // 设置插件页标题
UINPlugin.callHost('setFullscreen', 'true');     // 全屏（字符串 true/false）
UINPlugin.callHost('setKeepScreenOn', 'true');   // 屏幕常亮（字符串 true/false）
UINPlugin.callHost('sendNotification', '标题,消息'); // 发送通知
UINPlugin.callHost('takeScreenshot', '');        // 截图（需存储权限，存到下载目录 screenshots/）
UINPlugin.callHost('openEditor', JSON.stringify({path: '/sdcard/a.txt'})); // 打开代码编辑器（v6.2.0：文件直接打开、目录为浏览模式；未知后缀按 txt 打开；可带 project_dir 挂项目树）
UINPlugin.callHost('x11', JSON.stringify({action: 'open', mode: 'app', command: 'gimp $1', file: '/sdcard/a.png', callbackId: 'x11-1'})); // v8.0.0：在容器里跑 GUI 程序并用内置查看器显示；动作：open/attach/stop/list/install

**回执 API `UINPlugin.finish(json)`**

```javascript
UINPlugin.finish(JSON.stringify({
    refresh: true,
    focus: '/storage/emulated/0/a.txt',
    message: '已处理 12 个文件'
}));
```

> 只生效一次；`focus` 必须是共享存储内真实可读文件，否则静默丢弃；`message` 限 200 字；不调用也会在退出时自动刷新 (`refresh=true` 默认)。
>
> 「完成并返回」需要两步：先 `UINPlugin.finish(json)` 交回执，再 `UINPlugin.callHost('finish', '')` 关闭插件页。只调用前者只会刷新/提示，不会退出插件。
```

**对话框 / 加载（v4.4.4 起弹窗统一走宿主 Compose 队列）**

```javascript
// 确认对话框（回调 JSON：{success, confirmed} 或 {ignored:true}）
UINPlugin.showConfirmDialog('标题', '内容', callbackId);

// 输入对话框（回调 JSON：{success, confirmed, value}）
UINPlugin.showPromptDialog('标题', '提示文字', callbackId);

// 加载提示（Toast 形式，非真实 Loading 层）
UINPlugin.showLoading('正在处理...');
UINPlugin.hideLoading();  // 空操作，预留
```

**回调机制**

异步方法（如 `httpGet`、`requestPermission`、`startSensor`、`showConfirmDialog`）需要传入一个 `callbackId`。JS 侧先注册回调，原生在主线程用 `evaluateJavascript` 回传 **JSON 字符串**：

```javascript
window.UINPluginCallbacks = window.UINPluginCallbacks || {};
const callbackId = 'cb_' + Date.now();
window.UINPluginCallbacks[callbackId] = function (resp) {
    const data = JSON.parse(resp);   // 原生回传的是 JSON 字符串
    console.log('回调:', data);
    delete window.UINPluginCallbacks[callbackId];
};
UINPlugin.httpGet('https://example.com', callbackId);
```

**宿主注入的 JS 钩子**

| 钩子 | 触发时机 | 说明 |
|------|----------|------|
| `window._onUINPluginReady()` | 页面加载完成、接口注入后 | 可安全调用 `UINPlugin.*` |
| `window._onBackendReady(port)` | 后端就绪 | 参数为实际监听端口 |

**外部内容接收（openWith，v5.4.0 新增）**

从系统「分享 / 用其他应用打开」或第三方应用显式 intent 传给本插件的内容，可通过 `UINPlugin.getOpenData()` 读取（返回 **JSON 字符串**，无数据时返回 `{}`）。宿主同时注入 `window.UINOpenData`（同内容字符串）与 `window.getOpenData()`（等效函数）：

```javascript
// 读取外部打开内容
const openData = JSON.parse(UINPlugin.getOpenData() || '{}');
if (openData.kind === 'url') {
    console.log('收到链接:', openData.url);
} else if (openData.kind === 'file') {
    console.log('收到文件:', openData.name);
    console.log('本机路径:', openData.filePath);
    console.log('容器路径:', openData.containerPath);
} else if (openData.kind === 'text') {
    console.log('收到文本:', openData.text);
}
```

字段结构（含 `kind` / `type` / `when` / `mime` / `url` / `text` / `uri` / `name` / `filePath` / `files` / `streamCount` 及「文本 vs 链接」判别、`.incoming/` 命名规则）、宿主各接收 Action/MIME 清单，以及外部应用投递内容的入口说明，见本文档 **12.3.4 外部内容接收（openWith）**。

**向外发送 intent（v4.5.0 起）**

Web 插件自身也可发起系统 intent，两处等价（`callHost` 与 `@JavascriptInterface` 直连方法均可用）：

```javascript
UINPlugin.callHost('openUrl', 'https://example.com'); // ACTION_VIEW，系统浏览器/应用打开链接
UINPlugin.openUrl('https://example.com');             // 同上（@JavascriptInterface）
UINPlugin.callHost('share', '分享内容');              // ACTION_SEND text/plain，弹出分享面板
UINPlugin.share('分享内容');                          // 同上
```

> `openUrl` 参数为裸 URL（会自动用 `ACTION_VIEW` 打开）；`share` 参数为纯文本（`EXTRA_TEXT`）。意图中转（openWith）接收的外部内容与这些发送 API 相互独立。

### 11.2 存储 API

存储为插件私有 KV（SharedPreferences `plugin_data_{pluginId}`）：

| API | 说明 | 返回值 |
|-----|------|--------|
| setStorage(key, value) | 存储字符串 | void |
| getStorage(key) | 读取字符串 | String |
| setStorageInt(key, value) | 存储整数 | void |
| getStorageInt(key, default) | 读取整数 | Int |
| setStorageLong(key, value) | 存储长整数 | void |
| getStorageLong(key, default) | 读取长整数 | Long |
| setStorageBool(key, value) | 存储布尔 | void |
| getStorageBool(key, default) | 读取布尔 | Boolean |
| setStorageFloat(key, value) | 存储浮点数 | void |
| getStorageFloat(key, default) | 读取浮点数 | Float |
| setStorageJSON(key, json) | 存储 JSON（内部校验后写入） | void |
| getStorageJSON(key) | 读取 JSON（无值返回 `"{}"`） | String |
| removeStorage(key) | 删除键 | void |
| clearStorage() | 清空所有 KV | void |
| containsStorageKey(key) | 检查键存在 | Boolean |
| getAllStorage() | 获取全部键值 | String (JSON) |
| getStorageKeys() | 获取全部键 | String (JSON 数组) |
| getAllKeys() | 同 getStorageKeys | String (JSON 数组) |
| getAllData() | 同 getAllStorage | String (JSON) |
| setStorageBatch(jsonData) | 批量写入（JSON 对象逐 key 存字符串） | Boolean |
| getStorageBatch(keys) | 批量读取（传入 JSON 数组，返回 {key:value}） | String (JSON) |

### 11.3 文件系统 API

文件沙箱：**相对路径**的根目录为插件 `data/`；绝对路径可指向共享存储根目录内的文件。安全：宿主拒绝 `..`、`/../` 与逃出共享存储根目录的绝对路径，并校验 canonicalPath 前缀防止目录穿越；单次 `readFile`/`readFileBytes` 最多读 20 MB。

| API | 说明 | 返回值 |
|-----|------|--------|
| writeFile(fileName, content) | 写入文本文件 | Boolean |
| readFile(fileName) | 读取文本（不存在返回 null） | String |
| deleteFile(fileName) | 删除文件 | Boolean |
| fileExists(fileName) | 检查文件存在 | Boolean |
| listFiles() | 列出 data/ 根下文件名 | String (JSON 数组) |
| getFileList(directory) | 列出指定目录（空=data/ 根），逐项返回 name/path/size/isFile/isDirectory/lastModified | String (JSON 数组) |
| getFileSize(fileName) | 文件大小 | Long |
| getFileInfo(fileName) | 文件信息（name/path/size/isFile/isDirectory/exists/lastModified/canRead/canWrite/canExecute） | String (JSON) |
| isDirectory(fileName) | 是否为目录 | Boolean |
| createDir(dirName) | 创建目录 | Boolean |
| deleteDir(dirName) | 删除目录 | Boolean |
| renameFile(oldName, newName) | 重命名 | Boolean |
| copyFile(srcName, dstName) | 复制（覆盖式） | Boolean |
| moveFile(srcName, dstName) | 移动 | Boolean |
| exists(path) | 判断路径存在 | Boolean |
| clearCache() | 清空插件 cache/ 目录 | void |
| clearPluginCache() | 同 clearCache | void |

Web 插件下载单次最多 **200 MiB**。目标为相对路径时写入插件 `data/`；绝对路径仍须满足共享存储路径限制。

文件选择器通过 `callHost('pickFiles', ...)` 打开多选。多选结果使用 `uris` 数组而不是单选的 `uri` 字段，回调参数仍为 JSON 字符串：`{ok:true, uris:[...]}`；取消时为 `{ok:false, uris:[], error:"user_cancelled"}`。

### 11.4 网络请求 API

```javascript
// HTTP 请求（均需 INTERNET 权限；success 仅在最终状态码为 2xx 且响应体读取成功时为 true）
UINPlugin.httpGet(url, callbackId);
UINPlugin.httpPost(url, jsonBody, callbackId);   // application/json
UINPlugin.httpPut(url, jsonBody, callbackId);
UINPlugin.httpDelete(url, callbackId);

// 下载文件（单次最多 200 MiB；相对路径写入插件 data/，绝对路径受共享存储路径限制）
UINPlugin.downloadFile(url, fileName, callbackId);

// Ping（线程内 ping -c 1 -W 5，失败回退 isReachable；回调含 host/ip/time）
UINPlugin.ping(host, callbackId);

// DNS 解析（回调 {"success":bool,"host":"...","ips":[]}）
UINPlugin.resolveDns(host, callbackId);
UINPlugin.dns(host, callbackId);        // 同 resolveDns
const ips = JSON.parse(UINPlugin.dnsLookup(host)); // 同步版 DNS 解析

// 网络状态
const net = JSON.parse(UINPlugin.getNetworkInfo());  // connected/type/subtype/isWifi/isMobile
UINPlugin.isNetworkAvailable();
UINPlugin.isWifiConnected();
UINPlugin.isMobileConnected();
UINPlugin.getIpAddress();   // 非 loopback IPv4，失败 "0.0.0.0"
const wifi = JSON.parse(UINPlugin.getWifiInfo());    // ssid/bssid/rssi/linkSpeed/frequency/ip/networkId
UINPlugin.getSignalStrength();                       // WiFi RSSI，无连接 -100
const op = JSON.parse(UINPlugin.getOperatorInfo());  // 运营商/Sim 信息
```

HTTP 非 2xx 响应仍包含 `statusCode` 和 `data`。网络错误、响应体读取失败或响应体超过 **20 MiB** 时返回 `{"success":false,"error":"..."}`；这些错误不保证包含状态码或响应体字段。

### 11.5 设备信息 API

```javascript
// 插件与宿主信息
const plugin = JSON.parse(UINPlugin.getPluginInfo());   // plugin.json 全字段
const pluginVersion = UINPlugin.getPluginVersion();     // 插件 versionName
const pluginVersionCode = UINPlugin.getPluginVersionCode(); // 插件 version
const appVersion = UINPlugin.getAppVersion();           // 宿主 versionName
const appVersionCode = UINPlugin.getAppVersionCode();   // 宿主 versionCode
const hostVersion = UINPlugin.getHostVersion();         // = getAppVersion()

// 设备标识
const androidId = UINPlugin.getAndroidId();        // ANDROID_ID
const deviceId = UINPlugin.getDeviceId();          // 需 READ_PHONE_STATE，未授权返回 "permission_denied"
const serial = UINPlugin.getSerialNumber();        // Build.getSerial()
const mac = UINPlugin.getMacAddress();
const fingerprint = UINPlugin.getFingerprint();    // Build.FINGERPRINT
const hw = JSON.parse(UINPlugin.getHardwareInfo());    // hardware/board/bootloader/radio/cpu_abi/...
const bootTime = UINPlugin.getBootTime();
const uptime = UINPlugin.getUptime();

// 设备基本信息
const model = UINPlugin.getDeviceModel();
const version = UINPlugin.getAndroidVersion();
const api = UINPlugin.getApiLevel();
const density = UINPlugin.getScreenDensity();
const device = JSON.parse(UINPlugin.getDeviceInfo());  // android/api/device/manufacturer/brand/.../packageName
const screen = JSON.parse(UINPlugin.getScreenSize());  // width/height/widthDp/heightDp

// 内存
const totalMem = UINPlugin.getTotalMemory();
const freeMem = UINPlugin.getFreeMemory();
const mem = JSON.parse(UINPlugin.getMemoryUsage());    // total/used/free/percentage

// CPU 与构建信息
const cpuInfo = UINPlugin.getCpuInfo();     // cat /proc/cpuinfo 原文
const buildInfo = JSON.parse(UINPlugin.getBuildInfo());

// 时间 / 语言
UINPlugin.getCurrentTime();                 // "yyyy-MM-dd HH:mm:ss"
UINPlugin.getCurrentTimestamp();            // System.currentTimeMillis()
UINPlugin.getSystemTime();                  // 同 getCurrentTimestamp
UINPlugin.getTimezone();                    // TimeZone 时区 ID
UINPlugin.getTimezoneOffset();              // 时区偏移（小时）
UINPlugin.isDaylightSaving();               // 是否夏令时
UINPlugin.getSystemLanguage();              // Locale.language
UINPlugin.getSystemCountry();               // Locale.country
UINPlugin.getLocale();                      // Locale.toString()
UINPlugin.getDisplayLanguage();             // Locale.displayLanguage

// 设备存储（内部存储分区）
UINPlugin.getTotalStorage();
UINPlugin.getFreeStorage();
UINPlugin.getUsedStorage();
UINPlugin.getStoragePercentage();

// 应用管理
UINPlugin.isAppInstalled('com.example.app');
UINPlugin.getAppName('com.example.app');
UINPlugin.getAppVersion('com.example.app');  // 指定应用的 versionName
UINPlugin.openApp('com.example.app');        // 启动应用
const appInfo = JSON.parse(UINPlugin.getAppInfo());  // 宿主自身 packageName/versionName/.../sharedUserId
```

### 11.6 传感器 API

| API | 说明 | 返回值 |
|-----|------|--------|
| getAccelerometer() | 加速度计（传感器信息，非实时值） | String (JSON) |
| getGyroscope() | 陀螺仪 | String (JSON) |
| getLightSensor() | 光线传感器 | String (JSON) |
| getProximitySensor() | 距离传感器 | String (JSON) |
| getMagneticField() | 磁场传感器 | String (JSON) |
| getOrientation() | 方向传感器 | String (JSON) |
| getPressureSensor() | 气压传感器 | String (JSON) |
| getTemperatureSensor() | 温度传感器 | String (JSON) |
| getHumiditySensor() | 湿度传感器 | String (JSON) |
| getAvailableSensors() | 可用传感器布尔表（accelerometer/gyroscope/magnetic/light/proximity/pressure） | String (JSON) |

**连续实时回调**

```javascript
// 开始监听（type 支持 accelerometer/gyroscope/magnetic/light/proximity/pressure）
// 启动成功先回调 {"success":true,...}，随后 onSensorChanged 持续回调 x/y/z 或 lux/distance/pressure/values + timestamp/accuracy
UINPlugin.startSensor('accelerometer', callbackId);

// 停止监听
UINPlugin.stopSensor();
```

### 11.7 系统 API

```javascript
// 打开系统页面
UINPlugin.openSettings();
UINPlugin.openAppSettings();        // 本应用详情页
UINPlugin.openWifiSettings();
UINPlugin.openBluetoothSettings();
UINPlugin.openLocationSettings();
UINPlugin.openUrl('https://example.com');  // 打开任意链接
UINPlugin.share('分享内容');

// 状态查询
UINPlugin.isAirplaneModeOn();
UINPlugin.isBluetoothOn();
UINPlugin.isWifiOn();
UINPlugin.isMobileDataOn();
UINPlugin.isLocationOn();
UINPlugin.isNfcOn();
UINPlugin.isAutoRotateOn();
UINPlugin.isDndOn();
UINPlugin.isDarkMode();

// 屏幕
const brightness = UINPlugin.getScreenBrightness();  // 异常返回 -1
UINPlugin.getAutoBrightness();                       // 是否为自动亮度
const displayInfo = JSON.parse(UINPlugin.getDisplayInfo()); // width/height/density/xdpi/...
const fontScale = UINPlugin.getFontScale();

// 电池（唯一电池方法）
const battery = JSON.parse(UINPlugin.getBatteryInfo()); // level/isCharging/status

// 音频
const volume = UINPlugin.getVolume();
const maxVolume = UINPlugin.getMaxVolume();
const volumePct = UINPlugin.getVolumePercentage();
const hasHeadphones = UINPlugin.isHeadphonesConnected();

// 剪贴板
UINPlugin.setClipboard('text');
UINPlugin.copyToClipboard('text');  // 同 setClipboard
UINPlugin.getClipboard();
UINPlugin.paste();                  // 同 getClipboard
UINPlugin.clearClipboard();

// 通知（渠道 plugin_notification_channel；Android 13+ 需通知权限）
UINPlugin.sendNotification('标题', '消息');
UINPlugin.cancelNotification(id);

// 插件页控制
UINPlugin.setTitle('新标题');
UINPlugin.setFullscreen(true);
UINPlugin.setKeepScreenOn(true);
UINPlugin.takeScreenshot();         // 需存储权限，保存到下载目录 screenshots/
UINPlugin.getPluginDir();           // 插件根目录绝对路径
UINPlugin.getPluginDataDir();       // 插件数据目录绝对路径（相对路径的 writeFile/readFile 根 = 插件目录下 data/；把写过的文件交给宿主时用它拼真实落盘路径；绝对路径可指向共享存储）
UINPlugin.getBackendStatus();       // "running:{port}" / "starting" / "unknown"
```

### 11.8 系统权限 API

> 7.1.0 起这些方法只用于**探测 / 请求宿主的系统权限**，不再校验 `plugin.json` 里的 `permissions` 声明。

```javascript
// 检查宿主是否已获得该 Android 权限（普通 + 特殊权限）
UINPlugin.checkPermission('android.permission.CAMERA');

// 请求单个系统权限（回调 {"success":bool, ...}）
// 单个未授权的特殊权限会直接打开系统设置，并立即返回 success:false；返回后用 checkPermission 重查
UINPlugin.requestPermission('android.permission.CAMERA', callbackId);

// 批量请求系统权限（JSON 数组字符串；特殊权限先显示引导，宿主恢复后重查）
UINPlugin.requestPermissions('["android.permission.CAMERA","android.permission.RECORD_AUDIO"]', callbackId);
```

批量权限已经全部获准时，回调可能仅含 `success` 与 `message`；需要请求时，`results` 只列出本轮处理的权限。

> 插件没有在 `plugin.json` 中声明权限也不会被拒绝；存储类探测按宿主实际能力回答，剪贴板伪权限恒为可用。

### 11.9 后端通信 API

```javascript
// 获取后端状态
const status = UINPlugin.getBackendStatus();   // "running:{port}" / "starting" / "unknown"

// 调用后端 API（请求 127.0.0.1 宿主动态端口 {path}，GET/POST/PUT/DELETE，回调 {"success":bool,"data":...}）
UINPlugin.callBackendApi('/api/compute', 'POST', JSON.stringify({
    expression: 'sum([1,2,3,4,5])'
}), callbackId);

// 检查后端就绪
function isBackendReady() {
    const status = UINPlugin.getBackendStatus();
    return status && status.startsWith('running:');
}
```

### 11.10 数据统计 API

```javascript
// 获取存储统计
const stats = JSON.parse(UINPlugin.getStorageStats());
// stats.kvCount, stats.fileCount, stats.totalFileSize, stats.cacheSize, stats.dataVersion

// 获取插件数据大小
const size = UINPlugin.getPluginDataSize();

// 获取数据版本
const version = UINPlugin.getDataVersion();

// 清空全部插件数据（KV + data/ + cache/）
UINPlugin.clearAllPluginData();

// 导出数据（返回 JSON：{pluginId,pluginName,version,exportTime,data:{...}}）
const exported = UINPlugin.exportData();

// 导入数据
UINPlugin.importData(exported);
```

### 11.11 位置与事件 API

**位置**（需 `ACCESS_FINE_LOCATION` 或 `ACCESS_COARSE_LOCATION` 权限，见 13.2；未授权时返回 `"permission_denied"`）：

```javascript
// 获取当前位置（同步，返回 JSON 字符串）
// 字段：latitude, longitude, accuracy, altitude, speed, bearing, provider, time
const loc = JSON.parse(UINPlugin.getLocation());

// 逆地理编码：经纬度 → 地址（同步，返回 JSON：address, country, ...）
const addr = JSON.parse(UINPlugin.getAddress(loc.latitude, loc.longitude));
```

**事件（宿主 → 页面）**：

```javascript
// 向页面派发自定义事件：宿主执行 window.dispatchEvent(new CustomEvent(name, {detail}))
// data 可为 JSON 对象/数组（原样透传）或普通字符串（自动转义）
UINPlugin.sendEvent('backend_status', JSON.stringify({ ready: true }));

// 页面侧用标准 DOM API 接收
window.addEventListener('backend_status', (e) => {
    console.log('事件数据:', e.detail);
});
```

> ⚠️ `UINPlugin.addEventListener(eventName, callbackId)` **是占位实现**：调用只会回调 `{"success":false,"error":"unsupported_use_window_addEventListener"}`，宿主从不主动向页面推事件。事件的真实通道是 `sendEvent`（→ `window.dispatchEvent`），页面侧请一律用 `window.addEventListener` 接收。

**其他桥方法**：

```javascript
const instanceId = UINPlugin.getInstanceId();  // 当前多开实例 ID（多实例下区分用）
UINPlugin.cancelVibration();                    // 停止进行中的振动（配合 callHost('vibrate')）
UINPlugin.callPlugin('some_method', '{}');      // 预留：跨插件调用，当前宿主仅记日志、无实际分发
```

---

### 11.12 图形会话 API（x11）

8.0.0 新增。`callHost('x11', ...)` 在选定的容器里起一个 X 会话，用内置查看器显示。Xvfb、x11vnc 和查看器都由宿主负责，插件不需要自己起 X，也不需要 `DISPLAY`。

```javascript
UINPlugin.callHost('x11', JSON.stringify({
    action: 'open',                 // open | attach | stop | list | install
    mode: 'app',                    // app | desktop
    command: 'gimp $1',             // $1 会替换成加好引号的文件路径
    file: '/storage/emulated/0/a.png',
    title: 'GIMP',
    width: 1280, height: 800,
    callbackId: 'x11-1'
}));

window.UINPluginCallbacks = window.UINPluginCallbacks || {};
window.UINPluginCallbacks['x11-1'] = function (json) {
    const r = JSON.parse(json);
    // 第一次：{ ok, sessionId, port, display, mode, backend }
    // 之后：{ event: 'exited' | 'failed' | 'stopped', sessionId, ... }
};
```

- `open` 启动会话并打开查看器，首次回调 `{ ok, sessionId, port, display, mode, backend }`；`attach` 显示当前会话；`stop` 结束会话；`list` 返回 `{ ok, apps: [{ name, exec, comment }] }`；`install` 只安装图形组件。
- 首次启动会装 Xvfb、x11vnc、xdotool、xterm、openbox 和字体，需要联网。
- 插件可以自带程序或 deb 包，在**自己的启动脚本**里装，不要指望宿主代装：`apt-get install -y /storage/emulated/0/UIN_Tool/plugins/<id>/pkg/app.deb`；proot-distro 容器里的插件目录挂载在 `/plugins/<id>/...`，共享存储也会一起绑定。
- 共享存储是 noexec：ELF 要先 `cp` 进容器再 `chmod +x`；shell 脚本可以直接 `sh <路径>` 运行。
- 宿主不校验插件自带包的架构、签名和许可证；请用 arm64 包，分发风险由插件作者承担。
- 没有单独的图形插件类型：X11 是宿主能力，任何 Web 插件或后端插件都能调用；原生插件没有 `callHost`，需要图形界面请改用 Web 插件壳。
- 可选 `backend`：`builtin`、`termux` 或 `termux_proot`；不填则跟随全局后端设置。`list` 与 `install` 同样接受该字段。
- 两个 Termux 后端需要先安装 Termux 并授予 `com.termux.permission.RUN_COMMAND` 权限，`termux_proot` 还需要用 `proot-distro` 创建容器。
- 会话输出会写进应用日志，可在日志页查看；Termux 后端还会写 `/storage/emulated/0/UIN_Tool/.uin/logs/backend_<key>.log`。

---

## 十二、打包与导入

### 12.1 打包方式

方式一：使用向导打包

1. 在「开发」页面点击「创建插件」
2. 按照向导完成配置
3. 在最后一步的「签名密钥」里选择默认密钥，或导入自己的 JKS / PKCS12
4. 点击「完成」
5. 系统自动生成 TPK 包并写入 JAR v1 签名
6. 位置：/storage/emulated/0/UIN_Tool/tpk/

方式二：手动打包

1. 将插件文件整理到文件夹中
2. 确保有 plugin.json 和必要文件
3. 压缩为 ZIP 格式
4. 重命名为 .tpk 扩展名
5. 用 `jarsigner`（或向导导出的密钥）补一次 JAR v1 签名

> 未签名的 TPK 仍可安装，但安装前会提示未签名；已签名的插件不能被无签名包更新。手工打包后请务必签名。

> 原生插件例外：应用内没有可用的 DEX 编译器，向导在打包阶段会直接失败并删除旧产物，不会生成占位 `plugin.dex` 或 TPK。原生插件请走「方式二」，并自行放入真实 `plugin.dex`。

### 12.2 文件结构

原生插件

```
plugin.tpk
├── plugin.json      # 必需
├── icon.png         # 可选
├── plugin.dex       # 必需（必须为真实 DEX；应用内不再生成占位文件）
├── src/             # 可选
└── res/             # 可选
```

> ⚠️ 应用内编译功能不可用：向导对原生插件会直接报错并删除旧产物，不会生成 TPK。请使用 PC 端编译出真实 `plugin.dex`，再按 12.1 的方式二手动打包。

Web 插件（无后端）

```
plugin.tpk
├── plugin.json      # 必需
├── icon.png         # 可选
└── web/             # 必需
    ├── index.html   # 必需
    ├── style.css    # 可选
    └── script.js    # 可选
```

Web 插件（带后端）

```
plugin.tpk
├── plugin.json      # 必需
├── icon.png         # 可选
└── web/             # 必需
    ├── index.html   # 必需
    ├── style.css    # 可选
    └── script.js    # 可选
```

> ✅ **v5.2.0 起打包器递归整包项目目录**：`web/`、`scripts/`、`scripts/backend/server.py`、`start.sh`、`res/`、`src/` 及任意资源全部打入 TPK（跳过隐藏文件与 `.tpk` 输出物）。参与打包的文件和目录不得为符号链接，检测到时打包失败，请先复制为真实文件或目录。Web 插件不存在 `web/index.html` 时自动生成默认页兜底。
>
> ℹ️ Web 插件的 `entry` 必须指向 HTML 页面（`web/index.html`）。v5.1.0 起向导创建「WebView + 后端」插件时已正确生成 `entry: "web/index.html"`，无需手动修改（旧版本向导曾误写为后端脚本路径，升级后生成的新插件不再有此问题）。

CUI 插件（v4.5.0 新增）

```
plugin.tpk
├── plugin.json      # 必需（uiType: "cui"）
├── icon.png         # 可选
└── scripts/         # 脚本目录
    └── script.py    # 终端启动脚本
```

> 打包规则（`packageTpk`，v5.2.0 起）：递归整包项目目录——显式添加 `plugin.json`、`icon.png`、`README.md`、真实 `plugin.dex`（以 `dex\n` magic 校验；没有真实 DEX 时中止打包），再递归打入 `web/`、`scripts/`、`res/`、`src/` 等全部目录；跳过隐藏文件与 `.tpk` 输出物，避免重复条目。Web 插件无 `web/index.html` 时自动写入默认页兜底。

### 12.3 plugin.json 完整字段

`plugin.json` 是插件的心脏，位于 `.tpk` 包根目录。宿主通过 `PluginInfo.fromJson()` 解析该文件，因此**字段名必须与下表完全一致**（区分大小写）。

#### 12.3.1 完整示例

一个带 Python 后端 + Proot 容器的 Web 插件完整示例：

```json
{
    "pluginId": "com.example.myplugin",
    "version": 2,
    "versionName": "2.1.0",
    "minHostVersion": 1,
    "name": "我的插件",
    "author": "开发者",
    "description": "插件描述",
    "notice": "首次打开显示的说明",
    "icon": "icon.png",
    "mainClass": "com.example.MainPlugin",
    "updateUrl": "https://github.com/UIN-Tool-Plugins/myplugin",
    "category": "工具",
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
        "label": "我的接收器",
        "mimeTypes": "text/*",
        "acceptText": true,
        "acceptUrl": true,
        "acceptFile": true
    }
}
```

> 以上为**向导生成的完整字段**（v5.5.0 起不再包含 `apiLevel`/`dependencies`/`backendKeepAlive`/`backendMaxRetries`/`backendLogLevel`/`maxMemory`/`maxCpuTime`/`maxConcurrentTasks`，这些字段仍可手动写入 plugin.json，见 12.3.3 / 12.3.5）。

#### 12.3.2 基础信息字段

| 字段 | 类型 | 默认值 | 必填 | 详细说明 |
|------|------|--------|------|----------|
| `pluginId` | string | `""` | ✅ | **插件唯一标识符**，域名倒序格式（如 `com.example.myplugin`）。用于插件目录名、数据隔离、启动路由，安装后不可随意更改。 |
| `version` | int | `1` | ✅ | 数字版本号，用于版本比较（升级检测）。升级插件时需递增。 |
| `versionName` | string | `1.0.0` | ✅ | 显示给用户的版本名。 |
| `minHostVersion` | int | `1` | ✅ | 最低宿主版本号（与宿主 Build 版本比较），不满足则提示升级宿主。 |
| `name` | string | `""` | ✅ | 插件显示名称，出现在插件列表、终端标题、快捷方式等。 |
| `author` | string | `""` | ❌ | 插件作者。 |
| `description` | string | `""` | ❌ | 插件功能描述，显示在插件管理页。 |
| `notice` | string | `""` | ❌ | 插件说明。首次打开插件时自动弹窗显示；选择「知道了」或「不再提示」后永久不再弹出，「稍后提醒」则下次打开再显示。 |
| `icon` | string | `icon.png` | ❌ | 图标文件名，相对插件根目录（建议 128x128 PNG）。 |
| `mainClass` | string | `""` | 原生✅ | **原生插件入口类完整类名**（如 `com.example.MainPlugin`）。宿主用 `DexClassLoader` 加载后 `loadClass(mainClass).newInstance() as PluginInterface` 实例化。Web/CUI 插件留空。 |
| `updateUrl` | string | `""` | ❌ | 插件更新页地址，仅作元数据展示；宿主不会据此检查更新。 |
| `apiLevel` | int | `21` | ❌ | 要求的最低设备 Android API 等级（与 `Build.VERSION.SDK_INT` 比较，低于它则拒绝安装）。 |
| `category` | string | `uncategorized` | ❌ | 插件分类名，用于插件管理页分类展示（缺省键为 `uncategorized`，界面按语言显示为「未分类」等）。 |
| `sourceId` | string | `""` | ❌ | 宿主写入：该插件**安装来源**的源 ID（配合源管理记录来自哪个仓库/镜像）；手动导入的插件为空。一般由宿主维护，勿手写。 |
| `signature` | string | `""` | ❌ | **已随 6.2.0 从模型/解析器移除**：写入该字段会被忽略，宿主不再读写它。7.1.0 起安装身份由 **TPK 的 JAR v1 签名证书**决定：同一插件更新时签名必须一致（换签名强警告、无签名包不能更新已签名插件）；安装后的文件篡改由目录完整性指纹单独检查。 |
| `uiType` | string | `native` | ✅ | 前端类型：`native`（原生 View）、`web`（WebView）、`cui`（全屏终端）。决定宿主的加载分支。 |
| `entry` | string | `web/index.html` | Web✅ | Web 插件入口页面（相对插件根目录，宿主用 `file://<pluginDir>/<entry>` 加载）。CUI 留空。必须指向 HTML 页面；v5.1.0 向导已正确生成，旧版生成的插件若 `entry` 指向脚本路径需手动改回。 |
| `permissions` | string | `""` | ❌ | **已废弃**。7.1.0 起不再参与任何放行或拒绝判断，仅保留解析以兼容旧插件；向导不再生成该字段。旧值仍支持逗号分隔字符串或 JSON 数组两种格式。 |
| `dependencies` | string | `""` | ❌ | 依赖插件 ID 列表。**两种格式均可**（逗号分隔字符串或 JSON 数组）。宿主仅在安装时记录缺失项日志，不会阻止安装或启动。 |
| `frontendConfig` | object | `{}` | ❌ | **预留字段**。随 JSON 正常读写（解析与序列化都已实现），但宿主**没有任何消费者** —— 填写后不产生任何行为，暂不建议使用。 |

#### 12.3.3 后端配置字段

> v5.1.0 起后端统一为「启动命令」模式（`backendStartCommand`），旧式按语言启动字段（`backendPort`/`backendEntry`/`backendBinary`/`backendPreCommand` 等）不再用于新式流程，插件加载时由 `migrateLegacyBackend()` 自动转换为 `backendStartCommand`。运行环境在「管理」页的「后端运行设置」中全局配置。向导可配置 `backendStartCommand`、`backendTimeout`、`backendHealthCheck`（v5.5.0 起向导精简，不再提供「后端保活」输入项）。

| 字段 | 类型 | 默认值 | 必填 | 详细说明 |
|------|------|--------|------|----------|
| `backend` | string | `""` | ❌ | 后端类型：`other`（统一启动命令模式）。留空表示无后端。旧值（`python`/`node`/`php` 等）加载时自动迁移为 `other`。 |
| `backendStartCommand` | string | `""` | web+后端✅ | **启动命令**：宿主以 `sh -lc` 在插件目录执行（依赖检测 + 启动后端）。留空时默认 `sh scripts/start.sh`。宿主注入 `$PORT`、`$PLUGIN_ID`、`$PLUGIN_DIR`、`$WORK_DIR`。 |
| `backendStartEntry` | string | `scripts/start.sh` | ❌ | 启动脚本在插件目录内的相对路径。 |
| `backendAutoStart` | boolean | `true` | ❌ | 打开插件时是否自动启动后端。 |
| `backendTimeout` | int | `30` | ❌ | 后端就绪等待超时（秒）。实际生效值按运行环境放宽（见 5.6）：内置 Debian 容器恒为 proot 容器 → `max(backendTimeout, 120)` 秒；实体 Termux proot → `max(backendTimeout, 120)` 秒；实体 Termux 本机 → `max(backendTimeout, 60)` 秒。 |
| `backendHealthCheck` | string | `/health` | ❌ | 健康检查端点路径。宿主轮询该路径返回 200 即视为就绪。 |
| `backendMaxRetries` | int | `3` | ❌ | **预留字段**。模型已声明、随 JSON 读写，但宿主当前未实现重试逻辑（失败即提示，不自动重试）。 |
| `backendLogLevel` | string | `info` | ❌ | **预留字段**。模型已声明、随 JSON 读写，但宿主当前未按其切换日志级别（日志固定输出，不读取该值）。 |
| `backendKeepAlive` | boolean | `false` | ❌ | 插件关闭后是否保持后端运行。`true` 时宿主不在 onDestroy 时停止后端。 |
| `backendEnv` | object | `{}` | ❌ | 随 JSON 正常读写，宿主会把它注入后端进程环境（`ProcessBuilder` env）：**内置 Debian 容器（proot）继承该环境、生效**；**实体 Termux 走 `RUN_COMMAND` intent，无环境变量通道、不透传** —— 该环境下需要变量时直接写进 `backendStartCommand`（如 `export KEY=value; ...`）。 |

> 旧式字段（**全部会被解析**并驱动 `getInstallCommand()` / `getCheckCommand()` / `getBackendCommand()`，加载时还会自动迁移为 `backendStartCommand`，不建议新插件使用）：`backendRuntime`（`termux`/`proot`）、`backendPort`、`backendEntry`、`backendPreCommand`、`backendBinary`、`backendInstallCmd`、`backendCheckCmd`、`backendPhpDocRoot`、`backendJavaClass`、`backendJavaJar`、`backendArgs`。

#### 12.3.4 外部内容接收（openWith，v5.4.0 新增）

`openWith`（意图中转）声明本插件可接收从系统「分享 / 用其他应用打开」传入的**文本、链接、文件**。声明后，插件会出现在系统分享面板的「UIN Tool」入口与应用内「选择接收插件」中转页中。**v5.5.0 起向导「基本信息」页可直接配置**（开关 + 接收者名称 + MIME 类型 + 文本/链接/文件接收开关）。

```json
"openWith": {
    "enabled": true,
    "label": "编写助手",
    "mimeTypes": "text/*,application/pdf",
    "acceptText": true,
    "acceptUrl": true,
    "acceptFile": true
}
```

| 字段 | 类型 | 默认值 | 必填 | 详细说明 |
|------|------|--------|------|----------|
| `enabled` | boolean | `true` | ❌ | 是否启用接收外部内容。`false` 时插件不出现在中转页与系统分享入口。 |
| `label` | string | `""` | ❌ | 在中转页显示的接收名称（留空则用插件 `name`）。 |
| `mimeTypes` | string | `""` | ❌ | 支持的文件 MIME 类型，**逗号分隔字符串或 JSON 数组均可**（如 `"text/*,application/pdf"`；v5.5.0 起 `parseStringList()` 兼容两种格式，旧版只认逗号串）。匹配规则：规则为 `*/*` 恒匹配；规则以 `/*` 结尾（如 `text/*`）则按类型前缀比较（大小写不敏感，规则值会转小写）；否则精确匹配；传入 MIME 为空或规则列表为空/含 `*/*` 表示接受任意。 |
| `acceptText` | boolean | `true` | ❌ | 是否接受纯文本（`ACTION_SEND` 的 `EXTRA_TEXT`）。 |
| `acceptUrl` | boolean | `true` | ❌ | 是否接受 URL / 链接（自动识别 `http(s)`、`magnet:` 或 `Patterns.WEB_URL`）。 |
| `acceptFile` | boolean | `true` | ❌ | 是否接受文件（`content://` / `file://`，含 `SEND_MULTIPLE` 多选）。 |

**匹配规则**：中转页按「内容类型」（`file` / `text` / `url`）先过滤 `enabled` 与 `accept*` 开关，再按 MIME 精确/通配匹配（规则 `*/*` 恒匹配；`xxx/*` 按类别前缀匹配，大小写不敏感；否则精确匹配；传入 MIME 为空、规则列表为空或含 `*/*` 视为接受任意）。始终展示候选列表（即使只有 1 个匹配插件）；无匹配时中转页提示「没有已安装的插件可以接收该内容」；多个匹配时展示可**实时搜索**（按 `label` / `pluginId` / `description` 过滤）的候选列表，用户点选后打开。

**文件落地**：能直通就直通。用户点选插件后，宿主先解析分享内容对应的真实文件；只要该文件在当前后端可见（内置 proot 默认按原路径挂载共享存储，实体 Termux 本机共享文件系统），就在 openData JSON 中写入原路径：`filePath` 与 `containerPath` 都是该绝对路径，`incomingName` 是原文件名，**不复制、不限大小**，插件改的就是原文件。
- **复制兜底**：只有拿不到真实路径的 `content://`、文件位于其他应用私有目录，或后端看不到该路径（实体 Termux + proot、关闭了内置 proot 的共享存储 bind）时，才复制进插件目录的 `.incoming/`。此时 `filePath` 指向副本，`containerPath` 为 `/plugins/<id>/.incoming/<文件名>`。
- **命名规则**：`<时间戳>_<消毒后原文件名>`；非法字符 `\ / : * ? " < > |` 及空白统一替换为 `_`，最长保留 120 字符，避免同名/含路径字符的文件互相覆盖。
- 兜底复制最多处理 50 个文件；复制失败（URI 过期 / 无读取权限）时对应文件仍保留原始 `uri`，但无 `filePath` / `containerPath`。`.incoming/` **不会自动清理**：Web 插件可用共享存储内的绝对路径调用 `deleteFile` 清理，或由**后端进程**清理（proot 内容器内执行 `rm -f /plugins/<id>/.incoming/*`）；原生插件可用 `getPluginDir()` 访问并自行清理。

**openData JSON 结构**（宿主注入，插件只读）：

| 顶层字段 | 类型 | 说明 |
|----------|------|------|
| `kind` / `type` | string | 内容类型：`file` / `text` / `url` |
| `when` | long | 接收时间戳 |
| `mime` | string | 发送方 intent 声明的 MIME（来自 `intent.type`）；`kind=file` 且未声明时按文件名扩展名猜测 |
| `url` | string | `kind=url` 时的链接 |
| `text` | string | `kind=text` 时的纯文本；`kind=url` 时若发送方在分享链接的同时还附带了 `EXTRA_TEXT`，也会带上 |
| `uri` / `name` | string | `kind=file` 时的原始 Uri（字符串）与显示文件名 |
| `filePath` | string | `kind=file` 时后端实际可见的文件绝对路径：能直通时为原路径，复制兜底时为 `.incoming/` 副本路径 |
| `incomingName` / `containerPath` | string | 文件名与后端可见路径；直通时为原文件名与原路径，复制兜底时为 `.incoming/` 内的文件名与容器路径（`kind=file`） |
| `files` | array | 多文件（`SEND_MULTIPLE`）时的数组，每项含 `uri` / `name` / `mime` / `filePath` / `incomingName` / `containerPath` |
| `streamCount` | int | 文件数量（多选时） |

> **「文本 vs 链接」判别**：分享的纯文本若被识别为链接（`Patterns.WEB_URL` 全串匹配，或以 `http://` / `https://` / `magnet:` 开头），宿主会归为 `kind` / `type = url` 并把 `url` 字段设为该文本；否则归为 `kind=text`。即「分享的是链接」与「分享的是正文」在进入插件前已自动区分。

**读取方式**：
- **Web 插件**：宿主在 WebView 创建完成时注入 `window.UINOpenData`（JSON 字符串）与 `window.getOpenData()`（等效函数，返回 JSON 字符串）；无数据时两者均为 `'{}'`。也可调用 `UINPlugin.getOpenData()`（`@JavascriptInterface`，等价返回，无数据返回 `{}`），`JSON.parse()` 后读取。
- **原生插件**：视图加载完成时宿主调用 `PluginInterface.onHostEvent("host.open", Bundle)`，Bundle 含 `instanceId`、`openDataJson`（JSON 字符串，可能为 null）、`multiInstanceEnabled`。
- 数据只随**当前会话**传递，**不持久化**；重新打开插件（无新的 intent）时 `getOpenData()` 返回 `{}`。

**宿主接收的 Intent-filter 一览**（`AndroidManifest.xml` 中 `PluginOpenDispatchActivity` 声明）：

| Action | MIME | 场景 |
|--------|------|------|
| `ACTION_SEND` | `text/*` | 分享纯文本 / 链接 |
| `ACTION_SEND` | `*/*` | 分享任意单文件 |
| `ACTION_SEND_MULTIPLE` | `*/*` | 分享多文件 |
| `ACTION_VIEW` | `*/*`（另有一组不带 MIME 的 `content` / `file` scheme） | 「用其他应用打开」任意文件 |

**外部应用直接唤起插件（不支持）**

`PluginHostActivity` 声明为 `exported="false"`，第三方应用不能直接向其发送显式 intent。外部应用统一通过 `PluginOpenDispatchActivity` 投递内容（`ACTION_SEND` / `ACTION_SEND_MULTIPLE` / `ACTION_VIEW`），由中转页让用户选择插件；`plugin_id` / `instance_id` / `open_data` 这组 extras 仅限应用内部使用。

#### 12.3.5 资源限制字段

> **预留字段**：模型声明并随 JSON 读写，但宿主当前未强制执行。v5.5.0 起开发向导**不再提供**这些输入项，也不写入向导生成的 plugin.json；手动编写 plugin.json 时仍可保留。

| 字段 | 类型 | 默认值 | 详细说明 |
|------|------|--------|----------|
| `maxMemory` | int | `512` | 后端内存上限（MB，预留，暂不强制）。 |
| `maxCpuTime` | int | `60` | 后端 CPU 时间上限（秒，预留，暂不强制）。 |
| `maxConcurrentTasks` | int | `5` | 并发任务数上限（预留，暂不强制）。 |

#### 12.3.6 各类型最小配置

**原生插件**

```json
{
    "pluginId": "com.example.native",
    "name": "原生示例",
    "version": 1,
    "versionName": "1.0.0",
    "uiType": "native",
    "mainClass": "com.example.MainPlugin"
}
```

**Web 插件（无后端）**

```json
{
    "pluginId": "com.example.web",
    "name": "Web示例",
    "version": 1,
    "versionName": "1.0.0",
    "uiType": "web",
    "entry": "web/index.html"
}
```

**Web 插件（带后端）**

```json
{
    "pluginId": "com.example.webapi",
    "name": "Web后端示例",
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

**CUI 插件**

```json
{
    "pluginId": "com.example.cui",
    "name": "CUI示例",
    "version": 1,
    "versionName": "1.0.0",
    "uiType": "cui",
    "entry": "",
    "backendPreCommand": "python3 scripts/script.py"
}
```

### 12.4 导出内置模板（v4.5.0）

在「开发」页面点击「**导出模板**」，应用会将内置的打包插件从 `assets/test_plugins/`（debug 与 release 构建均内置，便于用户借鉴）复制到 `/storage/emulated/0/UIN_Tool/templates/`，并自动生成 `README.txt` 说明。这些模板可直接导入体验，覆盖 CUI 终端、自定义后端、Termux 后端、全接口测试、原生插件、Web 纯前端等类型。

> 这些测试插件用 `tools/test-keys/test-plugins-v2.jks` 里的公开测试密钥签名（别名与口令见该目录的 README）。该密钥在 debug 与 release 构建里都不是官方锚点，导入时会按「未知签名」要求确认。只有用正式 release 证书签名的插件才会被识别为官方。

> 内置模板已全部改用当前桥 API：提示与弹窗统一走 `UINPlugin.callHost('toast' / 'alert', ...)`，权限探测统一走 `UINPlugin.checkPermission(...)`，不再调用 `showToast` / `showAlert` / `checkCapability` / `hasPermission` 等旧方法。

> 本次同时更换了模板签名密钥。已经导入过旧版内置模板的用户，在更新时会看到「签名者已变更」，需要重新确认一次。

| 模板文件 | 说明 |
|----------|------|
| `com.example.cuitest.tpk` | CUI 终端插件示例（全屏终端执行脚本） |
| `com.example.othertest.tpk` | 自定义后端插件示例（other 模式，启动命令拉起） |
| `com.example.termuxtest.tpk` | Termux 后端插件示例（Python 后端） |
| `com.test.allapi.tpk` | 全接口测试插件 |
| `com.uin.compression.tpk` | 文件压缩工具插件示例（Web + 后端） |
| `NativeTestPlugin.tpk` | 原生插件示例 |
| `web_plugin_template.tpk` | Web 纯前端插件模板（无后端，无 `plugin.dex`/`src/`） |

---

## 十三、发布到插件仓库

### 13.1 仓库要求

| 要求 | 说明 |
|------|------|
| 仓库名称 | 建议为插件 ID（如 `com.example.myplugin`） |
| 仓库描述 | 建议为插件名称 |
| 索引文件 | 仓库根目录的 `source.json`（宿主按源配置的 owner/repo/branch 拉取，约 5 分钟缓存） |
| 插件条目 | `plugins` 数组，至少包含 `pluginId`、`name`、`version`、`versionName`、`tpkPath` |
| TPK 位置 | `tpkPath` 为相对仓库根目录的路径；下载地址 = 源 base URL + `tpkPath` |
| 下载大小 | 仓库下载包含 512 MiB 大小检查；未知响应长度的续传尚不保证最终合并文件统一受此总量限制 |
| 图标 | `iconPath` 指向图标（PNG）；推荐同时提供 `iconSha256`（小写 hex）。宿主下载后按摘要校验，不一致就不显示也不写缓存 |
| 仓库可见性 | 必须是公开仓库 |

> 说明：宿主**不再逐仓库分页拉取** —— 插件列表按**源索引**获取（每个源维护自己的 `source.json`，宿主用 `SourceIndexFetcher` 拉取并聚合，约 5 分钟缓存，条目带官方 / 社区信任级别）；只有「应用自身更新检查」才调 GitHub Releases 接口（`per_page=30`）。

### 13.2 发布步骤

1. 创建公开 GitHub 仓库（可放在 UIN-Tool-Plugins 组织中），仓库名建议为插件 ID
2. 上传 `.tpk`（例如 `plugins/<pluginId>/<version>.tpk`）
3. 在仓库根目录维护 `source.json` 的 `plugins` 数组，填写 `pluginId`、`name`、`version`、`versionName`、`tpkPath`、`iconPath` 等字段
4. 在「管理 → 插件源」中把该仓库加入源列表（或提交到官方 / 社区源）
5. 发布新版本时递增 `version` 并更新 `tpkPath`；宿主按 `version` 比较是否有更新
6. GitHub Release 的 Tag / Assets 只用于**应用自身**的更新检查，不参与插件分发

---

## 十四、终端功能

### 14.1 概述

UIN Tool 内置完整的终端环境，核心引擎基于内置的 Debian 容器（proot）。

### 14.2 终端特性

| 特性 | 说明 |
|------|------|
| Shell | 默认 bash；zsh、fish 等可用 `apt install` 自行安装 |
| 包管理器 | `apt`（Debian/Ubuntu 软件源；内置终端基于 PRoot 容器，rootfs 随应用离线内置） |
| 开发工具 | gcc、clang、make、git |
| 脚本语言 | Python、Node.js、Ruby 等（`apt install` 安装） |
| 网络工具 | curl、wget、openssh |
| 多会话 | 支持多个终端会话同时运行 |

终端环境变量（内置 PRoot 容器，见 `ProotRuntime`）：`HOME=/root`、`PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin` 等，rootfs 挂载于应用私有目录，会话由 `SimpleTerminalActivity` 持有，页面销毁/重建不会中断。**注意**：`HOME=/data/data/com.UIN.Tool/files/home`、`PREFIX=.../files/usr`、`PATH=$PREFIX/bin` 是**外部 Termux** 后端的遗留变量，内置终端并不使用。

### 14.3 常用命令

```bash
# 更新软件源（Debian 源）
apt update

# 安装 Python
apt install python3

# 安装 Node.js
apt install nodejs

# 安装 git
apt install git

# SSH 连接服务器
ssh user@hostname
```

---

## 十五、UI 个性化开发

### 15.1 颜色系统

```kotlin
val uiConfig = UIConfig.getInstance()

// 获取颜色
val primaryColor = uiConfig.getPrimaryColor()
val textPrimaryColor = uiConfig.getTextPrimaryColor()

// 更新颜色
uiConfig.updateColor("primary", "#FF1A3A4A")

// 保存配置
uiConfig.saveConfig()
```

### 15.2 颜色配置项

| 分类 | 颜色项 |
|------|--------|
| 主色调 | primary, primary_dark, primary_light, accent |
| 辅助色 | success, warning, error, info |
| 文本色 | text_primary, text_secondary, text_hint, text_primary_inverse |
| 背景色 | background, surface, surface_variant |
| 边框色 | divider, glass_background, disabled |
| 系统栏 / 导航 | status_bar, navigation_bar, nav_selected, nav_unselected |

### 15.3 形状配置

```kotlin
// 获取圆角
val cornerRadius = uiConfig.getCardCornerRadius()
val buttonRadius = uiConfig.getButtonCornerRadius()

// 更新圆角
uiConfig.updateShape("cardCornerRadius", 16)
uiConfig.updateShape("buttonCornerRadius", 12)
```

### 15.4 特效与皮肤配置（v8.3.0 更新）

| 特效 | 说明 |
|------|------|
| 皮肤 | 默认（Material 3）/ 新拟态 / Miuix（实验）/ 液态玻璃四套并列，选择即整套切换；Miuix 与液态玻璃首次进入时继承当前配色和效果，之后独立保存（v8.3.0 新增液态玻璃） |
| 渐变背景 | 全局渐变背景，支持单选/多选模式与 6 方向设置（v5.3.0 新增） |
| 玻璃效果 | 毛玻璃质感的 UI 组件（半透明背景、无边框、无阴影） |
| 新拟态风格 | 柔和凹凸光影效果的 UI 组件（v5.6.0 新增，与玻璃效果互斥） |
| 波纹效果 | 点击波纹反馈开关 |
| 半透明效果透明度 | 玻璃效果 / 新拟态效果的 alpha 透明度调节（v5.6.0 新增） |

**皮肤切换（v8.3.0 更新）**：

- 入口在「管理」→「UI 个性化」→「风格」，四张样式卡并列，选中哪张就整套切到哪套，四者互斥
- 默认 / 新拟态 / Miuix / 液态玻璃各自保存一份配置（颜色、形状、字体等），切换时不互相覆盖；语言、导航顺序、小部件与渐变属于全局设置，会跟随切换
- **Miuix 与液态玻璃都是形态皮肤，不是固定调色板**：首次进入时继承当前配色和效果，后续切换恢复各自配置；深浅模式与渐变等全局设置保持共享
- Miuix 形态包括：居中大标题顶栏（上滑折叠）、胶囊按钮、squircle 卡片与弹窗、较大字号、按压缩放反馈、弹性回弹、下拉刷新与快速滚动条
- 液态玻璃形态包括：页面背景采样、胶囊按钮、24dp 卡片、28dp 弹窗、16dp 输入框与 1dp 高光边；Android 12 起支持模糊，Android 13 起支持折射，Android 11 及以下使用半透明主题色；关闭玻璃效果时不采样背景
- 首次进入液态玻璃时使用带版本号的形态预设；后续预设升级可迁移形态配置
- 旧版 `enableMiuix` / `enableNeumorphism` 开关仍兼容：打开开关等同于选择对应风格，设置页会互斥同步
- 系统导航栏默认跟随页面背景色；只有用户显式改过 `navigation_bar` 时才使用自定义颜色

### 15.5 多语言支持（v5.6.0 新增）

支持在应用内直接切换显示语言（中文/英文等），无需更改系统语言。语言配置参与保存/重置/导出/导入。

---

## 十六、调试技巧

### 16.1 日志输出

原生插件：

```kotlin
import com.UIN.Tool.log.Logger

Logger.i("TAG", "信息")
Logger.e("TAG", "错误", exception)
```

Web 插件：

```javascript
UINPlugin.callHost('log', '调试信息');
console.log('控制台输出');
```

后端 Python：

```python
print("调试信息")
```

### 16.2 查看运行日志

· 在「管理」→「开发工具」中查看（含运行日志与开发者选项）
· 崩溃日志自动保存，下次打开应用自动跳转到该页面
· 日志位置：/storage/emulated/0/UIN_Tool/logs/

### 16.3 WebView 远程调试

1. 在 Chrome 浏览器打开 chrome://inspect
2. 选择目标设备与 WebView 页面，即可断点、查看控制台与网络

> **注意**：本应用**未启用** `setWebContentsDebuggingEnabled`，标准 chrome://inspect 目前**发现不了**本应用的 WebView。排查插件页问题请优先用「管理」→「运行日志」的 **logcat 来源**（含库直接写 logcat 的异常）。

---

## 十七、常见问题

### 17.1 Q1-Q15

Q1: 插件导入失败？

可能原因：文件不是有效的 .tpk 格式、缺少 plugin.json、JSON 格式错误、签名验证失败。

Q2: 原生插件编译失败？

当前状态：原生插件编译功能暂时禁用。建议使用 Web 插件替代。

Q3: Web 插件修改后不生效？

Web 插件修改 HTML/CSS/JS 后，关闭并重新打开插件即可，无需重新编译。

Q4: 插件无法调用宿主权限？

7.1.0 起插件不再声明权限。插件需要系统权限时，宿主会走系统运行时权限弹窗；也可在「管理」→「应用权限」中查看和申请宿主自身的权限。

Q5: 如何调试插件？

使用 Logger 输出日志，在「管理」→「运行日志」中查看（含 logcat 来源）。本应用未启用 WebView 远程调试，chrome://inspect 无法发现插件页。

Q6: 插件数据存储在哪里？

数据存储在 /storage/emulated/0/UIN_Tool/plugins/{pluginId}/data/ 目录，KV 数据存储在 SharedPreferences 中。

Q7: 更新插件会丢失数据吗？

不会。更新插件时自动保留 data/ 目录，用户数据不丢失。

Q8: 插件权限状态会持久化吗？

不会再有单独的插件权限状态。插件声明式权限已删除，插件能否使用某项能力只取决于宿主是否已获得对应的 Android 系统权限。

Q9: Web 插件支持哪些 API？

支持 170+ 个 API，涵盖存储、文件、网络、设备信息、传感器、系统操作、权限等。

Q10: 如何导出插件数据？

Web 插件可使用 UINPlugin.exportData() 导出所有数据为 JSON 格式。

Q11: 如何清除插件数据？

Web 插件可使用 UINPlugin.clearStorage() 和 UINPlugin.clearCache()。

Q12: 如何重置插件权限？

已无插件权限可重置。7.1.0 起声明式权限删除，旧接口（`getPermissionState` / `setPermissionState` / `clearPermissionState` 等）仅为兼容保留且不再生效。需要撤销系统权限时，去系统设置里修改宿主应用的权限。

Q13: CUI 插件脚本如何获取插件 ID 和目录？

宿主会自动注入 `PLUGIN_ID`、`PLUGIN_DIR`、`WORK_DIR`（有后端时还有 `PORT`），脚本里直接使用即可。需要不同的值时可以在启动命令中自行 export 覆盖。

Q14: 如何导出内置插件模板？

在「开发」页面点击「导出模板」，内置的 7 个打包插件会被复制到 `/storage/emulated/0/UIN_Tool/templates/`，并生成 README.txt。

Q15: 导出模板一直显示「导出中...」？

旧版本有该问题，v4.5.0 已修复：导出改为后台线程执行，完成后自动复位状态。

---

## 十八、最佳实践

### 18.1 命名规范

· 插件ID：域名倒序，如 com.example.myplugin
· 类名：PascalCase，如 MainPlugin
· 包名：与插件ID一致

### 18.2 性能优化

· 避免在 onCreateView 中执行耗时操作
· 使用协程处理异步任务
· Web 插件优化图片和 CSS 选择器
· 传感器使用后及时停止

### 18.3 数据存储最佳实践

· 使用 setStorageJSON 存储复杂数据结构
· 定期清理缓存数据
· 敏感数据不要明文存储
· 使用 exportData 和 importData 备份用户数据
· 插件版本升级时注意数据兼容性

### 18.4 安全性

· 不要存储敏感信息明文
· 验证输入数据
· 使用 HTTPS
· 验证文件路径防止目录遍历

### 18.5 版本管理

· 使用语义化版本号
· 在 `source.json` 中维护正确的 `version` 与 `tpkPath`

---

## 十九、文件管理器

文件管理器是内置的独立文件页（侧边栏「文件」入口），支持双窗格、归档内浏览、回收站、远程 FTP/HTTP、后台任务与多种内置查看器。本章描述它的实际行为；插件开发接口见前面的章节。

### 19.1 界面与导航

- **顶栏**：左侧 ☰ 打开侧边栏；标题显示**活动窗格**的完整路径，点按弹出「跳转路径」，长按复制路径。
- **右上菜单**：刷新、搜索、过滤、排序方式、添加/取消书签、设为首页、交换窗口、设置、退出文件管理器。
- **底栏**：后退、前进、新建、同步（把当前窗格同步到另一窗格）、上一级。进入多选后切换为全选、反选、退出多选、选择同类型。
- **侧边栏**：分三段 —— 存储（内部存储卡片，显示已用/总量）、打开（编辑器、终端、提取安装包）、管理（后台任务、回收站、设置、远程管理）。
- **双窗格**：默认布局可在设置中选单窗格或双窗格；分隔条比例支持固定、可变（拖动后记住）、默认（每次进入复位）。
- **单窗格**：返回键可设为「先返回上一级」或「直接退出」，并可选择是否记住上次目录。
- **根目录范围**：设置 → 根目录可在「内部存储」与 `/` 之间切换。受限的 `Android/data`、`Android/obb` 通过零宽字符路径直接读取；`/`、`/data`、`/data/app` 一级列不出时，用挂载点与已安装包信息拼出目录树，已知完整路径的子目录可正常浏览。

### 19.2 浏览、排序与过滤

- **排序**：按名称、大小、日期或类型，支持升序/降序、目录优先；可只对当前目录生效，不影响其他目录。
- **过滤条**：只过滤当前窗格、输入即生效，不递归。纯文本按名称匹配，`/pattern/` 按正则匹配，前缀 `!` 表示取反。
- **搜索**：可递归子目录、区分大小写、使用正则、匹配文件内容，并限定最小/最大字节数；结果数量有上限（可设为无限制）。结果面板支持「在结果中搜索」二次过滤，二次过滤**只匹配名称**。
- **隐藏项**：系统隐藏（点开头）与手动隐藏（长按菜单）分别控制是否显示。
- **书签与历史**：菜单可添加/取消当前目录书签；书签与访问历史都在底栏上滑打开的抽屉里，按分组管理。

### 19.3 文件操作

- **动作菜单**：长按文件或目录打开，包含复制、移动、删除、重命名、属性、选择、分享、打开方式、对比、隐藏、书签，以及按文件类型出现的压缩、解压、添加到归档。
- **复制 / 移动**：双窗格下短按「复制 / 移动」会直接送到另一窗格当前目录；单窗格、对面不可写、两边同目录或对面停在归档里时，退回「拿起 → 走到目标目录再粘贴」，右下角浮出粘贴按钮。长按始终是「拿起」。
- **批量重命名**：支持模板（`#p` 原名、`#e` 后缀、`#n` 序号、`#z` 补零序号、`#f` 全名、`##` 字面井号）或查找替换（可用正则与 `$1` 捕获组），并可统一大小写；执行前有预览，空名、斜杠、重名、已存在都会拦截。
- **属性**：名称、父目录、类型、大小、修改时间、MIME，长按任意一行复制该值；文本文件额外显示行数与字符数。
- **覆盖备份**：开启后，被覆盖的文件会先复制到回收站，保留最近 200 份，且总量不超过 2 GB。

### 19.4 回收站

- 默认开启。删除的文件进入 `/sdcard/UIN_Tool/trash/deleted/<id>/`，而不是直接消失。
- 容量上限为 **500 项 / 4 GB**，超出后按最旧优先清理。
- 支持还原（原路径被占用时以新名称还原）、彻底删除、清空回收站（同时清掉覆盖备份）。
- 关闭回收站后，删除默认变为永久删除；已在回收站里的条目仍可还原。

### 19.5 压缩包与解压

- **可写格式**：zip（支持密码、分卷，可向已有包追加条目）与 7z（支持密码与加密文件名，只能新建，不能修改已有包）。
- **只读格式**：rar 与 tar 系（`.tar`、`.gz`、`.bz2`、`.xz`、`.zst`）。
- 点开归档进入**归档内浏览**：文本条目可直接用内置编辑器打开并写回原归档；可在写入前保留 `.bak` 备份。加密归档需先输入密码。
- **解压目标**：另一窗格、解压到新建文件夹、自定义目录；可选择保留时间戳、解压完成后删除源归档。
- 嵌套归档不能直接进入，需要先解压外层。

### 19.6 远程管理

- 提供 FTP 与 HTTP 两个独立服务，各自启停，可设置端口、共享目录、账号与密码；共享目录留空时默认只共享 `UIN_Tool/share`，不再暴露整个内部存储。
- 没填账号或密码时，启动前会自动生成随机密码并提示一次；界面同时提示 FTP/HTTP 明文传输凭据的风险。
- **HTTP**：浏览器可浏览目录、下载文件（支持 `Range`，视频可拖动进度）、勾选后打包为 zip 下载、新建文件夹、通过网页表单上传。
- **FTP**：可用电脑上的 FTP 客户端连接。
- 服务运行时会显示常驻通知；连接日志可随时查看。

### 19.7 任务中心

- 复制、移动、压缩、解压等耗时操作可以收起到后台继续执行。
- 侧边栏「后台任务」列出正在运行的操作，可查看进度与取消。
- 完成或失败会给出提示；遇到同名冲突时逐个询问处理方式。

### 19.8 文件对比

- 可对比两个文件、两个目录，或两个归档。
- **模式**：FAST（大小与时间）、NORMAL（分块校验）、EXACT（逐字节/哈希）；超大文件有预算保护，超出会提示。
- **文本视图**：仅看差异、忽略大小写、忽略空白、上一处/下一处差异跳转。
- **目录对比**：列出相同、不同、仅左侧、仅右侧的文件。
- **归档对比**：按条目内容哈希比较，加密归档需先打开并输入密码。

### 19.9 内置查看器与打开方式

- **Markdown**：内置阅读页渲染，磁盘上的 `.md` 可直接打开。
- **图片**：捏合缩放、双击放大、目录内左右翻页、EXIF 方向校正、GIF/动图播放。
- **字体**：预览字体家族与样式，按码位浏览字形，可跳转到指定码位。
- **密钥库**：查看 JKS、PKCS12、BKS，并可在格式之间转换。
- **十六进制**：分页查看与编辑二进制内容。
- **APK**：查看包名、版本、SDK、权限、签名证书与校验结果；也可从侧边栏「提取安装包」批量提取。
- **打开方式**：长按选择「打开方式」，可使用内置查看器、内置编辑器、定位到文件管理器、交给插件，或交给容器里的 Linux 图形程序；插件与 Linux 应用行可长按设为该后缀默认，「打开方式管理」可调整候选与默认项。

### 19.10 设置项

| 分组 | 项目 |
|------|------|
| 浏览 | 默认起始目录、默认布局（单/双窗格）、窗格比例、默认排序与顺序、行密度、搜索结果上限、显示系统隐藏项、显示手动隐藏项、多行文件名、回收站、覆盖备份 |
| 返回 | 返回键行为（先上一级 / 直接退出）、记住上次目录 |
| 杂项 | 根范围（内部存储 / 根 `/`）、只读归档提示、写入前 `.bak` 备份、清理缓存 |
| 解压 | 速度档位、保留时间戳、解压目标、解压后删除源归档（在解压对话框中设置） |

---

## 二十、图形插件开发（Xvfb + VNC）

v8.0.0 起，宿主内置图形会话能力：容器里的 Xvfb 提供虚拟显示，x11vnc 把它转成 VNC，内置查看器直接显示。插件不需要自己起 X，也不需要安装 VNC 客户端。

### 20.1 分层结构

| 层 | 位置 | 职责 |
|----|------|------|
| 会话引擎 | `gui/GuiSessionManager.kt` | 选后端、装组件、分配 display/端口、起进程、维护状态与进度 |
| 脚本生成 | `gui/GuiScripts.kt` + `assets/gui/*.sh` | 拼装安装 / 会话 / 程序列表脚本，填充占位符 |
| RFB 客户端 | `gui/vnc/RfbClient.kt`、`VncConnection.kt` | 握手、帧解码、输入发送、断线重连 |
| 查看器 | `ui/screen/gui/` | Compose 页面、手势、工具栏、触摸板、剪贴板 |
| 插件桥 | `plugin/PluginJSInterface.kt` 的 `x11()` | 把 `callHost('x11', ...)` 转成 `GuiSessionManager` 调用 |

关键约束：

- 同一时间只有一个活动会话；启动新会话会替换旧会话。
- 退出查看器不结束会话，由 `GuiSessionService` 前台服务保活。
- VNC 只监听本机回环，无密码；插件拿不到也不需要密码。
- 输入消息走 `rfb-writer-<port>` 单线程，不能直接在 Compose 主线程写 socket。

### 20.2 会话状态机

`GuiSessionState` 的流转：

```
Idle → Preparing → Ready → Exited
                 ↘ Failed
```

- `Preparing` 期间 `GuiSessionManager.progress` 持续输出安装/启动日志，启动器逐行显示。
- `Ready` 携带 `GuiSession`（id、display、port、backend、mode、尺寸、命令）。
- `Exited` / `Failed` 带退出码或错误与日志尾；查看器会就地显示，不会直接跳回启动器。
- `GuiSessionManager.restart(context)` 复用最近一次请求重启；插件侧用 `attach` 接回当前会话。

### 20.3 脚本与安装约定

脚本全部放在 `app/src/main/assets/gui/`，用 POSIX `sh` 编写，不能依赖 bash：

| 文件 | 作用 |
|------|------|
| `provision_builtin.sh` | Debian / proot-distro：换源、`apt-get update`、dpkg 预修复、安装图形包 |
| `provision_termux.sh` | Termux 本机：`pkg install x11-repo`、Xvfb、x11vnc、openbox、xterm |
| `session.sh` | 启动 Xvfb、x11vnc，等待端口，执行 `__MAIN_COMMAND_BLOCK__`，退出时清理 |
| `list_apps.sh` | 读取 `.desktop`，用 `@@FILE` 分隔输出 |
| `install_desktop.sh` | 安装完整桌面（XFCE / LXDE） |

`GuiScripts.session()` 负责替换 `__PROVISION_SCRIPT__`、`__DISPLAY__`、`__PORT__`、`__WIDTH__`、`__HEIGHT__`、`__MAIN_COMMAND_BLOCK__`。桌面模式的主命令块会优先启动用户安装的 XFCE / LXDE，找不到时退回 openbox；没有窗口管理器时退化为「等 X 结束」。

`session.sh` 会把 `DISPLAY`、`XDG_RUNTIME_DIR` 写成 `${TMPDIR:-/tmp}/.uin-session-env-<display>`，桌面模式再追加 `DBUS_SESSION_BUS_ADDRESS`、`XDG_CURRENT_DESKTOP` 等；`GuiScripts.appInSession()` 启动前先 source 这个快照，所以从程序面板再开的程序与桌面共用同一个显示和会话总线，不会因为找不到 dbus 而秒退。

内置容器通过 `ProotRuntime` 启动，必须启用 link2symlink（`-l` + `PROOT_L2S_DIR=<rootfs>/.l2s`），否则 dpkg 在 Android 私有目录会因 `link(2)` 被拒而失败。Termux 后端通过 `SharedSupervisor` 派发脚本；`termux_proot` 的容器由 proot-distro 管理。

完整桌面（XFCE / LXDE）在 provision 阶段还会幂等补齐 `adwaita-icon-theme`、`hicolor-icon-theme`、`librsvg2-common`、`shared-mime-info`、`dbus-x11`，并重建 gdk-pixbuf loaders / mime 缓存（`gdk-pixbuf-query-loaders` 缺失时补 `libgdk-pixbuf2.0-bin`）。缺这些包时 `xfce4-panel` 会报 `Could not load a pixbuf from icon theme`，随后 libwnck 断言失败、进程 abort，用户看到的就是「进桌面黑屏」。桌面启动前还会导出 `XDG_CURRENT_DESKTOP` / `XDG_SESSION_TYPE=x11` / `DESKTOP_SESSION`，用 `dbus-launch` 建立会话总线（缺总线时 xfce4-session 会报 `org.a11y.Bus` / ConsoleKit 告警），并通过 `xfconf-query` 关闭 Xvfb 下不可用的 xfwm4 合成器。桌面进程的标准输出与错误写入 `$logdir/uin-desktop.log`；如果在 15 秒内退出或返回非 0，会话会打印该日志尾部并自动回退 Openbox。

### 20.4 插件调用

完整的字段与回执说明见 [11.12 图形会话 API（x11）](#1112-图形会话-apix11)；这里只给最小示例：

```javascript
UINPlugin.callHost('x11', JSON.stringify({
    action: 'open',
    mode: 'app',                 // app | desktop
    command: 'gimp $1',          // $1 替换为加引号的文件路径
    file: '/storage/emulated/0/a.png',
    width: 1280, height: 800,
    backend: 'builtin',          // 可省略，跟随全局设置
    callbackId: 'x11-1'
}));

window.UINPluginCallbacks = window.UINPluginCallbacks || {};
window.UINPluginCallbacks['x11-1'] = function (json) {
    const r = JSON.parse(json);
    // 首次：{ ok, sessionId, port, display, mode, backend }
    // 之后：{ event: 'exited' | 'failed' | 'stopped', ... }
};
```

- `open` / `attach` / `stop` / `list` / `install` 五个动作。
- `open` 成功后宿主会自动打开查看器；插件不需要自己导航。
- `install` 只装组件，不起会话，适合在插件首次运行时预热。
- 原生插件没有 `callHost`；需要图形界面时用 Web 插件壳，或在原生插件里直接调用 `GuiSessionManager`（不推荐，跨进程/生命周期要自己处理）。

### 20.5 扩展桌面环境

新增一套桌面环境只需要三步：

1. 在 `GuiDesktopProfile` 里加枚举值，并给出 `id`。
2. 在 `GuiScripts.installDesktop()` 里补 Debian 与 Termux 的包名。
3. 在 `GuiScripts.session()` 的 `startCommand` 里补启动命令。

注意：

- 启动命令必须能在前台等待（`startxfce4`、`startlxde` 都会阻塞到桌面退出）；不要 `&` 后立刻返回，否则脚本会马上清理 X。
- 桌面环境启动后会写 `${TMPDIR:-/tmp}/.uin-de-<display>` 标记；`appInSession` 看到这个标记就不会再补 openbox，避免和桌面自带的窗口管理器抢边框。
- 标记与 `.uin-wm-<display>` 都放在 `TMPDIR`，容器重启后自然失效。
- 所有后端都支持完整桌面：Termux 本机走 `pkg`，内置容器与 `termux_proot` 走容器内的 `apt`（因此 proot 需要 Debian / Ubuntu 系 rootfs）。新增桌面环境时，确认对应后端有可用的启动命令（`startxfce4` / `startlxde`），会话脚本会自动检测并在缺失时回退 Openbox。

### 20.6 调试与排查

- 日志 tag：`GuiSessionManager`（会话生命周期）、`GuiExec`（脚本输出）。
- 内置后端的完整脚本日志在 `cacheDir/gui/*.log`；Termux 后端在 `/storage/emulated/0/UIN_Tool/.uin/logs/backend_<key>.log`。
- 端口由宿主分配，插件只用回执里的 `port`；不要硬编码 5900。
- 断线由 `VncConnection` 自动重连（最多 12 次，退避 400/800/1500/3000ms），也可调用 `retryNow()`。
- 常见失败：容器未初始化（`container_not_ready`）、Termux 未授权（`supervisor_not_ready`）、dpkg 中断（日志含 `dpkg was interrupted`，查看器/启动器会给出修复入口）。
- 程序面板里程序起不来：查看器会在 1.5 秒内检查进程是否立刻以非 0 退出，并把输出的前几行显示在底部提示；完整日志 tag 为 `GuiExec`，前缀 `[app:<名称>]`。
- 程序列表与已装桌面按后端缓存在内存里；切换 Termux 后端时先显示缓存，只有缓存为空或点「刷新」才重新读，冷启动通常只需一次。

---

## 二十一、技术支持

### 21.1 联系方式

| 渠道 | 联系方式 |
|------|----------|
| 邮箱 | undefinedinvalidnull@outlook.com |
| GitHub | https://github.com/Undefined-Invalid-Null/UIN-Tool |
| 插件仓库 | https://github.com/UIN-Tool-Plugins |
| QQ 群 | 511875883 |

---

文档信息

| 项目 | 信息 |
|------|------|
| 文档版本 | 8.3.0 |
| 对应应用版本 | v8.3.0 (Build 32) |
| 最后更新 | 2026年12月13日 |

---

© 2026 UIN Team. All Rights Reserved.

