# UIN Tool 更新日志

本文档记录了 UIN Tool 的所有重要版本更新和功能变化。

---

## 版本命名规则

- **主版本号**：重大架构变更或不兼容的 API 修改
- **次版本号**：新增功能，向下兼容
- **修订号**：问题修复，向下兼容

---

## [8.3.0] - 2026-12-13

> 新增第四套「液态玻璃」皮肤：在页面背景上做实时模糊与圆角折射，与默认 / 新拟态 / Miuix 并列、运行时互斥切换；首次进入继承当前配色，之后独立保存。

### 液态玻璃皮肤

- 「管理」→「UI 个性化」→「风格」新增第四张样式卡「液态玻璃」；四套皮肤互斥，选中即整套切换
- 接入 `io.github.kyant0:backdrop:2.0.2`（Apache-2.0）：主题根节点把页面背景录进 `LayerBackdrop`，按钮 / 卡片 / 输入框 / 标签用 `drawBackdrop` 采样背景，依次做提亮、模糊与圆角折射
- 形态语言：胶囊按钮、24dp 卡片、28dp 弹窗、16dp 输入框、1dp 高光边与零 Material 投影；字号保持默认，不挤坏紧凑列表
- **液态玻璃是形态皮肤，不是固定调色板**：首次进入继承当前配色与效果，之后恢复该风格独立设置；玻璃底色来自当前调色板
- Android 11 及以下没有 `RenderEffect` 时自动退化为「半透明主题色 + 大圆角 + 1dp 描边」；Android 12 起有模糊，Android 13 起有透镜折射
- 输入框始终显示可见描边；下拉菜单继续使用不透明 `surfaceVariant`，不会出现白色内层 + 灰色玻璃环
- 液态玻璃底栏与抽屉采样身后的页面内容，控件采样主题背景；底栏沿用 `surfaceVariant` 色相，系统导航栏默认跟随页面背景

### 构建

- 新增 `io.github.kyant0:backdrop:2.0.2`；其 Android 变体要求 compileSdk 37 / minor 2、Compose 1.13、minSdk 21，与项目现状一致
- 版本号 8.3.0 / versionCode 32；Kotlin 2.5.0、Compose BOM 2026.12.00、Material 3 1.5.0 不变
- targetSdk 仍为 28，最低 Android 7.0（API 24）

### 修复与加固

- 加固插件网络/下载上限、请求取消与权限/页面回调，并改善安装更新并发；下载文件名和插件文件路径增加约束
- 插件、rootfs、备份、签名文件及归档覆盖失败时尽量回滚旧数据；备份恢复不会自动建立新的可信基线，归档解压增加符号链接、路径越界和磁盘空间检查
- 修复编辑器大文件与 SAF 保存回滚、编码边界，以及缓存/回收站/FTP-HTTP/PRoot 会话的异常清理
- 改进启动、更新下载、密钥库与仓库刷新的并发和错误恢复；修正插件桥与相关编译错误

---

## [8.2.0] - 2026-12-12

> 统一 UI 框架落地：默认 / 新拟态 / Miuix（实验）三套皮肤正式并列，切换即时生效；下拉刷新、滚动条、对话框、底部导航与系统栏细节一并统一。

### 三套皮肤并列

- 「管理」→「UI 个性化」→「风格」改为三张并列样式卡：**默认（Material 3）**、**新拟态**、**Miuix（实验）**。选中哪张就整套切到哪套，三者互斥
- 旧版 `enableMiuix` / `enableNeumorphism` 开关继续兼容：打开开关等同于选择对应风格，不会再出现「开关与样式卡各说各话」
- Miuix 是**形态皮肤，不是新调色板**：切换时保留当前主题色、深浅色、玻璃 / 涟漪 / 字体与渐变，只替换圆角、尺寸与字号，因此不会出现切过去后卡片、下拉框突然变纯白的割裂
- Miuix 形态：居中大标题顶栏（上滑折叠到 52dp）、胶囊按钮、squircle 卡片与弹窗、44dp 按钮高度、24 / 16 / 13 / 20sp 字号、按压缩放反馈、弹性回弹、大圆角浮层提示
- 新拟态与默认风格同步接入统一组件层：阴影、弹窗、输入框、下拉菜单与底部导航在三套风格下都走同一套结构
- 老用户 miuix 配置自动迁移（预设版本 4）：修复旧预设强制关闭玻璃效果、旧调色板残留的问题；用户自己改过的配色仍然保留
- 风格配置继续按风格分槽保存，切换互不覆盖；语言、导航顺序、小部件与渐变仍为全局设置，不随风格切换

### 统一组件与交互

- 新增统一容器层：`Scaffold` / `Surface` / `Card` / 顶栏 / 抽屉 / 底部弹层 / 按钮 / Badge 等全部收进 Unified 组件，页面视觉组件统一收口
- 下拉刷新统一：插件管理、仓库、日志、权限、备份、文件列表、APK 提取与 GitHub 镜像共用 `UnifiedPullToRefreshBox`；Miuix 下使用 HyperOS 风格指示器与「下拉刷新 / 松开刷新 / 正在刷新 / 刷新完成」提示
- Miuix 长列表新增可拖拽快速滚动条，并与大标题折叠联动
- 输入框统一为 `UnifiedTextField`：Miuix 下始终显示可见描边，聚焦色跟随主题；插件输入请求弹窗也改用统一输入框
- 对话框 / 底部弹层 / Toast 统一：Miuix 使用 squircle 弹窗与 0.92 → 1.0 弹性落位、22dp 圆角浮层提示；默认 / 新拟态保持原有观感
- 下拉菜单去掉白色内层与灰色玻璃环；带选中态的下拉项改用统一复选框绘制
- 插件页、插件管理、仓库、代码编辑器等页面接入统一组件，按钮、卡片、分割线、搜索框与进度条在各风格下不再各画一套

### 导航与系统栏

- 主界面底部导航改为不透明 `surfaceVariant` 胶囊：不再纯白，也不会在玻璃模式下透出滚动内容；非新拟态风格加 1dp `outlineVariant` 描边且不投影，新拟态保留凸起质感
- 未选中导航项在仍是出厂灰时改用主题导航色；用户自定义的未选中色不受影响
- 系统导航栏颜色统一跟随页面背景（主界面 / 主题 / 引导页 / 插件宿主 / XML 启动主题），修复浅色主题下底部一条纯白
- 文件管理底栏与文件页下拉菜单同步改为 `surfaceVariant`，与主界面底栏同一套底色

### 问题修复

- 修复 `updateBoolean` 在配置缺少 `experimental` 段时静默失败，导致部分开关点了没反应
- 修复 Miuix 下插件列表卡片版本 / 分类文字被固定 72dp 高度裁切的问题
- 修复磁盘缓存 `memPut` 重复加锁
- 修复底部导航在玻璃模式下透出滚动内容、整条发灰的问题

### 构建与兼容

- Kotlin 2.5.0、Compose BOM 2026.12.00（foundation / ui / animation 1.13.1）、Material 3 1.5.0、Lifecycle 2.10.0
- 新增 `top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc04` 作为实验性第三套皮肤，并排除 Android 端不需要的 `kotlin-dom-api-compat`
- 移除未使用的 `io.github.sridhar-sp:neumorphic`
- 最低 Android 版本 6.0 → 7.0（API 23 → 24）；targetSdk 仍为 28；compileSdk 37（minor 2）
- CI 新增 Material 3 import 边界检查，避免新代码绕过 Unified 层直接使用视觉组件
- 版本号 8.2.0 / versionCode 31

## [8.1.0] - 2026-12-05

> 图形桌面 2.0 与「打开方式」扩展：启动器支持收藏 / 最近使用，插件与 Linux 图形程序都能长按设为默认打开方式。

### 图形桌面 2.0

- 启动器新增「全部 / 收藏 / 最近」筛选；程序卡片右侧星标可收藏，收藏与最近记录按后端分别保存
- 查看器程序面板启动程序时写入「最近使用」，下次进入启动器可直接找到
- 准备阶段点另一个程序会先提示「当前会话仍在准备。停止它并启动『该程序』？」，确认后才替换，避免误杀正在安装的桌面
- 前台通知新增「打开」操作，与「停止」并列
- 启动器记住上次选择的分辨率，下次进入直接沿用
- 单程序会话会启动一个只负责摆放的 openbox：程序窗口居中并占屏幕约 90%，四周留出黑边，按住标题栏即可自由拖动，双击标题栏最大化/还原；不再缩在整块黑屏的左上角，也不会因为铺满屏幕而挪不动
- 查看器适配比例下也允许平移：三指拖动可在四周黑边里整体挪动画面，程序卡在边缘时能移到顺手的位置
- 工具栏默认贴住屏幕边缘：竖屏贴顶展开为横向长条，横屏贴左展开为纵向长条；拖动把手时只有面板真的接触屏幕边缘才吸边（上 / 下横向、左 / 右纵向），停在屏幕中间则为浮动网格
- 分辨率预设精简为 4 档常用尺寸（1024 x 768、1280 x 800、1920 x 1080、2560 x 1600），标签仍显示完整宽 × 高；新增「自定义」档，可输入任意宽度 × 高度（宽 320–8192、高 240–8192，总像素不超过 1200 万）
- 网格工具栏标题左侧新增移动把手：可把整个面板拖开；朝顶部/底部方向拖动后松手切换为横向排列、朝左侧/右侧方向拖动切换为纵向排列，拖得不远则留在网格；纵向长条收窄到内容宽度（约 60–75dp），只保留把手、输入档位和图标，两个档位上下排列并留间距，不再有左右大片空白；网格面板固定为同一宽度，横竖屏排成相同列数，横屏不会再被拉成长条
- 修复放大后平移突然锁死、双指捏合偶尔一帧跳变的问题：平移始终保留一段移动余量，单帧缩放比例限制在 0.7–1.4

### 打开方式

- 新增「Linux 应用」档：按 `.desktop` 的 `MimeType` 与 `Exec` 筛选，只列出声明了 `%f/%F/%u/%U` 的程序；点击时把真实路径或 `file://` URI 填进命令，有会话则在同一 X display 启动，无会话则新建单程序会话
- 插件行与 Linux 应用行支持长按进入详情，可把当前后缀的默认打开方式设为 `plugin:<id>`、`gui:<desktop 路径>` 或 `gui:exec:<命令>`
- 「全部」档并列展示插件、Linux 应用与系统建议；插件与 Linux 应用区各保留自己的搜索框，系统建议用顶栏搜索
- Linux 应用列表改为单进程扫描 `.desktop`，并补扫 XDG 用户目录、`/usr/local`、Flatpak / Snap 的导出目录；列表按容器缓存并落盘，装完程序可用区标题右侧的刷新按钮重读
- 版本号 8.1.0 / versionCode 30

## [8.0.0] - 2026-12-04

> 内置图形桌面：Xvfb + x11vnc 按需安装，纯 Kotlin VNC 客户端；rootfs 换成 merged-usr，安装包明显变小。

### 图形桌面

- 新增「图形桌面」入口，支持完整桌面（Openbox / XFCE / LXDE）与单程序两种模式；内置容器、Termux 本机、Termux proot 三种后端都可安装和切换，组件按需 apt/pkg 安装，不进 APK
- 内置 RFB 客户端（raw + copyrect）与 Compose 查看器：支持触屏 / 触摸板操作、手势、底部虚拟按键、粘贴、中文 xdotool 注入和剪贴板双向同步
- 手势按阈值区分轻点与拖动，支持长按右键、双指右键 / 滚动、三指中键 / 平移、捏合缩放、黑边点击移指针；指针按物理速度分段加速，点击按下与抬起之间留一帧，减少远端窗口吞点击
- 查看器不再强制横屏，横竖屏各自记忆缩放与中心；适配 / 1:1 / 放大 / 缩小与缩放百分比齐全，工具栏可收起并拖动把手，键盘弹出时恢复导航栏
- 程序面板支持按名称 / 命令搜索，单程序会话可随时再开程序并自动补窗口管理器；完整桌面装好后可直接切换，已安装记录按后端分别保存
- 启动器实时显示安装与启动进度，先列缺少组件再逐行显示 apt-get / pkg 输出；连续三分钟无输出才判超时，总上限三十分钟；启动后自动滚回顶部进度区
- 退出图形页面不结束会话，首次安装与桌面在后台继续（前台通知），重新进入直接接上；查看器工具栏和通知栏都可停止会话，停止前二次确认
- 断线自动重连并保留最后一帧，重连期间仍可缩放；会话退出在查看器内就地显示退出码与日志
- 启动失败 / 退出卡片提供「重新开始会话」，不再因为页面销毁丢失启动请求；程序启动沿用会话的 DISPLAY / DBUS / XDG 环境，秒退时显示输出中的原因
- 修复 dpkg 中断：proot 启用 link2symlink，安装前清锁、执行 dpkg --configure -a 与 apt-get -f install，失败时提供「修复并重试」
- 修复 XFCE / LXDE 进桌面黑屏：补齐图标 / 主题 / dbus 组件与缓存，设置 XDG / DESKTOP_SESSION、清理残留会话与合成器；桌面日志写入 uin-desktop.log，崩溃时打印日志尾部并回退 Openbox
- 分辨率新增 1920×1080 / 1920×1200 / 2560×1440 / 2560×1600，默认按物理分辨率选最接近档位；DPI 随分辨率高度换算，提高分辨率只提升清晰度、不缩小界面
- 启动器标签改用 UnifiedChip，入口图标改为主题色单色矢量；查看器覆盖层与提示统一使用宿主组件和 AppToast
- 插件 API 新增 callHost('x11', ...)：open / attach / stop / list / install 与退出事件

