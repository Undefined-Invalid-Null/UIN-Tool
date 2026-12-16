package com.UIN.Tool.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.UIN.Tool.ui.screen.manage.ConfigState
import com.UIN.Tool.ui.screen.manage.buildUiConfigJson
import com.UIN.Tool.ui.screen.manage.loadConfigFromUIConfig
import com.UIN.Tool.utils.UIConfig
import org.json.JSONObject

object StyleManager {

    /**
     * miuix 预设版本。
     *
     * 某个风格的预设一旦改版（形状 / 调色板变化），老用户本地槽位里仍是首次
     * 进入时的旧预设。把它写进风格配置，切换时按版本号判断是否需要一次性重铺，
     * 既能让新预设生效，又不会每次都抹掉用户之后的微调。
     */
    private const val MIUIX_PRESET_VERSION = 4

    /**
     * 3 → 4 的修复点：旧版 miuix 预设把「玻璃效果」强制写成关闭，
     * 切过去后卡片 / 下拉框变成不透明纯白，与页面渐变、主题色脱节。
     * 迁移时只有在「正停在 miuix」这一种情况下需要用出厂效果修复，
     * 其它路径都直接继承 App 当前设置。
     */
    private const val MIUIX_EFFECT_FIX_VERSION = 4

    /**
     * 液态玻璃预设版本。8.3.0 首次引入，之后若形状 / 尺寸预设改版，+1 即可让
     * 老用户的玻璃槽位一次性重铺；配色 / 玻璃 / 字体与 Miuix 一样不归预设管。
     */
    private const val LIQUIDGLASS_PRESET_VERSION = 1

    private val styleCustomizations = mutableMapOf<String, ConfigState>()
    private var _currentStyle by mutableStateOf("default")

    fun init() {
        _currentStyle = if (UIConfig.isInitialized()) UIConfig.getInstance().getCurrentStyle() else "default"
        // 老用户可能上次就停在 miuix，且槽位里是旧版预设（例如旧的蓝色配色）。
        // 启动时一次性迁移，避免“打开就是旧样子、点卡片也不变”。
        if (_currentStyle == "miuix") ensureMiuixPreset()
        if (_currentStyle == "liquidglass") ensureLiquidGlassPreset()
    }

    /**
     * 若本地 miuix 槽位还是旧版预设，按当前 [StylePresets.MIUIX] 一次性重铺。
     *
     * 当前不在 miuix：只改槽位，等 [switchStyle] 载入；当前就在 miuix：
     * 直接重铺“使用中的配置”，让启动时就能看到新预设。
     * 槽位里已有新版标记时直接返回，不会覆盖用户之后的微调。
     */
    fun ensureMiuixPreset(): Boolean {
        if (!UIConfig.isInitialized()) return false
        val ui = UIConfig.getInstance()
        val slot = ui.getStyleConfig("miuix")
        val savedVersion = slot?.optInt("miuixPresetVersion", 0) ?: 0
        if (savedVersion >= MIUIX_PRESET_VERSION) return false
        // 正停在 miuix：保留用户已经调过的 miuix 槽（配色 / 玻璃 / 字体）；
        // 不在 miuix：直接镜像 App 当前风格，保证切过去后调色板完全一致。
        val onMiuix = ui.getCurrentStyle() == "miuix"
        val current = if (onMiuix) (slot ?: ui.getConfig()) else ui.getConfig()
        // 老版本切 miuix 时会把当时 App 的主题色整份换成出厂白底，用户的配色
        // 还在「默认」风格的槽里。若 miuix 槽的配色仍是出厂值（说明用户没在
        // miuix 里单独改过色），一次性把默认风格的调色板找回来。
        val defaultSlot = ui.getStyleConfig("default")
        val source = if (onMiuix && defaultSlot != null &&
            isFactoryPalette(current) && !isFactoryPalette(defaultSlot)
        ) {
            defaultSlot
        } else {
            current
        }
        val json = miuixSeed(source, ui)
        if (onMiuix && savedVersion < MIUIX_EFFECT_FIX_VERSION) {
            // 旧预设（< 4）把玻璃强制写成关闭，导致卡片 / 下拉框纯白。
            // 这次迁移在「正停在 miuix」时恢复出厂默认（开），否则永远白着。
            json.optJSONObject("experimental")?.put("enableGlassEffect", true)
        }
        // 当前正停在 miuix：直接重铺“使用中的配置”，否则只改槽位、等切换时载入。
        if (ui.getCurrentStyle() == "miuix") {
            ui.seedStyleConfig("miuix", json)
        } else {
            ui.seedStyleSlot("miuix", json)
        }
        return true
    }

