package com.dilson.remoteir.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dilson.remoteir.core.display.RefreshRateMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dil_settings")

/** Modo de tema. */
enum class ThemeMode { DARK, LIGHT, SYSTEM }

/** Preferencias generales de la aplicación. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val hapticsEnabled: Boolean = true,
    val hapticStrength: Int = 40,
    val gridEnabled: Boolean = false,
    val gridSizeDp: Int = 8,
    val snapToGrid: Boolean = true,
    val keepScreenOn: Boolean = false,
    val fullscreen: Boolean = false,
    val activeProfileId: String? = null,
    val lastPageIndex: Int = 0,
    val accentColor: Long = 0xFF00E5D4,
    val backgroundColor: Long = 0xFF0C0F14,
    val surfaceColor: Long = 0xFF171B22,
    val buttonColor: Long = 0xFF282D35,
    val borderColor: Long = 0xFF383E48,
    val favoriteIcons: Set<String> = emptySet(),
    val recentIcons: List<String> = emptyList(),
    val refreshRateMode: RefreshRateMode = RefreshRateMode.AUTO,
    val performanceMonitor: Boolean = false,
    /** Versión del diseño por defecto ya aplicada al perfil del propietario. */
    val designVersion: Int = 0,
    /** Notificación fija con los controles multimedia del mando. */
    val mediaNotification: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val HAPTIC_STRENGTH = intPreferencesKey("haptic_strength")
        val GRID = booleanPreferencesKey("grid_enabled")
        val GRID_SIZE = intPreferencesKey("grid_size_dp")
        val SNAP = booleanPreferencesKey("snap_to_grid")
        val KEEP_ON = booleanPreferencesKey("keep_screen_on")
        val FULLSCREEN = booleanPreferencesKey("fullscreen")
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile_id")
        val LAST_PAGE = intPreferencesKey("last_page_index")
        val ACCENT = longPreferencesKey("accent_color")
        val BACKGROUND = longPreferencesKey("background_color")
        val SURFACE = longPreferencesKey("surface_color")
        val BUTTON = longPreferencesKey("button_color")
        val BORDER = longPreferencesKey("border_color")
        val FAVORITE_ICONS = stringSetPreferencesKey("favorite_icons")
        val RECENT_ICONS = stringPreferencesKey("recent_icons")
        val REFRESH_MODE = stringPreferencesKey("refresh_rate_mode")
        val PERF_MONITOR = booleanPreferencesKey("performance_monitor")
        val DESIGN_VERSION = intPreferencesKey("design_version")
        val MEDIA_NOTIFICATION = booleanPreferencesKey("media_notification")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            hapticStrength = prefs[Keys.HAPTIC_STRENGTH] ?: 40,
            gridEnabled = prefs[Keys.GRID] ?: true,
            gridSizeDp = prefs[Keys.GRID_SIZE] ?: 8,
            snapToGrid = prefs[Keys.SNAP] ?: true,
            keepScreenOn = prefs[Keys.KEEP_ON] ?: false,
            fullscreen = prefs[Keys.FULLSCREEN] ?: false,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE]?.takeIf { it.isNotBlank() },
            lastPageIndex = prefs[Keys.LAST_PAGE] ?: 0,
            accentColor = prefs[Keys.ACCENT] ?: 0xFF00E5D4,
            backgroundColor = prefs[Keys.BACKGROUND] ?: 0xFF0C0F14,
            surfaceColor = prefs[Keys.SURFACE] ?: 0xFF171B22,
            buttonColor = prefs[Keys.BUTTON] ?: 0xFF282D35,
            borderColor = prefs[Keys.BORDER] ?: 0xFF383E48,
            favoriteIcons = prefs[Keys.FAVORITE_ICONS] ?: emptySet(),
            recentIcons = prefs[Keys.RECENT_ICONS]
                ?.split('|')
                ?.filter { it.isNotBlank() }
                .orEmpty(),
            refreshRateMode = RefreshRateMode.fromId(prefs[Keys.REFRESH_MODE]),
            performanceMonitor = prefs[Keys.PERF_MONITOR] ?: false,
            designVersion = prefs[Keys.DESIGN_VERSION] ?: 0,
            mediaNotification = prefs[Keys.MEDIA_NOTIFICATION] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME] = mode.name }
    suspend fun setHaptics(enabled: Boolean) = edit { it[Keys.HAPTICS] = enabled }
    suspend fun setHapticStrength(strength: Int) = edit { it[Keys.HAPTIC_STRENGTH] = strength }
    suspend fun setGridEnabled(enabled: Boolean) = edit { it[Keys.GRID] = enabled }
    suspend fun setGridSize(dp: Int) = edit { it[Keys.GRID_SIZE] = dp }
    suspend fun setSnapToGrid(enabled: Boolean) = edit { it[Keys.SNAP] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = edit { it[Keys.KEEP_ON] = enabled }
    suspend fun setFullscreen(enabled: Boolean) = edit { it[Keys.FULLSCREEN] = enabled }
    suspend fun setActiveProfile(id: String) = edit { it[Keys.ACTIVE_PROFILE] = id }
    suspend fun setLastPage(index: Int) = edit { it[Keys.LAST_PAGE] = index }

    suspend fun setRefreshRateMode(mode: RefreshRateMode) = edit { it[Keys.REFRESH_MODE] = mode.id }

    suspend fun setPerformanceMonitor(enabled: Boolean) = edit { it[Keys.PERF_MONITOR] = enabled }

    suspend fun setDesignVersion(version: Int) = edit { it[Keys.DESIGN_VERSION] = version }

    suspend fun setMediaNotification(enabled: Boolean) = edit { it[Keys.MEDIA_NOTIFICATION] = enabled }

    suspend fun setThemeColors(
        accent: Long,
        background: Long,
        surface: Long,
        button: Long,
        border: Long
    ) = edit {
        it[Keys.ACCENT] = accent
        it[Keys.BACKGROUND] = background
        it[Keys.SURFACE] = surface
        it[Keys.BUTTON] = button
        it[Keys.BORDER] = border
    }

    suspend fun toggleFavoriteIcon(name: String) = edit { prefs ->
        val current = prefs[Keys.FAVORITE_ICONS].orEmpty()
        prefs[Keys.FAVORITE_ICONS] = if (name in current) current - name else current + name
    }

    suspend fun addRecentIcon(name: String) = edit { prefs ->
        val current = prefs[Keys.RECENT_ICONS]
            ?.split('|')
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val updated = (listOf(name) + current.filter { it != name }).take(40)
        prefs[Keys.RECENT_ICONS] = updated.joinToString("|")
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