### 终端与主题

- 渐变背景与风格解耦，只跟随浅色 / 深色模式，切换默认 / 新拟态不再改写渐变
- 终端页整套跟随 App 主题：画布、文字、光标、工具栏、侧栏与按键条同步换色，浅色下自动压暗亮色 ANSI
- 终端底部按键条向左滑动展开命令输入框，回车发送；输入框使用系统普通键盘，长命令自动换行、最多 5 行，按钮之间留出间距，向右滑动或点 × 收起
- 终端会话侧栏改为右侧圆角、占满内容高度，会话行更紧凑，一屏可放下更多会话
- 插件后端启动过程不再弹 Toast、也不挡界面：第一次使用带后端的插件时弹一次说明，之后即使第一次打开其它后端插件也不再提示；只有后端未能成功启动时才弹窗说明原因

### 安装包

- rootfs 换成 merged-usr 结构，资产从 42.1 MiB 降到 24.1 MiB
- 容器空间预检改为 8 倍资产大小

### 安全加固

- supervisor 控制命令增加签名校验；启动脚本先复制到 Termux 私有 tmp 并核对 SHA-256，共享目录里的脚本被替换时拒绝执行
- 远程 FTP/HTTP 默认只监听局域网地址；未设置凭据时自动生成随机密码；拒绝把 `/` 作为共享根；账号密码改为常量时间比较
- 外部「打开方式」的文件复制移到 IO 线程，增加单文件与总量上限并先写 `.part`；插件读文件增加 20 MB 上限，避免超大文件把宿主内存打满（Web 插件仍以插件来源为信任边界）
- 更新包下载后与安装前都校验包名和签名证书；日志落盘前对 password / token / Bearer 等敏感值脱敏
- 保留会话复用 WebView 时解除旧 Activity 的 JS 桥；关闭 file URL 的跨源读取；VNC 桌面像素总量超限时提示而不是崩溃
- 崩溃自动重启限制为 60 秒内最多 3 次；插件完整性校验不再把缺少后端基线的旧记录当作已验证；rootfs 解包拒绝逃出目录的符号链接与硬链接

### 其它

- 修复示例插件「完成并返回」只发回执、不退出插件的问题：示例与内置模板统一为先 `UINPlugin.finish(json)` 再 `UINPlugin.callHost('finish','')`；升级后会自动把已安装的旧示例更新到这一版
- 文件管理器快速滚动条改为条目数不少于 50 时才显示，避免少量文件时挡住右侧文件名
- 版本号 8.0.0 / versionCode 29
- 文档：Help.md 新增「图形桌面」章节并重编号；README.md 新增「图形插件开发」章节；x11 API 参考独立成节，目录与交叉引用同步

## [7.1.0] - 2026-11-27

> 插件安全与文件管理专项：TPK 改为 JAR v1 签名 + 信任表 + 完整性校验 + 私有镜像；原生插件统一改用宿主 UinViews 控件；文件选择器重写为单窗格并支持横滑多选。

### 插件安全

- TPK 支持 JAR v1 签名：安装与更新只认签名证书指纹，只有官方证书进入信任表；未受信签名在安装前必须逐项确认
- 已签名插件的更新必须使用同一证书：未签名或更换证书的 TPK 不能覆盖已安装版本
- 新增插件完整性校验：安装时记录 `plugin.json`、入口文件与后端脚本的指纹，加载前比对；文件被改动时提示「忽略 / 卸载 / 退出」，选择忽略后记录新指纹放行
- 新增私有镜像：安装时先在私有目录暂存并校验，再发布到共享目录并建立镜像；运行时清单、dex 与 Web 资源都从镜像加载，共享目录被替换不影响已安装插件
- 安装失败整体回滚，镜像、共享目录与安装登记都不留残留
- 删除插件声明式权限系统，`PluginPermissionManager` 与权限页面一并移除。插件与宿主运行在同一 UID，签名与信任只能证明来源，不能提供运行时沙箱
- 风险提示分三层：首次启动（每个主版本一次，进入主页后显示）、安装未受信签名插件、首次运行未受信且带后端的插件；批量导入支持多选后逐个确认

### 插件界面

- 原生插件改用宿主 UinViews 控件：卡片、按钮、输入框、复选框、开关、滑块、进度、下拉、分段、分割线、标签、列表项与文本，点击全部生效
- 下拉统一为 `dropdown`（PopupWindow 实现），不再导出 Spinner；内置模板与示例插件同步改写
- 插件详情弹窗加高，底部按钮改为两列网格，新增「更新」，去掉「关闭」
- 插件列表长按进入多选、点击切换选中、返回键退出多选；支持批量删除与导出
- 修复「直接打开」状态残留：保留会话或复用实例时，第二次从文件管理器投递的文件会重新注入，不再停留在上一次的页面
- 修复插件加载完成仍未渲染导致的白屏：`onResume` 时检查 WebView / 原生视图状态并重走启动流程
- 插件信任页重做：按签名类型分组，详细信息默认收拢、可展开；本机默认密钥与我的密钥可删除
- 插件回执：Web 与原生插件统一通过 `PluginSession` 回执，宿主据此刷新列表、定位文件并提示
- 实体 Termux 引导：缺少 RUN_COMMAND 权限时引导到「应用信息」授权；`allow-external-apps` 未开启时改为拉起 Termux，并提示可改用内置 proot 规避

### 插件仓库

- 插件下载支持暂停 / 继续 / 取消：暂停与取消会取消阻塞中的 OkHttp 请求，继续时按 Range 从已下载位置续传
- 失败与暂停状态都可以重新点击安装，不再出现按钮永久失效
- 仓库列表实时显示下载与安装进度

### 文件管理

- 文件选择器重写为单窗格风格，复用文件管理器的图标、排序、书签与横滑多选
- 横滑多选与文件管理器一致：支持「A 滑一下、再滑 B」连续区间选择，起点取上一笔终点；进入或返回目录时只重置区间锚点，已选文件跨目录保留
- 修复返回父目录后第一笔横滑不生效：换目录时同步清掉上一目录的区间锚点
- 切换排序方式后列表从头开始，不再定位到原文件位置；文件管理器与选择器同步
- 新增 `/`、`/data`、`/data/app` 根目录浏览：受限目录按系统登记的应用目录合成，`data/app` 的随机目录可直接展开
- `Android/data` 与 `Android/obb` 使用零宽字符路径绕过 FUSE 限制，可直接进入读写
- 应用目录与 APK 显示真实应用图标（含 `/data/app` 一级随机目录）：图标有内存缓存与目录映射缓存，滚动时逐行异步加载，不再整屏阻塞
- 应用目录保留文件夹图标，应用图标改为右下角角标（无白底、略小于文件夹图标）
- 横滑多选提示只在首次使用时出现，用过一次即不再提示
- 修复列表滚动位置记忆在回到顶部时残留的问题

### 界面与交互

- 弹窗底部文字按钮统一圆角，并修复按钮宽度不均（如删除确认弹窗）
- 引导页整合：去掉重复的终端环境提示，把「节省时间」说明放到下一页，补全软件主要特色
- 存储权限弹窗改用统一组件，底部「授权 / 退出」等宽
- 插件安全提示从引导页移到进入主页面后显示

### 构建与质量

- CI 增加 host-sdk.jar 两份副本一致性校验与 R8 mapping 校验
- 构建链保持 compileSdk 37 / AGP 9.1.1 / Gradle 9.3.1 / Kotlin 2.4.21 / Compose BOM 2026.09.00
- 中英文字符串键 2797 → 2889，占位符差异 0

## [7.0.0] - 2026-11-19

> 大版本：「文件」页全面启用，系统「打开方式」合并为单一入口；代码编辑器、文档阅读、桌面小部件、容器管理与整体界面同步升级。

### 文件管理

- 双窗格文件管理器：前进 / 后退 / 上一级、多选与区间选择、复制 / 移动 / 删除 / 重命名 / 新建、撞名三选（可全部应用）、七层可取消进度、回收站与后台任务
- 归档就地浏览与写入：zip / 7z / tar 及 gzip、bzip2、xz、zstd 外层压缩，按魔数识别真实格式；zip 可新增 / 覆盖 / 改名，支持 AES-256 与分卷
- 内置查看器：图片（缩放 / 翻页 / GIF）、APK 信息、字体、十六进制、密钥库；两个文件或目录可并排对比
- 批量重命名（正则 / 模板编号 / 大小写）、文件管理设置、远程管理（FTP / HTTP）、提取安装包

### 打开方式

- 系统「打开方式」合并为**一个**入口：内置能力网格 + 插件列表 + 系统候选，每个后缀可设默认打开方式
- 新增 `uin://files` 深链，浏览器点开直达文件页并定位目标

### 代码编辑器

- 全文搜索改为整页结果视图，支持「在结果中搜索」与确定进度；新增 9 种内置语法（语法清单 96 → 105）
- 二进制 AXML 可直接编辑并按二进制保存；文件被外部改动时提示重新加载

### 文档阅读

- Markdown 渲染改用 commonmark + GFM 表格，标题锚点与手写目录恢复可用；目录侧边栏可逐级收拢

### 小部件与容器

- 桌面小部件 3x3 改为可搜索多选列表（最多 9 格，勾选顺序即格位），1x1 改为可搜索单选
- 容器导入 / 导出改走内置文件选择器，rootfs 拷贝移到 IO 线程，导入页不再卡死

### 插件

- 插件权限管理改为两级页面：先选插件，再看它的权限清单，可一键全部授权 / 撤销
- 压缩解压插件可直接读写共享存储里的原路径

### 界面与交互

- 新拟态统一到按钮、下拉、弹窗、提示与底栏；新增「默认启动页」与底部 tab 排序
- 风格系统按风格隔离配置：深浅色 / 风格切换不再把一套风格的渐变写进另一套
- 启动页只在首次启动、升级后、缺存储权限三种情况出现

### 构建

- compileSdk 36 → 37、AGP 9.1.1、Gradle 9.3.1、Kotlin 2.4.21、Compose BOM 2026.09.00
- sora-editor 0.24.6 → 0.24.7；新增 zip4j、brotli-dec、commonmark-ext-gfm-tables、ARSCLib、BouncyCastle、7-Zip-JBinding、junrar、Coil 3 等依赖

### 国际化

- 中英文字符串键 1951 → 2797，占位符差异 0

### 升级注意

- 本版改用新的签名密钥：从 7.0.0 之前的版本覆盖安装会被系统拒绝（提示「应用未安装」或签名不一致），需先卸载旧版；卸载会清除应用数据，请提前备份

## [6.2.0] - 2026-10-31

> 代码编辑器专项：把向导内的纯内存草稿框重写为可独立对外调用的完整代码编辑器（文件树 + 多标签 + 项目级打开 + 磁盘直读写 + `ACTION_VIEW` 对外入口），配套 Sora 能力审计、Unified 组件体系统一、全应用三轮 UI 审查，并修复四轮「语法高亮整体消失」的根因。

### 对外入口与文件访问

- `CodeEditorActivity` 正式 `exported=true` + 独立 `ACTION_VIEW`（`*/*` + content/file scheme），其他应用可「打开方式」直接调起；`singleTop` 重复打开同一文件复用标签
- 文件访问改「申请权限 + 直接 `File` 读写」（`content://` 保留 `ContentResolver` 兜底），Android 11+ 走 `MANAGE_EXTERNAL_STORAGE`
- 新增 `ACTION_OPEN_DOCUMENT_TREE` 指定项目根；修「选完文件夹毫无反应」（tree URI 改按路径段取 docId，失败给明确提示）
- 读取前内存预检（gc 后最多复测 320ms）替代 OOM 兜底，移除 8MB 硬上限，读文件改三态 `ReadResult`
- 进程重建恢复现场：`last_open_file` / `last_open_uri` 持久化，空 Intent 自动重开上次文档，失败原因写进空态
- 长按保存图标 = 系统「另存为」；向导草稿先落 `cacheDir/editor_draft/`、Intent 只传路径串，规避 `TransactionTooLargeException`
- **语法 / 主题文件管理**（设置页新入口）：SAF **批量**导入并按内容校验（主题需 `colors` / `tokenColors` / `settings`，语法需不撞名的 `scopeName`），**导入即热生效**；内置只读，用户项可删（已加载项重启生效）

### 架构与编辑能力