    /**
     * miuix 是「形态皮肤」，不是一套新调色板。
     *
     * 早先的预设把 miuix 当独立风格整份铺底：配色写死成出厂白底，玻璃 / 字体
     * 也一并关掉。于是切到 miuix 后，页面背景仍走用户的渐变与主题色，卡片、
     * 下拉框却变成不透明纯白 —— 看起来像「没用 App 主题色」。
     *
     * 现在只保留 miuix 自己的形状 / 尺寸 / 字号（[StylePresets.MIUIX]），
     * 配色（theme / theme_dark）与玻璃、字体、涟漪一律从 [source] 原样带入。
     */
    private fun miuixSeed(source: JSONObject, ui: UIConfig): JSONObject {
        val defaults = StylePresets.getDefaults("miuix").toConfigState().copy(
            themeMode = ui.getThemeMode(),
            language = ui.getLanguage(),
            enableMiuix = true,
            enableNeumorphism = false
        )
        val seed = buildUiConfigJson(defaults, JSONObject(), ui.shouldUseDarkTheme())
        source.optJSONObject("theme")?.let { seed.put("theme", JSONObject(it.toString())) }
        source.optJSONObject("theme_dark")?.let { seed.put("theme_dark", JSONObject(it.toString())) }
        seed.optJSONObject("experimental")?.let { exp ->
            source.optJSONObject("experimental")?.let { src ->
                if (src.has("enableGlassEffect")) {
                    exp.put("enableGlassEffect", src.optBoolean("enableGlassEffect", true))
                }
                if (src.has("translucentAlpha")) {
                    exp.put("translucentAlpha", src.optDouble("translucentAlpha", 0.5))
                }
                if (src.has("enableRipple")) {
                    exp.put("enableRipple", src.optBoolean("enableRipple", true))
                }
            }
        }
        seed.optJSONObject("font")?.let { font ->
            source.optJSONObject("font")?.let { src ->
                if (src.has("fontFamily")) {
                    font.put("fontFamily", src.optString("fontFamily", "sans-serif"))
                }
                if (src.has("enableBold")) {
                    font.put("enableBold", src.optBoolean("enableBold", true))
                }
            }
        }
        seed.put("miuixPresetVersion", MIUIX_PRESET_VERSION)
        return seed
    }

    /**
     * 若本地液态玻璃槽位还是旧版预设，按当前 [StylePresets.LIQUIDGLASS] 一次性重铺。
     *
     * 与 [ensureMiuixPreset] 的区别：玻璃是 8.3.0 才新增的风格，没有历史调色板
     * 需要找回，因此逻辑更简单 —— 只把「形态」重铺，颜色 / 玻璃 / 字体等全部从
     * 当前 App 配置或玻璃槽位自身带入。
     */
    fun ensureLiquidGlassPreset(): Boolean {
        if (!UIConfig.isInitialized()) return false
        val ui = UIConfig.getInstance()
        val slot = ui.getStyleConfig("liquidglass")
        val savedVersion = slot?.optInt("liquidGlassPresetVersion", 0) ?: 0
        if (savedVersion >= LIQUIDGLASS_PRESET_VERSION) return false
        val onGlass = ui.getCurrentStyle() == "liquidglass"
        val current = if (onGlass) (slot ?: ui.getConfig()) else ui.getConfig()
        val json = liquidGlassSeed(current, ui)
        if (onGlass) {
            ui.seedStyleConfig("liquidglass", json)
        } else {
            ui.seedStyleSlot("liquidglass", json)
        }
        return true
    }

