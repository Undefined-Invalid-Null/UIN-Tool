# ============================================================
# R8 构建错误修复 - 缺失类忽略规则（必须放在最前面）
# ============================================================

-dontwarn java.lang.invoke.MethodHandleProxies
-dontwarn javax.lang.model.element.Modifier
-dontwarn kotlin.Cloneable$DefaultImpls

# 其他可能缺失的类
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.objectweb.asm.**
-dontwarn org.apache.commons.compress.**

# 忽略所有警告（作为最后手段）
-ignorewarnings

# ============================================================
# 空壳插件宿主占位实现（DexClassLoader 运行时加载外部 dex）
# ============================================================
# 插件通过 PluginManager 用 DexClassLoader 加载外部 plugin.dex，
# 以 loadClass(mainClass).newInstance() as PluginInterface 实例化，
# 并通过 WebView JS 桥 / JSON 配置名驱动调用。因此插件接口、宿主
# 占位类、JS 桥方法都必须原样保留，否则 R8 混淆后运行时会崩溃。

# 插件接口契约（外部 dex 编译依赖 & 运行时转型目标，含全部方法签名）
-keep public interface com.UIN.Tool.plugin.PluginInterface { public *; }

# 宿主占位实现：插件管理器、宿主 Activity、插件上下文、JS 桥、
# 后端/权限/proot 容器等全部按原名保留
-keep class com.UIN.Tool.plugin.** { *; }
-keep class com.UIN.Tool.core.plugin.** { *; }

# WebView JS 桥 @JavascriptInterface 方法（JS 按方法名调用，必须保留）
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ============================================================
# 插件 JSON 配置 / 仓库数据解析模型（按字段名解析）
# ============================================================

-keep class com.UIN.Tool.domain.model.PluginInfo { *; }
-keep class com.UIN.Tool.domain.model.RepoPluginInfo { *; }
-keep class com.UIN.Tool.domain.model.ReleaseInfo { *; }
-keep class com.UIN.Tool.domain.model.BackupInfo { *; }
-keep class com.UIN.Tool.domain.model.MirrorItem { *; }

# ============================================================
# Android 清单组件（AGP 会自动保留，此处保底）
# ============================================================

-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class * extends android.app.Application

# A-15：原「自定义 View 三构造器 keep」已删除——app 模块没有任何自定义 View
# （布局全部由 Compose / 框架组件消费），该规则纯属噪音。

# ============================================================
# R8 基础保留
# ============================================================

-keepattributes *Annotation*,Signature,Exceptions,InnerClasses,EnclosingMethod

-keepclasseswithmembernames class * {
    native <methods>;
}

-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 行号信息（便于崩溃堆栈定位）
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# o.txt 第 11 条：BouncyCastle 的类通过反射按算法名加载，minify 下保留并忽略可选依赖
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**

# ============================================================
# ARSCLib 内嵌的 android 框架接口副本（release 首启必崩的 P0）
# ============================================================
# io.github.reandroid:ARSCLib:1.4.0 的 classes.jar 里打包了两份框架接口：
#     android/util/AttributeSet.class
#     android/content/res/XmlResourceParser.class
# 它们只是为了让 ARSCLib 的 ResXmlPullParser 编译通过，但作为 **program**
# 输入进 R8 后，R8 会把它们当成自己的类改名（7.0.0 release 里
# android.util.AttributeSet 被改成了 wb0）。结果 AppCompatDelegateImpl 的
#     onCreateView(View, String, Context, AttributeSet)
# 在运行时没有实现框架的 LayoutInflater.Factory2 抽象方法，任何 Compose
# Activity 一 setContent() → installDecor() 就抛：
#     java.lang.AbstractMethodError: abstract method
#     "android.view.View LayoutInflater$Factory2.onCreateView(View,String,Context,AttributeSet)"
#
# 保留这两个类的原名，描述符才会和框架一致。运行时 ClassLoader 采用
# parent-first，boot classpath 里的框架接口优先，APK 里这份副本不会被使用。
-keep,allowshrinking class android.util.AttributeSet { *; }
-keep,allowshrinking class android.content.res.XmlResourceParser { *; }
-dontwarn android.util.AttributeSet
-dontwarn android.content.res.XmlResourceParser

# ============================================================
# ARSCLib 内嵌的 org.xmlpull 接口副本（7.1.0 release 开屏必崩的 P0）
# ============================================================
# 同一个 classes.jar 里还有整份 org/xmlpull/v1：
#     XmlPullParser.class / XmlSerializer.class
#     XmlPullParserFactory.class / XmlPullParserException.class
# Android 框架（android.content.res.XmlBlock$Parser）和 Compose 的
# painterResource 用的都是**平台版** org.xmlpull.v1.XmlPullParser；R8 把
# ARSCLib 这份当 program 类改名后，Compose 生成的代码会要求一个改名后的
# 接口（7.1.0 release 里是 p4f），而传进来的解析器只实现了平台接口：
#     java.lang.IncompatibleClassChangeError: Class 'android.content.res.XmlBlock$Parser'
#     does not implement interface 'p4f' in call to 'int p4f.next()'
# 开屏 SplashScreenWithUpdate → painterResource(ic_splash_foreground) 直接崩。
#
# 同样保留原名：描述符会写回 org.xmlpull.v1.XmlPullParser，运行时
# parent-first 命中 boot classpath 的平台接口，APK 里这份副本不会被使用。
# 注意 -keep class 也匹配 interface，所以一条规则覆盖整个包。
-keep,allowshrinking class org.xmlpull.** { *; }
-dontwarn org.xmlpull.**