- 新增 `EditorModels` / `EditorViewModel` / `FileAccess` / `EditorSettingsStore` 四层拆薄 Activity；事件驱动取代 40×50ms 轮询，设置按三元组去重避免每次按键 relayout
- 多标签 `isModified` 改内容对比（旧打字不触发）；文件树递归收集，支持新建 / 重命名 / 删除 / 属性与「多行显示」
- 查找替换订阅 `PublishSearchResultEvent` 修计数恒 0、正则 `$1` 生效；补退出确认、行列状态栏、硬件键盘 Ctrl+S/F/G、全屏设置页（28 项持久化）
- 代码格式化：JSON 逐 token 保值重排（结构不合法不动原文），YAML 保守整理，后台计算 + 过期丢弃
- 编码自动检测（BOM → UTF-8 → GBK → Latin-1）+ 底部编码选择器，保存按打开时编码原样回写
- 点击 `#RRGGBB` 即复制；色值扫描移出主线程 + 零分配预筛（200 万行从分钟级降到亚秒），修「大文件卡到没法输入 / 切标签 OOM」
- 顶栏 / 标签栏 / 底栏整轮重排：撤销置最左、44dp 标签栏、信息栏实时统计、分页 `n/N` 置左下、修「点分页即崩」、通知堆积全库清零
- 选中菜单增强：选中窗新增「打开链接 / 翻译」—— 选区里的 URL 直接调浏览器（多链接弹选择、仅放行 http/https、**没识别到就不显示该入口**）；翻译可选必应或系统翻译应用，顶栏 ⋮ 菜单同款
- 选中弹窗不再悬浮在其他界面之上 —— 设置页 / 侧滑抽屉等**同窗口覆盖层**打开即收起并拒绝弹出（关闭只解锁、不自动弹回），编辑器视口变化（开符号栏、搜索面板展开等）时按新边界自动重挂，不再压住底部符号栏 / 分页栏
- 新增两个**免费匿名翻译通道**（先实测后上线）：**Google gtx**（HTTP/2 会回「Sorry」风控页，故强制 HTTP/1.1）与 **MyMemory**（每日 5000 字符），与必应共用结果页
- **翻译接口管理**（设置页新入口）：三个内置通道可启停（关掉即从翻译方式列表消失），可加自定义 **LibreTranslate 兼容**接口（地址 + 密钥 + 连通测试），配置持久
- 翻译**默认目标语言 = 软件所处的语言**（中文界面简体中文、英文界面英文），兜底「界面语言 → 同前缀 → 简体中文」，默认项排在语言条最前
- **MyMemory 英 → 中回显原文**修复：回显时按答复自带的 `detectedLanguage` 重发显式语向；另修字符串状态码被 `optInt` 吞成 200、按行分片绕开单次 500 字上限

### 大文件与整档搜索替换

- **分页窗口模式**（EmEditor 式磁盘溢写）：超 16MB 流式建页索引、每页 2000 行 / 1MB 断页，整档不进堆；保存 = 原文件 + 改动页拼接临时文件后原子替换
- 搜索 / 替换一律整档（删「全文」开关）：`WholeSearch` 流式引擎 450ms 防抖、可取消，供给「内存改动页 → 磁盘 spool → 原盘」；替换走 spool 逐页改写、内存恒定一页
- 搜索结果在编辑器内高亮并随编辑平移；**只有面板关闭图标 `×` 才清除结果与高亮**，顶栏搜索图标 / 返回键只收起面板、内容与结果原样保留、再点原样展开（`×` 连查询与替换文本一起清空，下次打开是干净的空面板、不带旧词重搜）
- 面板瘦身：去预览列表与 50 万上限，全量结果一次收齐，弹窗 `min(600dp, 75% 屏高)` 封顶、滚动条可点按跳转
- 修「从全部结果定位后，上一个/下一个跳的不是它的邻条」—— 点行定位即回写命中游标，翻页基准统一到**全量结果列表**（不再困在预览前 500 条），定位与翻页同源同序
- 会话缓存：标签 / 页码 / 未保存正文 1.2 秒防抖落盘、下次打开自动恢复（不再弹恢复提示）；新增「恢复上次打开的文件」开关（默认开，**关掉即既不记录也不恢复**，已存会话随关清空）
- 向导草稿模式：创建插件时只显示向导文件、草稿不进会话缓存与「上次打开」；打开设备文件自动退出草稿并把树根切回设备存储（回位判定改祖先感知）
- 深度复查修复 20+ 项（跳转崩溃、页索引内存无界、另存为旧快照、替换竞态、逐键复制 OOM 改脏标记驱动、会话恢复七轮再修等）
- 插件签名验证改「版本:哈希」：更新包不再被误判篡改、旧记录自动迁移

### 语法高亮与语法库

- 修 7 处扩展名 → scope 映射、未注册 scope 回退 `text.plain`；每目录只注册第一个语法改用完整路径作注册键
- 修共享 raw 规则表被写死（切语言反射重建对象图）；4 个语法资产 `captures` 损坏修复并加加载期校验器
- sora 0.24.4 下划线 token 崩溃随升 **0.24.6** 解决；TextMate 主题色、`scopeName` 读取与两个 404 残壳文件一并清理
- 语法库扩容：新增 11 个 TextMate 语法（zig、luau、smali、brainfuck、dot、gitignore、minecraft-lang、protobuf、graphql、viml、nim），共 67 个语法目录 / 98 个语法文件，`.proto`、`.smali` 等开箱即高亮
- 新建 `assets/textmate/languages.json` 清单（96 条）：启动时补「后缀 → scopeName」兜底映射与选择器附加项，既有内置分支仍优先，行为零回归

### 界面美化与新拟态

- 全量 Unified 组件 + `AppColors` / `AppDimens`；侧栏改 `ModalNavigationDrawer`；编辑器 chrome 统一 `pageBackground()`（渐变 / 玻璃透出）
- 观感修复：括号匹配 1.5dp 描边、行列面板五方位真正停靠、返回键逐层收起、底栏瘦身、补无障碍 `contentDescription`
- 配置「保存后不生效」系统性修复：统一经 `configTick` 订阅即存即刷，按钮圆角枚举永不生效一并修
- 三轮全应用 UI 审查收敛（16 → 5 → 0）；另修属性弹窗行 / 字数恒 1 行 0 字、选择弹窗横屏超屏（75% 屏高封顶）等 16 项
- 新拟态接入编辑器 chrome；**编辑器默认主题随软件深浅**（未选时浅 `light-plus` / 深 `github-dark-dimmed`，共 29 种）；**浅色渐变默认 `#FFF9F9F9`**；修「新拟态下渐变背景改不了」
- `neuChrome` 挖空影板中心只留四周柔影（渐变不再被盖成灰条）；目录树抽屉接入新拟态并与侧栏逐项对齐（容器同色、按抽屉尺寸取样渐变、选中行 8dp 药丸）；长按快捷方式换成「打开代码编辑器」（图标 `</>`），启动同款恢复会话缓存、树根挂设备存储
- 代码编辑器设置页的字号 / 行距 / 字宽三处滑块改用 UI 个性化页同款 `UnifiedSlider`（24dp 圆点、8dp 圆角轨道，新拟态下带内凹投影）
- 主题清单去硬编码：删掉 `THEMES` / `DARK_THEMES` / `LIGHT_THEMES` 与 `isDarkTheme` 名单，改由 `TextMateThemes` 动态枚举并按主题自身判定深浅；可选主题 29 → **51**（4 个错放顶层的主题已归位，撞 JSON `name` 的两份改名）
- 设置页 29 项按类别重排、组间加横线，两个管理入口**整行可点**；语法 / 主题选择弹窗按字母 abc 排序并新增搜索框

### 性能、日志与补全

- 大文件省耗（默认开）：超 200 万字符自动关高亮 / 粘性滚动等（手动选语法仍保留），`detach()` 释放 `TextMateLanguage` 修线程泄漏
- 新增 `LogcatRecorder` 持续落盘（轮转对齐 `Logger`），日志页优先读文件；修崩溃后跳错页面
- 补全表新增 XML(75) / HTML(49) / CSS / Gradle(48) / 配置类(42)

### 依赖与构建

- sora-editor **0.24.4 → 0.24.6**；Kotlin **2.1.0 → 2.3.10**（0.24.6 的 AAR 用 2.3.x 编译，35 条 `e:` 全因此），`kotlin.plugin.compose` 同步上调
- 删除死依赖 `language-java`、死代码 `EditorUiFlags`、零消费者开关 `autoSave`

### 有意不做（已回源码查证）

- XML 格式化（`javax.xml` 是 pretty-printer，会动引号 / 空白，与保值冲突）；`QuickQuoteHandler`（关掉内建选区包裹）；诊断标记 / inlay hints / 大纲（TextMate 不产数据源）；snippet（缺片段库）；多标签独立撤销、`ContentIO` 流式读写、`disallowSuggestions`

### 国际化

- 中英文字符串键 1867 → **1951**，占位符差异 0

## [6.1.0] - 2026-10-07

> 维护版本：针对 6.0.0 代码库的一轮全面缺陷修复（清单 233 项全部关闭），覆盖启动与权限、主线程/ANR、深色主题、插件宿主正确性与安全、备份恢复数据安全、错误可见性、构建卫生，以及后续的死代码与资源清理、架构收口、国际化、可访问性与 CI 收紧。无新功能。

### 启动、权限与日志

- 开屏不再卡死：Android 11+ 与「已授存储」用户补申请自定义危险权限（OPEN_PLUGIN / RUN_COMMAND），`onResume` 复检权限，拒绝后「允许」按钮不再永久失效
- 插件权限请求现在返回**真实**回调结果（原先请求根本未发起），进度/完成回调改为真实回执后触发
- `Logger.init()` 提前到 `Application.onCreate` 开头，启动阶段日志不再丢失
- 旋转/系统重建 Activity 不再误杀 supervisor 与全部插件后端
- 冷启动进程清理移到后台线程，用 `kill -0` 轮询替代主线程固定 sleep

### 主线程 / ANR

- 终端新建会话拆为「命令构建（IO 线程）+ 会话创建（主线程）」，命令构建失败改为 Toast 提示，intent 命令只消费一次
- 插件单个/批量/套装导入、导出、下拉刷新、备份打包与恢复全部移出主线程
- 容器列表加载与下载接进度回调并做 100ms 节流

### 主题与可读性

- 输入框文字改走 `colorScheme.onSurface`；Markdown 渲染器 27 处浅色硬编码改为随深浅色切换
- 帮助页按语言读取对应 `Help.md`（en / zh-cn）

### 插件宿主

- `onResume/onPause` 改传 instance key，WebView resume/pause 与插件生命周期事件真正生效
- 后端路径归一化拒绝 `@`、`//`、`:`、`\\`、`..` 与控制字符（堵住出站 host 绕过），`openUrl` 强制 `http/https/mailto/tel` 白名单
- 事件载荷与错误 JSON 正确转义（引号/换行不再导致脚本破损、事件静默丢失）
- 保留 WebView 上限 4 个（FIFO，淘汰即 destroy），内存吃紧时清空
- 后端启动 90s 超时改为 Toast 提示，不再无提示卡住

### 数据与备份

- 恢复回滚真正生效（原条件为死代码），被顶替的插件目录仅在全部成功后删除
- zip 失败改为上抛，不再静默产出残缺压缩包；解压增加条目数与总字节数上限（zip bomb 防护）
- 工作目录 / 视图模式的 StateFlow 改为实时生效

### 错误可见性

- 源加载失败、未启用任何源、下载失败、安装失败改为列表内联横幅 + 重试/知道了（原先只写日志，下载失败路径还会立刻抹掉自己的错误信息）

### 构建

- 移除无效 multidex 配置（minSdk 23 走系统原生 multidex），`multidex-config.pro` 更名 `app-keep.pro`
- `core`/`core-ktx` 统一 1.13.1，去掉 `resolutionStrategy.force`
- 去掉 app 模块重复的 Markwon 声明与死依赖（`commons-lang3`、`error_prone_annotations`、`org.brotli:dec`）
- 换用 `proguard-android-optimize.txt`；CI 单测不再 `continue-on-error`

### 安全与插件入口

- 插件宿主分发 `PluginOpenDispatchActivity` 在 Manifest 正式注册并关闭 `exported`，外部应用一律经显式 Intent 进入；文档中的 Intent-filter 清单与实际声明核对一致
- 删除孤儿权限解释栈，开屏权限对话框成为唯一流（用户拍板）；删除自权限申请流
- JS 桥 5 个关键入口（callHost / openUrl / getLocation / getSerialNumber / getMacAddress）完成审计基线核对，判定全部 PASS
- supervisor 退出码回传与僵尸后端回收；日志脱敏与容器状态口径统一

### 启动、更新与长任务

- 启动序列改为声明式任务；首次启动 IO 全部移出主线程
- 更新下载改前台服务并支持通知栏取消；开屏改为每次启动都检查、按窗口区分新旧
- 更新列表改双字段排序；静默更新与更新检查 listener 归拢到 `UpdateViewModel`
- 新增统一长任务框架（注册表 + 全局宿主），备份导出/恢复与容器导入/导出/下载接入，进度与错误内联展示
- 小部件后台周期刷新接入 WorkManager 并提供 UIConfig 开关
- 后端设置页、镜像页的状态与协程全部收口 ViewModel

### 架构与状态收口

- `core/` 只保留契约文件，3 个非契约单元迁出；删除 `core/plugin` 下 8 件死文件
- `PluginInfo` 死运行时字段删除、状态外移；三个数据模型 74 个 `var` 改 `val`、突变点收敛
- 网络 / 偏好单例收口；环境编排下沉 `EnvironmentBootstrap`
- 全量迁 AppCompat 并接入 `AppCompatDelegate` 夜间模式（用户拍板）
- 存储迁移整组执行；日志/备份/TPK 存储方向回调回迁共享工作目录（用户拍板）

### 界面、可访问性与深色主题

