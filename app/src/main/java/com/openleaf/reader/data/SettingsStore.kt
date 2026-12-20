package com.openleaf.reader.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.openleaf.reader.reader.AutoFlipLength
import com.openleaf.reader.reader.ClickFlip
import com.openleaf.reader.reader.ImageScale
import com.openleaf.reader.reader.ReaderBackground
import com.openleaf.reader.reader.ReaderConfig
import com.openleaf.reader.reader.ScrollMode
import com.openleaf.reader.reader.TrimAlgorithm
import com.openleaf.reader.reader.ZoomAnchor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** 应用级设置（对应旧包 app_config_item_*）。 */
data class AppSettings(
    val darkMode: Int = 0,           // 0 跟随系统 1 常亮 2 常暗
    val themeAccent: Int = 0,
    val haptic: Boolean = true,
    val skipDetail: Boolean = false,
    val toolbarOnOpen: Boolean = false,
    val maxCacheGb: Int = 2,
)

class SettingsStore(private val context: Context) {

    val appSettings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            darkMode = p[K_DARK] ?: 0,
            themeAccent = p[K_ACCENT] ?: 0,
            haptic = p[K_HAPTIC] ?: true,
            skipDetail = p[K_SKIP_DETAIL] ?: false,
            toolbarOnOpen = p[K_TOOLBAR_ON_OPEN] ?: false,
            maxCacheGb = p[K_MAX_CACHE] ?: 2,
        )
    }

    suspend fun setAppSettings(s: AppSettings) = context.dataStore.edit { p ->
        p[K_DARK] = s.darkMode
        p[K_ACCENT] = s.themeAccent
        p[K_HAPTIC] = s.haptic
        p[K_SKIP_DETAIL] = s.skipDetail
        p[K_TOOLBAR_ON_OPEN] = s.toolbarOnOpen
        p[K_MAX_CACHE] = s.maxCacheGb
    }

    /**
     * 阅读配置。comicId == null 表示全局默认；否则是该漫画的覆盖配置
     * （旧包用 mh_view_config 表按漫画挂配置，这里用扁平 key 实现同一效果）。
     */
    fun readerConfig(comicId: Long?): Flow<ReaderConfig> =
        context.dataStore.data.map { readConfig(it, comicId) }

    suspend fun setReaderConfig(comicId: Long?, c: ReaderConfig) = context.dataStore.edit { p ->
        val s = suffix(comicId)
        p[key("scroll", s)] = c.scrollMode.ordinal
        p[key("fling", s)] = c.flingPower
        p[key("cross", s)] = c.crossAxisResistance
        p[key("flip_anim", s)] = c.flipAnimation
        p[key("flip_ms", s)] = c.flipAnimationMs
        p[key("volume", s)] = c.volumeKeysFlip
        p[key("wheel", s)] = c.mouseWheelFlip
        p[key("auto_flip", s)] = c.autoFlipLength.ordinal
        p[key("click", s)] = c.clickFlip.ordinal
        p[key("click_swap", s)] = c.clickFlipSwapVertical
        p[key("click_show", s)] = c.showClickRegionsOnOpen
        p[key("double_zoom", s)] = c.doubleTapZoom
        p[key("long_zoom", s)] = c.longPressZoom
        p[key("zoom_factor", s)] = c.zoomFactor
        p[key("zoom_anchor", s)] = c.zoomAnchor.ordinal
        p[key("split_wide", s)] = c.splitWideImages
        p[key("split_count", s)] = c.splitCount
        p[key("trim", s)] = c.trimWhiteEdges
        p[key("trim_algo", s)] = c.trimAlgorithm.ordinal
        p[key("trim_blur", s)] = c.trimBlur
        p[key("trim_sides", s)] = c.trimIgnoreSides
        p[key("trim_protect", s)] = c.trimProtect
        p[key("prefetch_up", s)] = c.prefetchUpFactor
        p[key("prefetch_down", s)] = c.prefetchDownFactor
        p[key("original", s)] = c.showOriginalImage
        p[key("color32", s)] = c.decode32BitColor
        p[key("scale_mode", s)] = c.imageScaleMode.ordinal
        p[key("margin", s)] = c.sideMarginDp
        p[key("bg", s)] = c.readerBackground.ordinal
        p[key("orientation", s)] = c.screenOrientation
        p[key("keep_on", s)] = c.keepScreenOn
        p[key("page_no", s)] = c.showPageNumber
        p[key("nested", s)] = c.loadNestedImages
        p[key("pdf_q", s)] = c.pdfQuality
        p[key("haptic", s)] = c.hapticFeedback
    }

    private fun readConfig(p: Preferences, comicId: Long?): ReaderConfig {
        val s = suffix(comicId)
        val d = ReaderConfig()
        return d.copy(
            scrollMode = ScrollMode.entries[p[key("scroll", s)] ?: d.scrollMode.ordinal],
            flingPower = p[key("fling", s)] ?: d.flingPower,
            crossAxisResistance = p[key("cross", s)] ?: d.crossAxisResistance,
            flipAnimation = p[key("flip_anim", s)] ?: d.flipAnimation,
            flipAnimationMs = p[key("flip_ms", s)] ?: d.flipAnimationMs,
            volumeKeysFlip = p[key("volume", s)] ?: d.volumeKeysFlip,
            mouseWheelFlip = p[key("wheel", s)] ?: d.mouseWheelFlip,
            autoFlipLength = AutoFlipLength.entries[p[key("auto_flip", s)] ?: d.autoFlipLength.ordinal],
            clickFlip = ClickFlip.entries[p[key("click", s)] ?: d.clickFlip.ordinal],
            clickFlipSwapVertical = p[key("click_swap", s)] ?: d.clickFlipSwapVertical,
            showClickRegionsOnOpen = p[key("click_show", s)] ?: d.showClickRegionsOnOpen,
            doubleTapZoom = p[key("double_zoom", s)] ?: d.doubleTapZoom,
            longPressZoom = p[key("long_zoom", s)] ?: d.longPressZoom,
            zoomFactor = p[key("zoom_factor", s)] ?: d.zoomFactor,
            zoomAnchor = ZoomAnchor.entries[p[key("zoom_anchor", s)] ?: d.zoomAnchor.ordinal],
            splitWideImages = p[key("split_wide", s)] ?: d.splitWideImages,
            splitCount = p[key("split_count", s)] ?: d.splitCount,
            trimWhiteEdges = p[key("trim", s)] ?: d.trimWhiteEdges,
            trimAlgorithm = TrimAlgorithm.entries[p[key("trim_algo", s)] ?: d.trimAlgorithm.ordinal],
            trimBlur = p[key("trim_blur", s)] ?: d.trimBlur,
            trimIgnoreSides = p[key("trim_sides", s)] ?: d.trimIgnoreSides,
            trimProtect = p[key("trim_protect", s)] ?: d.trimProtect,
            prefetchUpFactor = p[key("prefetch_up", s)] ?: d.prefetchUpFactor,
            prefetchDownFactor = p[key("prefetch_down", s)] ?: d.prefetchDownFactor,
            showOriginalImage = p[key("original", s)] ?: d.showOriginalImage,
            decode32BitColor = p[key("color32", s)] ?: d.decode32BitColor,
            imageScaleMode = ImageScale.entries[p[key("scale_mode", s)] ?: d.imageScaleMode.ordinal],
            sideMarginDp = p[key("margin", s)] ?: d.sideMarginDp,
            readerBackground = ReaderBackground.entries[p[key("bg", s)] ?: d.readerBackground.ordinal],
            screenOrientation = p[key("orientation", s)] ?: d.screenOrientation,
            keepScreenOn = p[key("keep_on", s)] ?: d.keepScreenOn,
            showPageNumber = p[key("page_no", s)] ?: d.showPageNumber,
            loadNestedImages = p[key("nested", s)] ?: d.loadNestedImages,
            pdfQuality = p[key("pdf_q", s)] ?: d.pdfQuality,
            hapticFeedback = p[key("haptic", s)] ?: d.hapticFeedback,
        )
    }

    private fun suffix(id: Long?) = if (id == null) "" else "_$id"

    private fun <T> key(name: String, suffix: String): Preferences.Key<T> {
        val n = "rc_$name$suffix"
        // 类型按"基础名"判定：带 per-comic 后缀时名字会变，用全名查会取错类型
        return when {
            name in FLOAT_KEYS -> floatPreferencesKey(n)
            name in INT_KEYS -> intPreferencesKey(n)
            else -> booleanPreferencesKey(n)
        } as Preferences.Key<T>
    }

    private companion object {
        val K_DARK = intPreferencesKey("app_dark_mode")
        val K_ACCENT = intPreferencesKey("app_theme_accent")
        val K_HAPTIC = booleanPreferencesKey("app_haptic")
        val K_SKIP_DETAIL = booleanPreferencesKey("app_skip_detail")
        val K_TOOLBAR_ON_OPEN = booleanPreferencesKey("app_toolbar_on_open")
        val K_MAX_CACHE = intPreferencesKey("app_max_cache_gb")

        val FLOAT_KEYS = setOf(
            "rc_fling", "rc_cross", "rc_zoom_factor", "rc_trim_blur",
            "rc_prefetch_up", "rc_prefetch_down", "rc_pdf_q",
        )
        val INT_KEYS = setOf(
            "rc_scroll", "rc_flip_ms", "rc_auto_flip", "rc_click", "rc_zoom_anchor",
            "rc_split_count", "rc_trim_algo", "rc_scale_mode", "rc_margin", "rc_bg",
            "rc_orientation",
        )
    }
}