    /**
     * 液态玻璃是「形态皮肤」，不是一套新调色板。
     *
     * 配色（theme / theme_dark）、玻璃开关、半透明度、涟漪与字体全部从 [source]
     * 原样带入，只保留 [StylePresets.LIQUIDGLASS] 的形状 / 尺寸 / 字号。
     * 这样用户在默认 / 新拟态 / Miuix 里调过的调色板切到玻璃后仍然一致。
     */
    private fun liquidGlassSeed(source: JSONObject, ui: UIConfig): JSONObject {
        val defaults = StylePresets.getDefaults("liquidglass").toConfigState().copy(
            themeMode = ui.getThemeMode(),
            language = ui.getLanguage(),
            enableMiuix = false,
            enableNeumorphism = false
        )
        val seed = buildUiConfigJson(defaults, JSONObject(), ui.shouldUseDarkTheme())
        source.optJSONObject("theme")?.let { seed.put("theme", JSONObject(it.toString())) }
        source.optJSONObject("theme_dark")?.let { seed.put("theme_dark", JSONObject(it.toString())) }
        seed.optJSONObject("experimental")?.let { exp ->
            source.optJSONObject("experimental")?.let { src ->
                if (src.has("enableGlassEffect")) {
                    exp.put("enableGlassEffect", src.optBoolean("enableGlassEffect", true))
                }
                if (src.has("translucentAlpha")) {
                    exp.put("translucentAlpha", src.optDouble("translucentAlpha", 0.5))
                }
                if (src.has("enableRipple")) {
                    exp.put("enableRipple", src.optBoolean("enableRipple", true))
                }
            }
        }
        seed.optJSONObject("font")?.let { font ->
            source.optJSONObject("font")?.let { src ->
                if (src.has("fontFamily")) {
                    font.put("fontFamily", src.optString("fontFamily", "sans-serif"))
                }
                if (src.has("enableBold")) {
                    font.put("enableBold", src.optBoolean("enableBold", true))
                }
            }
        }
        seed.put("liquidGlassPresetVersion", LIQUIDGLASS_PRESET_VERSION)
        return seed
    }

    /**
     * 槽位里的配色是否仍是「默认风格」的出厂预设（说明用户没动过颜色）。
     *
     * 只用于 miuix 迁移：老版本把 miuix 的调色板写死成出厂值，若用户后来在
     * 默认风格里调过色，需要凭这个判断把那份自定义调色板找回来；若用户在
     * miuix 里自己改过色（与出厂不同），则保留 miuix 槽，不能被覆盖。
     */
    private fun isFactoryPalette(config: JSONObject): Boolean {
        val factory = buildUiConfigJson(
            StylePresets.getDefaults("default").toConfigState(),
            JSONObject(),
            false
        )
        val theme = config.optJSONObject("theme") ?: return false
        val themeDark = config.optJSONObject("theme_dark") ?: return false
        return theme.toString() == factory.optJSONObject("theme")?.toString() &&
            themeDark.toString() == factory.optJSONObject("theme_dark")?.toString()
    }

    fun getCurrentStyleName(): String = _currentStyle

    fun getCustomizedStyles(): Set<String> = styleCustomizations.keys.toSet()

    fun hasCustomization(styleName: String): Boolean = styleCustomizations.containsKey(styleName)