- 空态与错误卡统一收口 `UnifiedEmptyState`；补齐骨架屏、卸载反馈与备份错误内联
- 返回键迁 Compose `BackHandler`；tab 状态改为可保存；底部导航项补充可选语义；快捷方式图标按密度缩放
- 主题三件套（颜色 / 字号 / 形状）键位拆分与单一映射收口，收窄配置保存的重组面
- **根级 `LocalContentColor` 兜底**：渐变开启时页面容器为透明，Material3 `contentColorFor` 无匹配会回落到根默认黑色，导致深色下未显式着色的文本（如插件名）渲染成黑字——现以 `onBackground` 作全树兜底，深浅色自动正确
- 默认风格深色配色对齐新拟态色系，并按「背景 < 输入 < 卡片」三级提亮，深色下卡片与背景区分恢复
- 深色渐变防污染：渐变 5 字段按模式读取、风格切换保留当前主题模式、缺省回落深色默认色
- 桌面图标由 Termux `>_` 恢复为 UIN 原版字标（矢量 + 5 组密度 PNG 重绘）
- 源管理、文档查看等页面移除遮挡主题根渐变的不透明包装层

### 国际化与文案

- 文档中英双语对齐（`en/` 与 `zh-cn/` 各 5 篇），文档加载收口
- 日志与固定文案英文化收口；双用途文案固定英文；`locale` 三套机制收敛为「应用内切换为准」（用户拍板）
- strings 中英键集合纳入 CI 卡点，防止键集合与占位符回归
- 管理页「文档中心」提至软件组首位，移除独立「使用帮助」入口（帮助内容仍为文档中心首篇）；软件组标题改为「**软件管理**」
- 终端选中操作栏「复制 / 粘贴 / 更多」中文化（覆盖 terminal-view 模块默认英文）；终端复制提示统一为「已复制到剪贴板」
- proot 安装提示文案修正为「正在安装 proot 容器… / proot 容器安装完成」
- 创建插件弹窗的 4 个前端类型选项改为标准卡片并居中对齐

### 死代码与资源清理

- 删除 Kotlin 死代码组（8 类目标）、`TrampolineActivity`、死色值与死 Preview
- 删除 186 项零引用资源与 3 项过期 assets（保留 proot 全部与 `host-sdk.jar`），并执行资源规范化
- 演示 TPK 移出正式包；孤儿文件整层删除；`PluginInfo` 运行时死字段清理

### 构建与 CI

- CI 收紧、脚本归位、编译器回调自清；strings 中英键对齐纳入卡点
- 首次真机构建修复链：避免使用 `@hide` API（`Os.getpgid`/`killpg`）、恢复被误删的主题、修正注释内裸 `/*` 导致的嵌套注释未闭合、58 个编译错误归并为 9 簇根因、补齐 `R` 导入、消除 `getPrefs` 的 JVM 签名撞车

## [6.0.0] - 2026-09-26

> 本次更新是一次**重大架构变革**：彻底去除对 Termux 环境的依赖（bootstrap、proot-distro、TermuxActivity 等），引入自包含的 proot 容器系统，直接支持 Debian rootfs，并新增完整的容器管理 UI。应用不再继承 TermuxApplication，直接继承 Android Application。终端用 Kotlin 重写（SimpleTerminalActivity）。共修改 100+ 个文件，新增 3000+ 行，删除 5000+ 行。

### 去除 Termux 环境依赖

- **移除 Termux bootstrap**：不再需要 `bootstrap-aarch64.zip` 或 native `termux-bootstrap.c`/`termux-bootstrap-zip.S` 代码；启动环境自动安装从 bootstrap + Alpine 流水线改为 proot binary + Debian rootfs 直接流水线
- **移除 proot-distro 依赖**：不再需要 `proot-distro install/restore` 命令；rootfs 通过 `RootfsManager.extractTar()` 从内置 `debian-rootfs.tar.xz` 直接解压
- **移除 TermuxActivity**：旧版 Java 终端（`app/` 目录，32 个文件）删除；替换为 `SimpleTerminalActivity`（Kotlin，1 个文件），直接使用 `TerminalView` + `TerminalSession`
- **移除 TermuxService 和 RunCommandService**：后端进程管理不再需要
- **移除 TermuxApplication 基类**：`UinApplication` 现在直接继承 `android.app.Application` 而非 `TermuxApplication`
- **精简 Termux shared 库**：从 121 个文件缩减至 83 个；删除 `crash/`、`data/`、`extrakeys/`、`file/`、`interact/`、`models/`、`notification/`、`plugins/`、`shell/`、`terminal/`、`theme/` 子目录及 `TermuxAppSharedProperties`/`TermuxSharedProperties`
- **移除 Android 组件**：`DocumentsProvider`、`ContentProvider`、`TermuxOpenReceiver`、`RealTermuxProbeReceiver`、`SystemEventReceiver` 全部移除
- **移除权限**：`MANAGE_DOCUMENTS`、`RUN_COMMAND` 不再声明
- **移除 assets**：`alpine.tar.xz`（Alpine rootfs 备份）、`xz-aarch64/` 解压器

### PRoot 容器系统（新增）

- **新增 `proot/` 模块**，包含 6 个文件：
  - `ContainerConfig.kt` — 容器配置数据类（名称、rootfs 路径、绑定挂载、环境变量）
  - `ProotInstaller.kt` — 从 assets 安装 proot 二进制到 app files 目录
  - `ProotRuntime.kt` — 构建 proot 命令行，支持绑定挂载、伪造内核版本、环境变量；使用 `--link2symlink`、`--sysvipc`、`--change-id=0:0`
  - `RootfsManager.kt` — 完整容器生命周期：创建、删除、列表、导出/导入 tar 归档；支持 tar.gz/tar.xz/tar.zst 格式，正确处理硬链接
  - `RootfsSetup.kt` — 解压后修复（resolv.conf、hosts、/tmp 权限、/root、/etc/shells）
  - `FakeSysdata.kt` — 创建假的 /proc 和 /sys 条目以兼容 Android 上的 proot
- **默认容器从 Alpine 改为 Debian**（`BackendConfig.kt`：`CONTAINER_DEFAULT = "debian"`）
- **容器存储位置**：`context.filesDir/containers/debian/rootfs`（内部存储以兼容符号链接）

### 容器管理 UI（新增）

- **新增 `ui/screen/proot/` 模块**：
  - `ContainerManagementActivity.kt` — Activity 包装器
  - `ContainerManagementScreen.kt` — 完整 Compose UI，管理容器（列表、下载发行版、导出/导入、删除、设置默认）
- **功能**：在线下载发行版、导出容器为 `.tar.zst`（可分享）、从 `.tar.zst`/`.tar.xz`/`.tar.gz` 导入、删除容器、设置默认容器
- **导出压缩级别**：可调节 0-22（zstd），默认 9；越低越快，越高越小；根据设备内存自动限制上限防止 OOM

### 终端重写

- **新增 `SimpleTerminalActivity.kt`**：Kotlin 终端，使用 `TerminalView` + `TerminalSession` 类和 Compose UI，直接集成 proot 容器
- **新增布局文件**：`terminal_activity_layout.xml`、`terminal_session_item.xml`、`terminal_key_bg.xml`、`terminal_key_ripple.xml`
- **移除布局**：`activity_termux.xml`、`view_terminal_toolbar_extra_keys.xml`

### 插件系统更新

- **`ProotContainerManager.kt` 重写**：不再依赖 Termux 前缀路径（`/data/data/.../files/usr/bin/proot-distro`）；直接使用 `ProotInstaller`、`ProotRuntime`、`RootfsManager`
- **`PluginHostActivity.kt` 更新**：使用 `MainScope().launch` 协程；进度通过 `AppToast` 显示
- **`DevScreen.kt` 更新**：终端按钮启动 `SimpleTerminalActivity` 而非 `TermuxActivity`

### 插件后端启动修复

- **环境变量注入 proot 命令**：`PORT`、`PLUGIN_ID`、`PLUGIN_DIR`、`WORK_DIR`、`HOME`、`PYTHONUNBUFFERED` 现在在容器内启动命令前 export
- **proot 宿主环境清理**：移除污染容器的 Termux 宿主路径（`PREFIX`、`TMPDIR`、`TERMUX_*`）；设置干净的容器 PATH 和 `PROOT_TMP_DIR`/`PROOT_L2S_DIR`
- **Shell 检测修复**：`findShell()` 现在优先查找 `/bin/sh` 并验证符号链接目标，避免断开的符号链接（如 Debian 最小 rootfs 中 `/bin/bash` -> `/usr/bin/bash`）
- **`PluginInfo.getInstallCommand()` 更新**：包管理器命令从 `pkg install` 改为 `apt install`，使用正确的 Debian 包名

### CUI 插件改进

- **移除占位页面**：CUI 插件不再显示"正在全屏终端执行命令"占位页，直接启动终端
- **启动命令传递给终端**：`SimpleTerminalActivity` 现在通过 Intent extras 接收可选命令；CUI 插件传递 `backendPreCommand`（含环境变量 export）
- **插件目录使用宿主路径**：CUI 终端使用 `/storage/emulated/0/UIN_Tool/plugins/<id>`（通过 `/storage/emulated/0` 绑定挂载可访问），不再使用不存在的容器路径 `/plugins/<id>`

### 插件图标加载

- **新增 `PluginIcon` composable**：在 `Dispatchers.IO` 上异步加载 `plugins/<id>/icon.png`，失败时回退显示插件名首字母
- **应用于**：`PluginListItem`、`PluginGridItem`（ToolsScreen）、`PluginManageItem`（PluginManageScreen）

### 文档更新

- 版本更新至 6.0.0（build 24），所有文档同步
- 终端章节："基于 Termux" → "基于 PRoot"
- 包管理器命令：全文 `pkg` → `apt`
- Alpine → Debian 引用在活动文档中已更新
- v6.0.0 更新日志已编写

### 其他变化

- `termux-shared` 模块保留（用于 `terminal-emulator` 和 `terminal-view` JNI）但大幅精简
- 注释清理：`build.gradle` 头部从 `// Termux/build.gradle` 改为 `// UIN Tool/build.gradle`

---

## [5.7.0] - 2026-08-31

> 本版本聚焦**插件分发系统重构、更新检测、CI 自动化、网络缓存优化**：从单仓库单插件模式切换为源（Source）+ 多插件模式，支持多源聚合、自动版本更新检测、GitHub Actions CI 自动构建、图标磁盘缓存与 HTTP 条件请求。共修改 50+ 个文件，新增 2500+ 行。

### 插件分发系统重构

- 全新源（Source）架构：每个 GitHub 仓库作为"源"包含多个插件，通过 `source.json` 索引
- 新增 `SourceIndexFetcher`：支持 GitHub API + raw URL 双通道获取插件索引，内置缓存
- 新增 `SourceManageActivity`：源管理页面，支持启用/禁用/删除自定义源
- `RepoViewModel` 重构：多源插件聚合、按源筛选、搜索过滤
- `RepoScreen` 更新：源 FilterChip 筛选、"有更新"标记、详情对话框显示版本对比
- 移除 `backendPort` 字段：后端端口由 `findAvailablePort()` 自动分配，避免端口冲突

### 插件更新检测

- 新增 `hasUpdate` / `installedVersion` 字段：比较本地已安装版本与远程源版本
- 已安装插件有更新时显示"有更新"标记，按钮变为"更新"
- 详情对话框显示当前已安装版本，支持一键更新

### CI 自动化

- `build.yml`：触发路径包含 `.github/workflows/**`；deploy 使用 `git clone --branch dist`（token 认证）；增量构建使用 `github.event.before` 精确检测变更；自动复制 `plugin.json` + `icon.png` + `.tpk` 到 dist 分支
- `generate-index.sh`：从 dist 目录读取 `plugin.json`，支持 `visible` 文件隐藏插件
- `build-plugin.sh`：native 编译使用 `host-sdk.jar`；支持绝对路径；`other` 类型调用插件自带 `build.sh`
- 插件构建脚本 `build.sh`：支持 `chmod +x` 确保二进制可执行

### 网络缓存优化

- 新增 `DiskCache` 磁盘缓存工具：SHA-256 哈希文件命名、内存+磁盘双层缓存、1 天 TTL 自动过期
- HTTP 条件请求：存储 `ETag` / `Last-Modified` 头，发送 `If-None-Match` / `If-Modified-Since` 避免重复下载未变更资源
- 图标缓存：`CachedPluginIcon` Composable 优先从磁盘缓存加载，回退到网络条件请求
- 启动时缓存清理：应用启动时自动清除过期缓存条目

### UI 改进

- 插件详情对话框显示插件图标（64dp 居中）
- 详情对话框确认按钮使用主题色背景 + 白色文字
- 插件卡片列表"打开"按钮使用描边样式（透明底 + 主题色文字 + 描边）
- 统一 UI 修复：下拉框样式跨页面对齐、按钮颜色在默认与新拟态风格间保持一致、硬编码文字移入字符串资源

### Bug 修复

- 修复 `filemanager` 插件路径错误：从 app 内部存储改为 `/storage/emulated/0/UIN_Tool/plugins`
- 修复 `calculator` 后端启动失败：移除不必要的 `pip install flask` 依赖
- 修复 `sysinfo` 插件二进制权限问题：构建时添加 `chmod +x`
- 修复 `RepoScreen` 缺少 `AppColors` 导入
- 修复 `SourceManageActivity` 主题使用 `UINToolTheme`
- 修复 `RepoPluginCard` 图标加载智能转型错误（委托属性）

---

## [5.6.0] - 2026-08-30

> 本版本聚焦**UI 系统完善、新拟态风格新增、语言切换功能**：完善 UI 个性化系统，新增新拟态（Neumorphism）风格，新增语言切换功能（支持跟随系统/简体中文/English）。共修改 92 个文件，新增 6240 行，删除 3850 行。

### 🎨 UI 系统完善

