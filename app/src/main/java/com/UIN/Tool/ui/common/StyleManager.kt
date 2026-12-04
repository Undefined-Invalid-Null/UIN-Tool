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

    private val styleCustomizations = mutableMapOf<String, ConfigState>()
    private var _currentStyle by mutableStateOf("default")

    fun init() {
        _currentStyle = if (UIConfig.isInitialized()) UIConfig.getInstance().getCurrentStyle() else "default"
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
            val defaults = StylePresets.getDefaults(newStyleName).toConfigState().copy(
                themeMode = ui.getThemeMode(),
                language = ui.getLanguage()
            )
            ui.seedStyleConfig(
                newStyleName,
                buildUiConfigJson(
                    defaults,
                    JSONObject(),
                    ui.shouldUseDarkTheme()
                )
            )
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
        val defaults = StylePresets.getDefaults(styleName).toConfigState().copy(
            themeMode = ui.getThemeMode(),
            language = ui.getLanguage()
        )
        ui.seedStyleConfig(
            styleName,
            buildUiConfigJson(
                defaults,
                JSONObject(),
                ui.shouldUseDarkTheme()
            )
        )
        return loadConfigFromUIConfig().copy(
            themeMode = ui.getThemeMode(),
            language = ui.getLanguage()
        )
    }

    fun getCurrentDefaults(): ConfigState {
        return StylePresets.getDefaults(_currentStyle).toConfigState()
    }
}