    /**
     * 切换风格系统。
     *
     * 配色、形状、字体等按风格各自保存；**渐变是全局设置**，只跟浅色 / 深色模式
     * 有关，切风格时由 [UIConfig.carryGlobalSections] 整体带过去，不会被新风格的
     * 预设覆盖。这样从默认风格切到新拟态、再切深色，渐变的深色槽仍然是深色值。
     *
     * 切出时先把 [currentConfig] 整份写回旧风格自己的槽位，避免界面里还没点
     * 「保存」的编辑丢失；切入后从该风格自己的配置重新读状态，不用内存缓存返回。
     * 缓存仍保留（切出时写入），供 [hasCustomization] 之类的判断使用。
     */
    fun switchStyle(currentConfig: ConfigState, newStyleName: String): ConfigState {
        val ui = UIConfig.getInstance()
        val dark = ui.shouldUseDarkTheme()

        if (newStyleName == _currentStyle) {
            // 同一个风格：把当前编辑落盘即可，别让「点当前风格卡片」丢改动。
            ui.applyJson(buildUiConfigJson(currentConfig, ui.getConfig(), dark))
            styleCustomizations[_currentStyle] = currentConfig
            return currentConfig
        }

        // 1) 切出：把当前风格（含未保存的编辑）整份写回它自己的槽位。
        ui.applyJson(buildUiConfigJson(currentConfig, ui.getConfig(), dark))
        styleCustomizations[_currentStyle] = currentConfig

        // 2) 目标风格以前有没有存过 —— 必须在 setCurrentStyle 之前问
        //    （它会载入目标风格那份配置）。
        val hadPersisted = ui.hasStyleConfig(newStyleName)
        _currentStyle = newStyleName
        ui.setCurrentStyle(newStyleName)

        // 3) 首次进入：用该风格自己的预设铺底。语言 / 深浅模式是全局设置，
        //    不能被预设里的 "system" 覆盖。
        if (!hadPersisted) {
            val seed = when (newStyleName) {
                "miuix" -> {
                    // miuix 只换形态：把切出前这套 App 主题（配色 / 玻璃 / 字体）
                    // 原样带进新槽位，避免切过去后卡片、下拉框突然变纯白。
                    val palette = buildUiConfigJson(currentConfig, JSONObject(), dark)
                    miuixSeed(palette, ui)
                }
                "liquidglass" -> {
                    // 液态玻璃同样只换形态：调色板、玻璃、字体、渐变从当前配置带入。
                    val palette = buildUiConfigJson(currentConfig, JSONObject(), dark)
                    liquidGlassSeed(palette, ui)
                }
                else -> {
                    val defaults = StylePresets.getDefaults(newStyleName).toConfigState().copy(
                        themeMode = ui.getThemeMode(),
                        language = ui.getLanguage(),
                        enableMiuix = newStyleName == "miuix",
                        enableNeumorphism = newStyleName == "neumorphism"
                    )
                    buildUiConfigJson(
                        defaults,
                        JSONObject(),
                        ui.shouldUseDarkTheme()
                    )
                }
            }
            ui.seedStyleConfig(newStyleName, seed)
        }

        val loaded = loadConfigFromUIConfig().copy(
            themeMode = ui.getThemeMode(),
            language = ui.getLanguage()
        )
        styleCustomizations[newStyleName] = loaded
        return loaded
    }

    fun saveCustomization(styleName: String, config: ConfigState) {
        styleCustomizations[styleName] = config
    }

    fun clearCache() {
        styleCustomizations.clear()
    }

    /**
     * 把某个风格重置为它**自己的**预设（全局的语言 / 深浅模式 / 渐变保持不变）。
     *
     * 重置只铺该风格的配色与形状；渐变属于全局设置，由 [UIConfig.seedStyleConfig]
     * 从当前配置原样带入，不会被预设里的单模式渐变覆盖。
     */
    fun resetStyle(styleName: String): ConfigState {
        styleCustomizations.remove(styleName)
        _currentStyle = styleName
        val ui = UIConfig.getInstance()
        val seed = when (styleName) {
            "miuix" -> {
                // miuix 的「重置」只重铺形态；配色 / 玻璃等沿用当前 App 主题，
                // 与切换时的行为一致（重置配置流程本身已先回到出厂色）。
                val active = ui.getConfig()
                miuixSeed(active, ui)
            }
            "liquidglass" -> {
                // 液态玻璃同理：只重置形状 / 字号，调色板保持当前配置。
                val active = ui.getConfig()
                liquidGlassSeed(active, ui)
            }
            else -> {
                val defaults = StylePresets.getDefaults(styleName).toConfigState().copy(
                    themeMode = ui.getThemeMode(),
                    language = ui.getLanguage(),
                    enableMiuix = styleName == "miuix",
                    enableNeumorphism = styleName == "neumorphism"
                )
                buildUiConfigJson(
                    defaults,
                    JSONObject(),
                    ui.shouldUseDarkTheme()
                )
            }
        }
        ui.seedStyleConfig(styleName, seed)
        return loadConfigFromUIConfig().copy(
            themeMode = ui.getThemeMode(),
            language = ui.getLanguage()
        )
    }

    fun getCurrentDefaults(): ConfigState {
        return StylePresets.getDefaults(_currentStyle).toConfigState()
    }
}