- 完善统一组件系统：所有页面统一使用 UnifiedButton、UnifiedCard、UnifiedTextField、UnifiedSwitch、UnifiedIconButton、UnifiedSlider、UnifiedChip 等组件
- 修复多处原始 Material3 组件未统一的问题（CodeEditorScreen、BackupScreen、BackendSettingsScreen、WidgetConfigScreen、UIConfigPropertyPanel）
- 修复 OnboardingScreen 硬编码颜色为主题色
- 统一新拟态阴影效果（neuRaised/neuInset）使用 BlurMaskFilter 实现
- UnifiedButton 支持长文本自动换行，不再截断
- DropdownPropertyRow 使用原生 Row+Text 替代 disabled UnifiedTextField，修复下拉框文字灰色问题
- UnifiedDialogs 重构：Popup + AnimatedVisibility 实现纯淡入淡出动画，dialogBackgroundOf() 支持渐变背景
- UIComponents 桥接层：所有旧 UIComponents 方法委托给 Unified* 组件
- ManageScreen、PluginManageScreen、ToolsScreen、DevToolsScreen、PermissionManagerScreen 等页面全面使用 Unified 组件

### ✨ 新拟态风格

- 新增新拟态（Neumorphism）风格预设，支持自定义阴影强度、内阴影、辉光效果
- 新增文件：NeuModifiers.kt（381行）- BlurMaskFilter 渲染引擎，neuRaised/neuInset/neuPressable/neuGlow 等修饰符
- 新增文件：NeuEffects.kt - 自定义波纹和辉光效果
- 新增文件：NeumorphicComponents.kt - NeuCard/NeuButton/NeuInput/NeuSwitch 等组件
- 新增文件：SpecialComponents.kt - 特殊组件
- 新增文件：UIConfigPreviewScreen.kt - 新拟态预览页面（35个控件展示）
- 新增文件：UIConfigNeumorphismPreview.kt - 新拟态独立预览
- 新增文件：UIConfigModels.kt - ConfigState 数据模型，loadConfigFromUIConfig/saveConfigToUIConfig 序列化
- 新增文件：StylePresets.kt - Default/Neumorphism 预设，toConfigState() 扩展
- 新增文件：StyleManager.kt - 风格切换、缓存、重置
- 新拟态组件支持：卡片、按钮、输入框、开关、芯片、滑块等
- 新拟态动画速度可调（快/中/慢）

### 🌐 语言切换

- 新增语言切换功能（内容属性 > 文字 > 语言）
- 支持：跟随系统、简体中文、English
- UinApplication.applyLocale() 设置 Locale 并更新 Configuration
- 语言设置持久化保存，重启后生效
- UI 个性化页面所有标签支持多语言（Str.get() 本地化）
- UIConfigSidebar 30+ 树节点标签本地化

### 🔧 其他改进

- 半透明效果（原玻璃效果）重命名，支持透明度调节滑块
- 修复半透明效果透明度调节不生效的问题（glassBackground 现在正确应用 alpha 覆盖）
- 修复文档中心页面顶部间距问题（DocBrowserScreen contentPadding）
- 修复 15 个中英文字符串错位问题（neumorphism/animation 字符串移到正确位置）
- 波纹效果开关说明：该开关控制 Material3 原生波纹，新拟态组件使用独立的阴影过渡动画作为点击反馈，两者互不影响
- 新增文件：SharedSupervisor.kt - 共享 Supervisor 进程管理
- build.gradle: versionCode 22, versionName "5.6.0"
- AndroidManifest.xml: 多处 activity 属性更新
- 多个 .tpk 测试插件包更新
- 修复部分已知问题

---

## [5.5.0] - 2026-08-22

> 本版本聚焦**原生插件兼容性修复、实体 Termux 架构升级与开发向导补全**：修复原生插件因接口默认方法字节码不兼容导致的崩溃（`-Xjvm-default=all` + 重建 host-sdk.jar + 重新打包 plugin.dex）、CUI 插件 proot 容器内启动脚本路径错误、崩溃后日志页不跳转、MarkdownRenderer `appendReplacement` 崩溃、DocViewerScreen 闪退等问题；补齐剪贴板伪权限声明（`READ_CLIPBOARD`/`WRITE_CLIPBOARD`）；**开发向导补全所有插件字段**并同步更新内置文档。新增**打开插件前的权限提示**、**实体 Termux 共享 Supervisor**（单个常驻进程管理所有插件后端，冷启动省掉 ~5s 初始化开销）、**启动环境自动安装**（bootstrap + Alpine 后台预装）、**4 个静态桌面快捷方式**替换动态插件快捷方式。

### 🐛 原生插件崩溃修复

- 原生插件 `AbstractMethodError` 崩溃：插件 `plugin.dex` 按旧 host-sdk.jar 编译（无 `onHostEvent` 等默认方法），运行时 Kotlin 默认方法以抽象方法形式存在 → 调用崩溃。修复：build.gradle 开启 `-Xjvm-default=all`（真实 JVM default 方法）、重建 host-sdk.jar（Java 镜像，默认方法签名与运行时一致）、按模板重新打包 plugin.dex、宿主增加反射守卫
- CUI 插件 proot 容器 `scripts/script.py` 找不到：proot 会将工作目录重置为 `/root`，启动命令现改为 `cd /plugins/<id> && <启动命令>`

### 🔐 剪贴板权限（伪权限）

- 新增伪权限 `READ_CLIPBOARD` / `WRITE_CLIPBOARD`：仅需在 plugin.json `permissions` 中声明即生效，无需运行时授权
- 开发向导「权限」弹窗已包含这两个伪权限；权限管理页对伪权限只做「声明 + 封禁」控制

### 🧙 开发向导字段补全

- 后端：`backendStartCommand`、`backendTimeout`、`backendHealthCheck`
- 外部内容接收（openWith）：开关 + 接收者名称 + MIME 类型 + 文本/链接/文件接收开关
- 权限：弹窗多选已覆盖全部常用权限（含伪权限）
- 插件说明（notice）保留
- **字段精简（v5.5.0 后期）**：不再提供「资源限制（最大内存/最长 CPU 时间/最大并发任务数）、依赖项、API 级别、后端保活」等输入项（不写向导生成的 plugin.json，见 12.3）；**修复代码编辑器始终显示默认 MainPlugin.java**——主类名变更后同步重新生成入口文件

### ⚖️ 打开插件前的权限提示

- **Web 插件**（有/无后端均可）：打开前弹窗列出**尚未授予**的权限，提供「确定」「不再提示」「管理权限」——「管理权限」直接跳转到该插件的权限管理页
- **原生插件**：每次打开都提示所需（声明）权限，提供「确定」「不再显示」——**先弹窗再打开插件**（原生权限由系统强制，应用层不拦截/不封禁）
- 权限管理页仅管理 **Web 插件** 权限（原生/CUI 插件不再显示）
- 权限中文显示名完善：如 `android.permission.READ_EXTERNAL_STORAGE` → 读取外部存储、`WRITE_EXTERNAL_STORAGE` → 写入外部存储
- 权限提示弹窗改用**宿主统一风格**（`UnifiedDialog`）渲染，与其它系统弹窗视觉一致
- 权限管理页移除**刷新按钮**，列表在授权/撤销后自动刷新

### 📥 保留会话单窗口

- 「关闭时保留会话」开关默认**开启**：默认启用单窗口去重（共享端口模式 + Web 插件时，同一插件**只保留一个后台窗口**——重复打开时把已有窗口带到前台，不再多开实例，多任务窗口仅显示一个）
- 用户在「开发工具」中显式关闭后，Web / CUI 插件每次打开独立实例（支持多开）

### 🧹 实体 Termux 后端自动回收

- 实体 Termux 的进程由 com.termux 自己的 UID 启动，宿主跨应用沙箱无法直接 kill；现改为**共享 supervisor 统一管理**：supervisor 每轮通过 `kill -0 $pid` 检查各插件进程是否存活，死了直接清理；空闲回收通过 `idle/<key>.start` 记录启动时间戳 + `idle/<key>` 超时分钟数判断（0=无限），超时即递归 SIGKILL 杀掉后端进程树，**不依赖插件实现 `/stop`**
- 空闲回收时长支持**自定义任意分钟数**（设置页「自定义（分钟）」输入框），也可选预设 3 / 5 / 10 / 15 分钟（默认 5）或「**无限**」（永不自动回收，仅主动停止时结束；不写 idle 文件）
- 宿主不再轮询判空闲，只做端口探测与状态清理；supervisor 负责实际杀进程
- 配合「后端运行设置」中的空闲回收超时，用户退出插件满设定时长后后端自动被杀，无需手动进 Termux 敲命令

### 🧾 权限按钮文案改短

- 权限管理页「一键授权/撤销所有权限」按钮改为短文案「**全部授权**」/「**全部撤销**」（en：`Grant All` / `Revoke All`），布局 `weight(1f)` 下完整显示不截断

### 🧱 插件模板按类型完善

- `README.md.tmpl` 重写为**类型化渲染**：根据插件类型（原生 / Web / Web+后端 / CUI）分别生成对应的目录树、开发指南、打包步骤与打包文件说明，修复原模板中 `{{MAIN_CLASS_PATH}}`/`{{WEB_SECTION}}`/`{{DEVELOPMENT_GUIDE}}` 等从未传入的占位符与 `{{PLUGIN_ID}` 拼写错误
- Web 模板变量补充 `PLUGIN_DESCRIPTION`，空白首页随插件描述渲染

### 📄 文档与兼容

- `permissions` / `dependencies` / MIME 等列表字段**同时兼容逗号分隔字符串与 JSON 数组**两种格式（向导回读 plugin.json 同样复用兼容解析）
- 测试插件 `plugin.json` 精简：移除 `signature`/`updateUrl`/`notice`/`backendRuntime`/`backendPort`/`backendEntry`/`backendPreCommand`/`backendMaxRetries`/`backendLogLevel`/`backendArgs` 等不必要或遗留字段，仅保留真实生效字段；`web_plugin_template` 改为纯前端（无 `plugin.dex`/`src/`）
- 内置文档（README / Help / CHANGELOG）同步更新；版本号升至 **5.5.0（Build 21）**

### 🏗️ 实体 Termux 共享 Supervisor

- 实体 Termux（proot 或本机模式）改用**单个常驻共享 supervisor**：容器/会话只初始化一次，所有插件后端作为 supervisor 的子进程运行，后续插件启动省掉 proot 初始化开销（冷启动约 5s）
- 内置 Termux（alpine，约 2s）保持不变（每插件独立 proot）
- 通信协议（控制目录 `<plugins根>/.uin/`）：`cmd/<key>.cmd`（启动命令）、`pid/<key>`（后端 PID）、`stop/<key>`（停止请求）、`idle/<key>`（空闲分钟数，0=无限）、`idle/<key>.start`（启动时间戳）、`alive`（supervisor 存活标记）、`host_alive`（宿主心跳，每 30s touch，超时 300s supervisor 自退）、`shutdown`（退出标记）、`keep_alive`（后台保活标记）
- proot 启动：`proot-distro login <container> --bind '<plugins根>:/plugins' -- sh -lc 'sh /plugins/.uin/supervisor.sh /plugins'`；本机：`sh '<plugins根>/.uin/supervisor.sh' '<plugins根>'`
- 空闲回收：supervisor 按各插件 `idle/<key>.start` 启动时间戳独立超时递归杀进程树；`kill -0 $pid` 检测进程存活
- 宿主存活期间 supervisor 常驻（即使所有后端回收完）；宿主退出时写 `shutdown` 标记，supervisor 自退（容器随之退出）
- 软件启动时后台自动预热 supervisor（`prewarm`），保存后端设置时同样触发
- 后端设置页新增「共享调度器」状态卡（RUN_COMMAND 权限 + supervisor 存活状态）
- 性能：去掉 probeRealTermux（省 1.5~4s）、轮询间隔 200ms、host_alive 超时 300s；热启动 ~0.5s、温重启 ~2s、冷启动 ~4s

### 🔋 后台保活

- 新增「后台保活」开关（后端设置页 → 实体 Termux 区块）
- 开启后：写入 `keep_alive` 标记，supervisor 不再因宿主进程被杀而退出（仅凭显式 `shutdown` 退出）；配合**电池优化豁免**（`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）+ 通知栏保活 + **Shizuku/Dhizuku** 权限保持后台存活
- 显示当前 Shizuku/Dhizuku 权限状态（可用/不可用）

### 🐛 崩溃修复与体验优化

- 修复 MarkdownRenderer `appendReplacement` 崩溃：替换字符串中含 `$` 时被当作组引用导致 `IllegalArgumentException`，三处 `appendReplacement` 全部改用 `Matcher.quoteReplacement()` 转义
- 修复 DocViewerScreen 闪退：`MarkdownRenderer.toHtml()` 异常未捕获导致整个 Activity 崩溃，新增 try-catch 显示错误信息
- 修复 DocViewerScreen 背景色与宿主不一致：CSS body background 由硬编码 `#f5f5f5` 改为 `transparent`，WebView 通过 `UIConfig.getBackgroundColor()` 设置背景色

### 🚀 启动环境自动安装

- 软件启动时后台自动检测并安装 Termux bootstrap + Alpine 容器（仅内置模式），无需用户手动操作
- bootstrap 安装完成后立即解除终端阻塞（`_isEnvironmentInstalling = false`），终端黑屏问题修复
- Alpine 安装完全异步，不阻塞终端创建；安装期间有 Toast 提示
- `ensureAlpine` 加入 `_isAlpineInstalling` 锁，防止并发 restore 导致 "container is busy"
- 安装 bootstrap 后自动写入环境变量文件（`writeEnvironmentToFile`），确保终端 bash 有正确环境

### 📱 静态桌面快捷方式

- 动态插件快捷方式替换为 **4 个常用页面静态快捷方式**：文档（DocBrowserActivity）、终端（TermuxActivity）、后端设置（BackendSettingsActivity）、UI 个性化（UIConfigActivity）
- 移除 `PluginManager` 中动态快捷方式的创建/刷新/删除逻辑，不再因频繁刷新超限

---

## [5.4.0] - 2026-08-10

> 本版本是**主动能力扩展（capability）**：新增**插件接收外部内容**（系统「分享 / 用其他应用打开」→ 中转页选择插件）与**插件多开**（同一插件同时运行多个独立实例），并新增「用…打开」中转页搜索与插件管理页「新增桌面快捷方式」入口。

### 📥 插件接收外部内容（Intent 中转，openWith）

- 新增**向外开放通道**：系统/其它应用「分享」或「用其他应用打开」的**文本、链接、文件**可发送给 UIN Tool，中转页列出所有声明 `openWith` 且匹配的插件，由用户选择交给哪个插件处理
- `plugin.json` 新增 **`openWith`** 字段：`enabled` / `label`（中转页显示名）/ `mimeTypes`（支持的 MIME，支持 `text/*`、`*/*` 等通配）/ `acceptText` / `acceptUrl` / `acceptFile`（分别开关文本、链接、文件三类）
- 支持**单文件、多文件（`SEND_MULTIPLE`）**接收，文件自动复制进插件 `<插件目录>/.incoming/`，供插件后端（proot 容器中挂载的 `/plugins/<id>/.incoming`）直接读取
- **Web 插件**读取方式：宿主注入 `window.UINOpenData` / `window.getOpenData()`，亦可用 `UINPlugin.getOpenData()`（返回 JSON 字符串 `{}`，含 `kind`/`type`/`mime`/`url`/`text`/`uri`/`name`/`filePath`/`files` 等字段）
- **原生插件**读取方式：`onHostEvent("host.open", bundle)` 携带 `instanceId` / `openDataJson`
- 仅 1 个匹配插件时**自动打开**；无匹配时中转页提示；中转页支持**搜索**（按显示名 / 插件 ID / 描述过滤）
- 声明 `openWith` 的插件会在系统分享面板中以「UIN Tool」入口出现（`ACTION_SEND` / `SEND_MULTIPLE` / `VIEW` + `text/*`、`*/*`、通用 MIME）

### 🧩 插件多开（Multi-Instance）

- **Web / CUI 插件默认支持多开**：每次打开都启动新实例，实例间页面、JS 接口、后端相互隔离
- **原生插件多开**：默认单实例（多次打开复用同一实例），开发工具页开启「原生插件多开（实验性）」后每次新建独立 `PluginInterface` 实例与 View
- 每个实例拥有全局唯一 **`instanceId`**，宿主层以「实例键」（`pluginId:instanceId`）隔离生命周期回调、WebView 缓存、原生插件实例与后端
- **后端与实例隔离**：默认多实例复用同一后端进程（共享端口）；「开发工具」的「每实例独立后端端口」开启后，每个实例独享后端进程与端口（`startBackendInstance` 按实例键启动），互不干扰

### 🔎 中转页搜索

- 「用…打开」中转页新增**搜索框**：按插件显示名 / 插件 ID / 描述实时过滤候选插件，方便插件较多时快速定位

### ➕ 插件管理页新增快捷方式

- 插件管理页列表项的**启动按钮改为「新增桌面快捷方式」**（图标 `＋`），点击直接为该插件创建桌面快捷方式，无需进入详情再操作

### 📦 版本升级

- 版本号升级至 **5.4.0（Build 20）**

---

## [5.3.0] - 2026-08-08

> 本版本是一次**全面完善（refinement）**：统一 UI 组件体系并落地玻璃效果、完善颜色选择器（可视化取色器 + 夜间模式）、增强插件分类管理、新增 Shizuku / Dhizuku 权限支持，并核实修复了 UI 个性化页面的全部功能。

### 🎨 新增渐变背景特效

- 新增**全局渐变背景**：可在「UI 个性化」→「效果」页开启/关闭，**所有页面统一生效**
- 支持**单选（单色渐变）/ 多选（多色渐变）**两种模式，多选可选 2-6 色，可添加/删除/修改
- 支持**渐变方向设置**：可分别指定「**起始方向**」与「**结束方向**」（6 方向可选）
- **默认单色渐变（按主题自适应）**：浅色 `#FFC4D6DF` / 深色 `#FF4C4F51`，方向**右下 → 左上**；旧版「多色三色默认」自动迁移，用户自定义配置不受影响
- 配置随保存持久化，**支持导出/导入**（含 `color`/`color_dark` 字段）与「恢复默认」
- 渐变绘制在主题根布局，**顶部标题栏跟随渐变背景**，深浅色主题自动跟随

### 🪟 玻璃效果调高透明度

- 玻璃卡片/玻璃背景透明度整体调高，玻璃质感更明显

### 🎨 统一 UI 组件体系（全面落地）

- `Unified*` 组件成为**唯一实现源**：统一按钮/卡片/输入框/文本/开关/标签/图标按钮/列表项/进度条/对话框体系等
- `UIComponents` 重构为**薄委托层**，全部屏幕（20+）迁移直接使用 `Unified*` 组件，API 完全兼容
- 统一卡片（Glass）/输入框/对话框支持**玻璃效果**：半透明背景、无边框、无阴影、跟随主题

### 🎨 颜色选择器完善

- 新增**可视化取色器**（色相条 + 饱和度/亮度面板，点击/拖动任意取色）与**十六进制输入框**，与 RGB/Alpha 实时同步
- 弹窗配色**跟随深浅色主题**（夜间模式），保留滑块与预设色板

### 🧩 插件管理与分类

- 插件详情页与导出/删除操作栏新增「**更换分类**」，支持单个/批量修改，可选已有分类或自定义
- 分类筛选栏支持**横向滑动**；插件项**长按**弹出详情弹窗（信息、文件结构、plugin.json 原文），可直接**更换分类 / 卸载**
- 复选框**仅在选择模式下显示**，顶栏新增选择模式开关；**批量删除修复**：支持一次删除全部选中插件（带数量确认框）

### 🎨 插件列表滚动条（移除）

- 工具页插件列表与插件管理页列表**移除右侧竖向滚动条**，列表项**原样滚动**、无动画位移

### 🪟 页面滑动切换动画不再渐暗

- `slide_in/out_left/right.xml` 全移除 alpha 淡入/淡出，新旧页面滑入/滑出**全程保持明亮**，仅保留位移与缩放

### 🪟 底部导航悬浮样式 / 向导操作栏 / 按钮描边

- 底部导航改为**悬浮样式**：卡片背景、圆角与阴影，覆盖在内容之上不裁切；点击**按压缩放**、选中图标放大、无涟漪
- 开发向导「下一步」操作栏改为**悬浮式纯透明**：去除固定高度/卡片底色/阴影，紧贴按钮；内容区**全高滚动**
- 描边按钮（Outlined）新增显式 1dp 主题描边，白色/透明背景按钮轮廓清晰

### 🪟 弹窗背景与主背景完全一致

- 弹窗（统一对话框/加载/底部/更新/颜色选择器/Alert）背景与主页面**同款渐变、完全不透明**，不再透出背后组件
- 原 Material3 `AlertDialog` 统一替换为 `UnifiedAlertDialog`；透明文字按钮加 1dp 主题描边（`UnifiedDialogTextButton`）

### 🎨 UI 个性化页面优化

- 顶部标签栏跟随背景色并移除底部描边线
- 渐变「模式 / 起始 / 结束方向」改为**下拉框**，全部渐变配置合并为一张卡片
- 代码编辑器文件列表背景跟随主背景
- **功能核实修复**：涟漪开关真实生效、状态栏/导航栏颜色可自定义、深色主色（`primary_dark`）接入主题

### 🔐 权限管理增强 + 状态自动刷新

- 新增 **Shizuku** 与 **Dhizuku** 权限支持（完全采用官方 API）
- 权限勾选状态**自动刷新**（回调/授权监听/返回页面触发），不再需手动下拉

### 🏗️ 代码结构优化

- 镜像常量、文件工具、大小格式化收敛到单一实现；仓储命名统一（`BackupRepository` → `IBackupRepository`）

### 📦 版本升级

- 版本号升级至 **5.3.0（Build 19）**

---

## [5.2.0] - 2026-08-06

### 📦 打包逻辑完善（打包所有内容）

- `JavaToDexCompiler.packageTpk` 重写：不再按类型只挑目录打包，改为递归整包项目目录（`web/`、`scripts/`、`scripts/backend/server.py`、`start.sh`、`res/`、`src/` 及任意资源全部打入 TPK），跳过隐藏文件与 `.tpk` 输出物，避免重复条目
- 显式添加 `plugin.json`、`icon.png`、`README.md`、原生占位/真实 `plugin.dex`（会优先识别真实 DEX 的 `dex\n` magic）
- Web 插件无 `web/index.html` 时仍写入默认页兜底

### 🔄 更新逻辑完善

- 静默更新（每天一次）：新增 `KEY_LAST_UPDATE_CHECK`（epoch day）与 `get/setLastUpdateCheckDay`、`get/setLastChangelog`，`MainContent` 顶部 `LaunchedEffect` 每天只触发一次后台检查，有新版本且未被忽略时弹出更新框
- 新增共享组件 `ui/components/UpdateContent.kt`（`ReleaseChangelog` Markdown 渲染 + `UpdateDialog` 弹窗 + `UpdateContent` 主体），Splash 开屏与管理页「检查更新」共用同一 UI
- 管理页「检查更新」卡片由纯文本 ConfirmDialog（只显示前 200 字、无 Markdown）改为完整 Markdown 的 `UpdateDialog`
- 版本更新引导页：`isVersionUpdate` 且有变更日志时使用全屏 Markdown 页面（`VersionUpdateScreen`），与弹窗共用 `ReleaseChangelog` 渲染

### 🚀 内置 Termux 装 Alpine 提速

- `ProotContainerManager.ensureAlpine()` 删除联网的 `pkg install proot-distro -y`（首装变慢的主要原因），现在只做存在性检查；首次只剩 `proot-distro restore`（解压约 19MB rootfs）一次性开销
- 若确实发现 proot-distro 缺失，只在日志/状态提示，restore 以清晰报错结束，不再静默联网

### 🧩 开发向导完善

- 打包完成不再自动退出：底部按钮打包前显示「Package」(打包)，成功后变为「Finish」(完成)，点击才退出
- 创建插件配置页补齐所有字段（最低宿主版本、API 级别、分类、更新地址、依赖项），新增权限多选（37 个权限 chip）
- `plugin.json` 编辑弹窗使用新 `JsonSyntaxHighlighter`（`VisualTransformation`）实现 JSON 语法高亮
- 配置字段右侧的信息图标改为统一总览：各字段旁的说明图标已移除，仅保留标题行右侧的总览按钮（弹窗完整介绍所有字段）

### 🖥️ 代码编辑器

- 文件树 `FileTreeItem` 改用 `combinedClickable`：长按弹出锚定菜单（查看属性 / 重命名）
- 属性弹窗显示文件名、类型、行数、字符数；重命名弹窗校验（非空、不重复），跨 `files`/`contents`/`currentFile` 同步重命名并提示成功/失败

### 🧾 插件管理页

- 点击插件卡片打开新的滚动详情对话框（`PluginDetailDialog`）：
  - **plugin.json 字段**：ID、版本、最低宿主版本、API 级别、名称、作者、描述、分类、界面类型、入口、主类、更新地址、插件说明、依赖、权限、启动命令
  - **文件结构**：插件目录内文件树（目录/文件带大小）
  - **plugin.json 原文**：从磁盘读取并格式化（失败回退 `PluginInfo.toJson()`）
  - 底部显示插件总大小与文件数，可直接运行插件

### ⚙️ 后端设置整理

- 「后端运行设置」从弹窗改为完整页面（`BackendSettingsActivity` + `BackendSettingsScreen`，带返回栏）：实现/环境/容器/空闲回收设置
- 实体 Termux 下新增「初始化命令」卡片，右上角复制图标一键复制；命令逻辑抽到 `BackendConfig.buildRealTermuxSetupCode()`，与插件运行引导共用同一实现
- 管理页卡片排序：插件管理 → 权限 → 开发工具 → 文档 → 备份 → UI 个性化 → 后端设置 → GitHub 加速 → 小组件 → 检查更新
- 开发页移除后端运行设置入口与旧 `BackendSettingsDialog.kt`

---

## [5.1.0] - 2026-08-06

### ⚙️ 后端运行架构重构（核心）

**新增全局后端运行设置：**
- 新增「后端运行设置」（`BackendConfig` + 开发页/管理页设置弹窗），全局统一控制所有后端插件的运行环境，持久化于 `uin_backend_prefs`：
  - **内置 Termux**（默认）：使用应用内置的精简 Termux，强制走 Proot 共享 Alpine 容器（`alpine`）
  - **实体 Termux**（`com.termux`）：通过 `RUN_COMMAND` 拉起外部 Termux，可再选 Termux 原生环境或 Proot 容器（容器名可配置，默认 `alpine`）
- 新增**空闲自动回收**：后端空闲超过可配置时间（默认 5 分钟，可设 3/5/10/15）自动停止，活动请求会刷新计时

**后端启动命令统一（`backendStartCommand`）：**
- 移除旧式按语言解释器启动（python/node/php/… + `backendPort`/`backendEntry`/`backendPreCommand`），全部统一为 `backend = "other"` + `backendStartCommand` 单一路径
- 插件打开后宿主执行 `sh -lc` 启动脚本，环境变量（`$PORT`、`$PLUGIN_ID`、`$PLUGIN_DIR`、`$WORK_DIR` 等）内联注入
- 旧式后端在加载时自动迁移（内存中合成启动命令），无需改动已发布插件
- **移除启动前命令（`backendPreCommand`）弹窗流程**：删除「现在运行/稍后/取消」询问对话框与 `PreCommandResultReceiver`，`pre_cmd_done` 标记不再使用

**实体 Termux 支持：**
- 新增 `RealTermuxRuntime` 封装 `com.termux.app.RunCommandService` 的 `RUN_COMMAND` 意图，新增 `com.termux.permission.RUN_COMMAND` 权限声明与 `com.termux` 包探测
- 启动失败时自动探测并给出引导：`allow-external-apps=true`、`termux-setup-storage`、`proot-distro install`、RUN_COMMAND 权限授予说明
- 实体 Termux 进程无法被宿主终止，后端停止改为调用约定的 HTTP `/stop` 接口优雅退出

### 🖥️ CUI 终端启动优化

- 内置 Termux：直接前台启动全屏 `TermuxActivity`（`EXTRA_SESSION_ACTION = SWITCH_TO_NEW_SESSION_AND_DONT_OPEN_ACTIVITY`），不再依赖悬浮窗权限
- 实体 Termux：通过 `RUN_COMMAND` 创建会话后拉起 `com.termux` 全屏终端
- 两路径均改为纯淡入转场（`overridePendingTransition(R.anim.fade_in, 0)`），修复交叉淡入淡出期间露出系统桌面的空档期

### 🧰 开发工具整合

- 「运行日志」与「开发者选项」合并为独立的「开发工具」页面（`DevToolsActivity`/`DevToolsScreen`），从管理页单一菜单进入
- 管理页移除「运行日志」「开发者选项」两个入口，新增「开发工具」与「后端运行设置」入口
- 崩溃后自动跳转到「开发工具」页面展示崩溃日志（原跳转日志页逻辑迁移至新页面）

### 🛠️ 插件开发完善

- web + 后端插件向导不再生成 `web/script.js`，改为生成脚本内联的 `web/index.html`（`simple_index.html.tmpl`）
- 后端模板改为统一生成 `scripts/start.sh`（启动命令）+ `scripts/backend/server.py`（读 `$PORT` + `/health`、`/stop` 端点），不再按语言生成不同后端入口
- `plugin.json` 编辑对话框补全后端字段（`backend="other"`、`backendStartCommand`、`backendStartEntry`、`backendAutoStart`、`backendTimeout`、`backendHealthCheck`），`applyPluginJson` 同步读回
- 开发页移除按语言选择后端的对话框，「Web UI + 后端」统一进入向导填写启动命令

---

## [5.0.0] - 2026-08-05

### 🌐 全量国际化（i18n）

- 全应用硬编码中文文案迁移至 string 资源：默认英文（en）+ 完整简体中文（zh-rCN），移除日文资源
- 覆盖 2600+ 字符串键，涉及全部屏幕：主界面、插件管理、权限、仓库、日志、备份、镜像、文档/帮助、开发向导、代码编辑器、桌面小部件等
- 修复资源键兼容性问题：数字开头键、Java 保留字键、撇号转义（aapt2 flatten）、缺失 Activity 标签等

### 🎨 动态主题引擎

- 新增 JSON 动态主题引擎：`UINToolTheme` 读取 UIConfig 配色即时生效，支持深色模式联动
- 插件 WebView 注入 `--uin-*` CSS 变量，主题色随应用同步
- 圆角半径、字号全部改为配置驱动，覆盖所有页面
- 管理底部导航栏与系统状态栏颜色跟随主题，修复紫色主题残留

### 🧭 底部导航重构

- 底部导航改为自绘（Row + clickable(indication=null)），规避 material3 NavigationBar / LocalIndication 版本差异
- 顶部细边框沿圆角收口绘制，指示图标改为终端提示符 `>_`
- 标签页切换加入水平滑动 + 淡入过渡动画（AnimatedContent）

### 🔄 下拉刷新统一

- 移除全部页面右上角刷新图标，统一改为 Material 3 PullToRefreshBox 下拉刷新
- 空列表状态同样支持下拉；指示器使用主题色并固定居中
- 8 个刷新页显示"上次更新时间"，时间淡入并在 1 秒后自动淡出

### ✨ UI 优化与交互

- 插件列表增删动画（animateItem + key）
- 仓库/插件管理加载改骨架屏（呼吸闪烁占位）
- 镜像管理"加镜像"改为右下角 FAB
- Toast 统一改为 Material Snackbar（全局宿主 + 生命周期感知）
- 玻璃特效落地到全部卡片与弹窗（UI 个性化开关控制）
- 全局 Activity 切换为「**滑动 + 淡入淡出**」：旧屏滑出并淡出、新屏滑入并淡入（`slide_in/out_*` 含位移与透明度动画）
- 页面滑动切换动画**新增缩放效果**：旧屏滑出时**缩小**（scale 1.0→0.9）、新屏滑入时**放大**（scale 0.9→1.0），pivot 取视图中心，切换更有前后层次感（位移 + 缩放 + 透明度复合动画）
- 管理页顶部栏统一为 `ManageTopAppBar`，颜色跟随主题与页面背景

### 🛠️ 其他优化

- 深浅色配色板可同时编辑混用，应用启动即加载主题
- 开屏恢复透明背景图标、加快启动（700ms 淡入缩放动画）
- 修复管理页返回/保存按钮点击无效、镜像弹窗紫色背景等问题

---

## [4.5.0] - 2026-08-03

### 🐧 Proot 容器运行时 + 自定义后端

#### Proot 容器运行时（`backendRuntime: "proot"`）

- 插件后端可在**共享 Alpine 容器**中运行，与宿主机环境隔离
- 首次使用时自动初始化 Termux 环境，并通过 `proot-distro restore` 从 `assets/alpine.tar.xz` 离线恢复 Alpine 容器
- `assets/alpine.tar.xz` 为 `proot-distro backup alpine` 生成的备份，内置预装 Python 等依赖环境
- 容器内可直接使用 `apk add` 安装依赖，不污染宿主 Termux 环境
- 插件目录自动绑定到容器内 `/plugins/<pluginId>`，入口文件在容器中直接可见
- 容器内 `127.0.0.1:PORT` 与宿主机互通，后端 API 调用无需额外配置
- 环境流水线：Termux 就绪 → Alpine 就绪 → 启动前命令 → 启动后端

#### 启动前命令（`backendPreCommand`）

- 插件可配置一条启动前命令，在 Termux 终端中执行（如安装依赖、初始化数据）
- 首次打开时弹窗选择：「现在运行」「稍后」「取消」
- 命令执行成功（exit 0）一次后永久跳过（`pre_cmd_done` 标记，存于 `plugin_data_<id>`）
- 执行失败时自动回到插件页并提示退出码与错误信息

#### 自定义后端模式（`backend: "other"`）

- 宿主不自动启动后端进程，由启动前命令在终端中自行启动服务
- 通过 TCP 端口轮询（200ms）判定后端就绪，超时放宽至 90s+ 以兼容容器冷启动
- 支持无端口插件（`backendPort: 0`），以 pre-command 会话存活即运行中

#### 后端连接提速

- 三处 OkHttpClient（PluginBackendManager / PluginHostActivity / PluginJSInterface）增加 `.proxy(Proxy.NO_PROXY)`，避免系统代理劫持 loopback 流量
- `waitForReady` 去掉 1s 硬编码延迟，改为 200ms TCP 端口探测 + HTTP 健康检查轮询
- 停止后端时按进程组 `SIGKILL`（`Os.kill(-pid, SIGKILL)`），确保 proot 子进程一并退出

#### 其他修复

- 修复引导页（Onboarding）闪烁与跳过后再弹出的问题：去除 SplashActivity 双重导航路径，统一由 Compose 驱动，并修复权限弹窗首帧闪现

#### 向导与文档

- 插件向导支持「后端运行环境」（Termux 本机 / Proot 容器）与「启动前命令」配置
- 后端选择新增「自定义（手动启动）」类型
- **CUI 终端插件**：创建插件新增「CUI 终端（命令行界面）」类型，4 步向导自动生成 `scripts/script.py` 示例脚本与启动命令配置
- 更新日志、帮助文档、README 同步更新

### 🧰 模板导出重构 + 开发工具优化

#### 插件模板导出重构

- 导出模板改为直接从 `assets/test_plugins/` 导出 **7 个打包好的插件**（cuitest / othertest / termux / allapi / storage / NativeTestPlugin / web_plugin_template），作为可导入的现成模板
- 导出时自动生成 `README.txt`，列出每个模板文件的用途与导入使用方法
- 清理了 assets 中原有的零散插件模板（`templates/`、`test_plugins/` 旧文件、根目录 `template.tpk`），统一由内置打包插件接管

#### 导出流程修复

- 修复「导出中...」按钮一直卡住的问题：导出改为在后台线程执行，完成后回到主线程复位状态
- Toast 显示线程安全化：后台线程调用 Toast 不再崩溃（自动切回主线程显示）

#### UI 优化

- 创建插件相关按钮改为纯主题色（`PrimaryButton`），移除渐变色样式

#### 构建优化

- 精简 `proguard-rules.pro`：仅保留可能被 R8 删除的重要代码——**空壳插件宿主占位实现**（`com.UIN.Tool.plugin.**` / `com.UIN.Tool.core.plugin.**`，即 DexClassLoader 加载外部 dex 所依赖的接口与宿主类）、`@JavascriptInterface` 方法、插件 JSON 模型等；移除「保留全部 androidx/compose/带空构造类」等过宽规则，缩小 release 包体积

---

## [4.4.4] - 2026-08-02

### 🎉 插件弹窗系统统一 + 交互修复

#### 插件弹窗系统统一

- 插件弹窗全部改用应用内置的 Compose 统一对话框组件（`UnifiedDialog` / `UnifiedConfirmDialog` / `UnifiedInfoDialog`）
- 移除旧的 `UnifiedViewDialog` 自定义弹窗实现
- JS `alert` / `confirm` / 确认对话框 / 输入对话框 / 特殊权限弹窗统一走同一套弹窗组件

#### 弹窗排队机制

- 多个弹窗请求按顺序排队显示，不再互相覆盖
- 上一个弹窗关闭后自动展示下一个
- 弹窗请求支持回调方式：`showConfirmDialog(title, message, callbackId)`、`showPromptDialog(title, hint, callbackId)`

#### 交互修复

- 修复插件页面无法滚动/点击的问题：对话框覆盖层默认隐藏，仅在弹窗显示时显示
- 修复确认对话框不显示的问题
- 修复截图功能无法保存的问题（改用视图绘制方式捕获画面）
- 修复截图时无存储权限静默失败的问题

---

## [4.4.0] - 2026-07-28

### 🎉 重大更新：插件数据持久化存储 + 权限系统完善

#### 插件数据持久化存储

- **统一数据存储系统**：
  - 基于 SharedPreferences 的键值对存储
  - 支持 String、Int、Long、Boolean、Float、JSON 全类型
  - 每个插件拥有独立的存储空间（`plugin_data_{pluginId}`）
  - 数据版本管理，支持插件升级时数据迁移

- **插件数据目录**：
  - `data/` 目录：插件用户数据存储
  - `cache/` 目录：插件缓存文件存储
  - 更新插件时自动保留 `data/` 目录，用户数据不丢失
  - 卸载插件时自动清理所有数据

- **文件系统 API（Web 插件 JavaScript）**：
  - `writeFile(fileName, content)`：写入文件
  - `readFile(fileName)`：读取文件
  - `deleteFile(fileName)`：删除文件
  - `fileExists(fileName)`：检查文件是否存在
  - `listFiles()`：列出所有文件
  - `getFileSize(fileName)`：获取文件大小
  - `clearCache()`：清理缓存

- **KV 存储 API（Web 插件 JavaScript）**：
  - `setStorage(key, value)` / `getStorage(key)`：字符串存储
  - `setStorageInt(key, value)` / `getStorageInt(key, default)`：整数存储
  - `setStorageBool(key, value)` / `getStorageBool(key, default)`：布尔存储
  - `setStorageFloat(key, value)` / `getStorageFloat(key, default)`：浮点数存储
  - `setStorageJSON(key, json)` / `getStorageJSON(key)`：JSON 存储
  - `removeStorage(key)`：删除键
  - `clearStorage()`：清空所有数据
  - `containsStorageKey(key)`：检查键是否存在
  - `getAllStorage()`：获取所有数据
  - `getStorageKeys()`：获取所有键

- **批量操作 API（Web 插件 JavaScript）**：
  - `setStorageBatch(jsonData)`：批量写入
  - `getStorageBatch(keys)`：批量读取

- **数据统计 API（Web 插件 JavaScript）**：
  - `getStorageStats()`：获取存储统计（KV 数量、文件数量、总大小、缓存大小）
  - `getDataVersion()`：获取数据版本
  - `exportData()`：导出所有数据为 JSON
  - `importData(jsonData)`：从 JSON 导入数据

- **原生插件存储 API（Kotlin）**：
  - `PluginContext.putString/getString`：字符串存储
  - `PluginContext.putInt/getInt`：整数存储
  - `PluginContext.putBoolean/getBoolean`：布尔存储
  - `PluginContext.putJSON/getJSON`：JSON 存储
  - `PluginContext.writeFile/readFile`：文件读写
  - `PluginContext.deletePluginFile`：删除文件
  - `PluginContext.listPluginFiles`：列出文件
  - `PluginContext.getPluginFileSize`：获取文件大小
  - `PluginContext.getStorageStats`：获取存储统计
  - `PluginContext.getPermissionState/setPermissionState`：权限状态管理

- **数据迁移**：
  - 旧版 `web_plugin_` SharedPreferences 数据自动迁移到新系统
  - 首次启动时自动执行迁移，用户无感知

---

#### 权限系统全面完善

- **永久授权状态**：
  - 插件权限状态持久化存储到 SharedPreferences
  - 状态值：0=未授权（显示弹窗），1=已授权（直接进入），2=已拒绝（直接进入）
  - 一次授权，永久生效，不再重复弹窗

- **权限状态管理**：
  - `PluginContext.getPermissionState()`：读取权限状态
  - `PluginContext.setPermissionState(state)`：写入权限状态
  - `PluginContext.shouldShowPermissionDialog()`：检查是否需要弹窗
  - 支持清除权限状态（用于调试或重新授权）

- **权限弹窗优化**：
  - Material Design 3 风格弹窗
  - 显示所有缺失权限及其说明
  - 普通权限和特殊权限分组显示
  - 点击取消直接退出，不进入插件
  - 点击授权请求权限，授予后进入插件

- **权限请求流程**：
  - 状态 1：直接进入插件
  - 状态 0 或 2：检查实际权限，缺失则弹窗
  - 用户点击授权 → 请求权限 → 授予后状态设为 1
  - 用户点击取消 → 状态设为 2，退出插件
  - 部分权限被拒绝 → Toast 提示，状态设为 1，不再弹窗

- **特殊权限处理**：
  - 悬浮窗、修改系统设置等特殊权限
  - 引导用户去系统设置手动开启
  - 特殊权限被拒绝后仍可进入插件（部分功能不可用）

- **权限状态可视化**：
  - 插件管理页面显示权限状态
  - 权限管理页面可查看每个插件的权限详情
  - 一键授权所有权限

---

#### Web 插件 API 大幅扩展

新增 **140+ 个 API** 接口，覆盖以下类别：

| 分类 | API 数量 | 说明 |
|------|---------|------|
| 设备信息 | 16 | 型号、版本、屏幕、内存、CPU、构建信息等 |
| 传感器 | 9 | 加速度计、陀螺仪、光线、距离、磁场、方向、气压、温度、湿度 |
| 位置服务 | 2 | 获取位置、反向地理编码 |
| 屏幕/显示 | 5 | 亮度、自动亮度、显示信息、字体缩放 |
| 系统设置 | 7 | 飞行模式、蓝牙、WiFi、移动数据、位置、NFC、自动旋转、勿扰 |
| 存储信息 | 3 | 总容量、可用容量、使用百分比 |
| 网络数据 | 11 | 网络信息、WiFi信息、信号强度、运营商、IP、速度、Ping |
| 电池 | 5 | 电量、健康、电压、温度、技术 |
| 音频 | 5 | 音量、最大音量、静音、耳机状态 |
| 时间/日期 | 5 | 当前时间、时区、夏令时 |
| 系统语言 | 4 | 系统语言、国家、区域 |
| 应用管理 | 7 | 应用列表、打开应用、应用信息 |
| 文件操作 | 15 | 读写删除、复制移动、目录操作、文件信息 |
| 网络请求 | 5 | GET、POST、PUT、DELETE、下载 |
| 权限 | 3 | 检查、请求、批量请求 |
| UI | 4 | 加载、确认对话框、输入对话框 |
| 剪贴板 | 3 | 复制、获取、清空 |
| 振动 | 2 | 震动、取消 |
| 通知 | 2 | 发送、取消 |
| 系统操作 | 10 | 打开各种设置、全屏、常亮、截图 |
| 事件 | 2 | 发送事件、添加监听 |

---

#### 代码编辑器增强

- **语法高亮修复**：修复 TextMate 语法加载问题
- **主题应用优化**：切换文件时正确应用主题
- **性能优化**：减少不必要的重组

---

#### Bug 修复

- 修复权限弹窗点击取消后仍进入插件的问题
- 修复权限状态持久化失败的问题
- 修复部分权限被拒绝后仍反复弹窗的问题
- 修复 `PluginPermissionManager` 方法签名错误
- 修复 `PluginJSInterface` 缺失 `ping` 等 API 的问题
- 修复 `setStorageBatch` 方法不存在的问题
- 修复权限请求结果回调未正确转发的问题

---

## [4.2.0] - 2026-07-24

### 🎉 重大更新：Termux 后端集成 + 插件开发增强

#### Termux 后端集成

- **插件后端支持**：Web 插件可直接启动 Termux 后端服务
  - 支持 Python、Node.js、PHP 语言后端
  - 支持二进制可执行文件作为后端
  - 后端服务自动启动，用户无感知
  - 后端进程生命周期管理（插件关闭时自动停止）

- **后端通信协议**：
  - HTTP API 通信（无需 WebSocket）
  - 后端必须提供 `/health` 健康检查端点
  - 后端自动分配端口（默认 8000）

- **后端模板**：`python_template.tpk` 模板
  - 使用 Python 内置 `http.server`，无需安装 Flask
  - 兼容 Python 3.14+（移除 `cgi` 模块依赖）
  - 支持计算、记录、查询、系统命令等 API

#### 插件系统增强

- **插件说明功能**：
  - 插件可在 `plugin.json` 中声明 `notice` 字段
  - 首次打开插件时自动显示说明弹窗
  - 用户可选择「不再提示」或「稍后提醒」
  - 插件管理页面可查看完整说明

- **插件创建向导优化**：
  - 统一「创建插件」入口，弹窗选择前端类型
  - 支持原生 UI、纯 WebView、WebView + 后端三种模式
  - 后端选择：Python、Node.js、PHP、二进制文件
  - Web 插件默认生成空白 HTML/CSS/JS 文件
  - 二进制后端支持直接选择可执行文件

#### 开发工具增强

- **导出模板**：新增 `python_template.tpk` 模板
- **代码编辑器**：
  - 原生和 Web 插件都支持代码编辑器
  - 导入已有 Web 项目 (ZIP) 功能

#### 后端管理

- **PluginBackendManager**：统一管理后端进程
  - 进程启动/停止/状态查询
  - 输出监控（stdout/stderr）
  - 健康检查（等待服务就绪）
  - 端口自动分配

---

### 🎨 UI 统一与优化

- 插件说明弹窗使用 Compose `AlertDialog`
- 白色背景，Material 3 按钮样式
- 移除所有 Emoji
- 开发页面按钮颜色统一

---

## [4.1.0] - 2026-07-17

### 🎉 重大更新：代码编辑器升级 (Sora Editor)

#### 代码编辑器全面升级

- **Sora Editor 集成**：采用专业的 Sora Editor 引擎
  - 基于 `io.github.rosemoe:sora-editor` 0.24.4
  - 使用 `AndroidView` 在 Compose 中完美嵌入
  - 支持 30+ 种编程语言语法高亮

- **TextMate 语法高亮**：
  - 支持 Java、Kotlin、Python、JavaScript、TypeScript
  - 支持 HTML、CSS、JSON、XML、Markdown
  - 支持 Shell、SQL、Go、Rust、PHP、Ruby、Swift
  - 支持 Dart、Lua、Scala、Perl、Haskell、Elixir
  - 支持 Erlang、Clojure、Groovy、Dockerfile、Makefile
  - 支持 INI、Properties、TOML、YAML 等 30+ 种语言

- **主题系统**：内置 28+ 种代码编辑器主题
  - 深色主题：dark-plus、dracula、one-dark-pro、material-theme 等
  - 浅色主题：vitesse-light、github-light、solarized-light 等
  - 一键切换主题，实时生效

- **编辑器功能增强**：
  - 行号显示
  - 代码折叠
  - 括号匹配高亮
  - 智能自动缩进
  - 撤销/重做历史
  - 文件树管理（侧边栏）
  - 文件类型图标

---

## [4.0.0] - 2026-07-14

### 🎉 重大重构：Kotlin + Jetpack Compose 全面升级

#### 技术栈全面升级

- **Kotlin 全面迁移**：核心代码从 Java 迁移到 Kotlin
  - 134 个 Kotlin 文件，39 个 Java 文件
  - 利用 Kotlin 空安全、协程、扩展函数等特性
- **Jetpack Compose**：UI 全面迁移到声明式 Compose 框架
  - Compose 2024.09.00 BOM
  - Material 3 设计语言
- **MVVM 架构**：引入 ViewModel + StateFlow 响应式状态管理
- **Repository 模式**：数据层与业务层分离
- **依赖注入**：ServiceLocator 统一管理服务实例

#### UI 全面升级

- **Material 3 设计系统**：全新视觉风格
- **深色模式完善**：完整的深色/浅色主题切换
- **玻璃效果**：毛玻璃质感的 UI 组件
- **完整颜色选择器**：RGB + Alpha 通道独立调节
- **38+ 颜色配置项**：全部颜色可自定义
- **7 种圆角配置**：全面控制 UI 形状

#### 终端功能（基于 Termux）

- **内置 Termux 引擎**：完整集成 Termux 终端模拟器
- **完整 Linux 环境**：APT 包管理器、bash/zsh 等
- **多会话支持**：同时运行多个终端会话
- **多窗口支持**：Android 7.0+ 多窗口/分屏

#### 插件系统增强

- **插件权限系统**：基于 Android 权限模型的插件权限管理
- **插件依赖检查**：自动检查并提示缺失依赖
- **UI 配置导入导出**：支持配置备份和分享
- **完整的备份系统**：备份插件、配置、UI 主题

#### 开发工具增强

- **插件创建向导**：可视化步骤引导创建插件
- **内置代码编辑器**：支持缩放、语法高亮、文件管理
- **Web 项目导入**：支持导入已有的 Web 项目 ZIP 包

#### 性能优化

- 冷启动时间优化 30%
- Compose 重组优化
- WebView 缓存池管理
- 内存占用优化

---

## 升级指南

### 从 v5.0.0 升级到 v5.1.0

v5.1.0 重构了后端运行架构，升级前请注意：

1. **后端运行环境改为全局配置**：旧插件中的 `backendRuntime`/`backendPort`/`backendEntry`/`backendBinary` 等字段不再用于新式启动流程，加载时自动迁移为 `backendStartCommand`（内存中完成，不写回插件文件），无需改动插件
2. **启动前命令弹窗移除**：旧版「现在运行/稍后/取消」的 `backendPreCommand` 弹窗流程已删除，`pre_cmd_done` 标记不再使用
3. **运行环境切换**：如需使用实体 Termux 运行后端，需在「开发」/「管理」页的「后端运行设置」中切换，并按引导开启 `allow-external-apps`、执行 `termux-setup-storage`、授予 RUN_COMMAND 权限
4. **后端停止方式变化**：实体 Termux 进程无法被宿主终止，后端需实现 `/stop` 端点以优雅退出
5. **新增空闲自动回收**：后端空闲超过设定时间（默认 5 分钟）会自动停止

### 从 v4.4.0 升级到 v4.4.4

v4.4.4 是插件弹窗与交互修复版本，升级前请注意：

1. **弹窗外观变化**：插件弹窗统一改用内置 Compose 对话框组件，样式与交互略有调整
2. **弹窗排队**：多个弹窗请求将依次显示，不再互相覆盖
3. **API 新增**：新增 `showConfirmDialog`、`showPromptDialog` 回调式弹窗 API
4. **兼容性**：完全向后兼容，插件无需修改

### 从 v4.2.0 升级到 v4.4.0

v4.4.0 是数据持久化和权限系统完善版本，升级前请注意：

1. **数据自动迁移**：旧版插件数据自动迁移到新存储系统，无需手动操作
2. **权限状态重置**：升级后部分插件的权限状态可能需要重新授权
3. **API 兼容性**：新增 API 完全向后兼容，旧插件无需修改
4. **存储位置变化**：插件数据现在存储在 `data/` 目录下

### 从 v4.1.0 升级到 v4.2.0

v4.2.0 是 Termux 后端集成版本，升级前请注意：

1. **Termux 环境**：需要 Termux 终端环境已安装
2. **Python 后端**：首次使用会自动安装 FastAPI 依赖
3. **插件说明**：旧插件可手动添加 `notice` 字段到 `plugin.json`
4. **兼容性**：完全向下兼容

### 从 v3.x 升级到 v4.0.0

v4.0.0 是一次重大重构，升级前请注意：

1. **UI 完全重写**：基于 Compose 的全新 UI
2. **配置不兼容**：旧版 UI 配置需要重新设置
3. **插件兼容**：插件系统保持向后兼容
4. **终端功能增强**：基于 Termux 的完整终端体验

---

| 项目 | 信息 |
|------|------|
| 文档版本 | 8.3.0 |
| 最后更新 | 2026年12月13日 |
| 对应应用版本 | v8.3.0 (Build 32) |

---

© 2026 UIN Team. All Rights Reserved.
