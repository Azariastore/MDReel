package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.DurationFilter
import com.example.data.model.DurationPreset
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "monoreel_settings")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val DURATION_ENABLED = booleanPreferencesKey("duration_enabled")
        val DURATION_PRESET = stringPreferencesKey("duration_preset")
        val DURATION_MIN_SEC = intPreferencesKey("duration_min_sec")
        val DURATION_MAX_SEC = intPreferencesKey("duration_max_sec")
        val DURATION_HAS_MAX = booleanPreferencesKey("duration_has_max")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val DEFAULT_LOOP = booleanPreferencesKey("default_loop")
        val DEFAULT_MUTED = booleanPreferencesKey("default_muted")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val ALL_FILES_PROMPT_SHOWN = booleanPreferencesKey("all_files_prompt_shown")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
    }

    val allFilesPromptShownFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ALL_FILES_PROMPT_SHOWN] ?: false
    }

    val skippedUpdateVersionFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.SKIPPED_UPDATE_VERSION]?.takeIf { it.isNotBlank() }
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.DARK
        val sort = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
            ?: SortOrder.NEWEST
        val preset = prefs[Keys.DURATION_PRESET]?.let { runCatching { DurationPreset.valueOf(it) }.getOrNull() }
            ?: DurationPreset.ALL
        val hasMax = prefs[Keys.DURATION_HAS_MAX] ?: (preset != DurationPreset.OVER_THREE_MIN)
        val minSec = prefs[Keys.DURATION_MIN_SEC] ?: 0
        val maxSec = if (hasMax) (prefs[Keys.DURATION_MAX_SEC] ?: 60) else null

        AppSettings(
            themeMode = theme,
            durationFilter = DurationFilter(
                enabled = prefs[Keys.DURATION_ENABLED] ?: false,
                preset = preset,
                minSeconds = minSec,
                maxSeconds = maxSec
            ),
            sortOrder = sort,
            autoScroll = prefs[Keys.AUTO_SCROLL] ?: false,
            defaultLoop = prefs[Keys.DEFAULT_LOOP] ?: true,
            defaultMuted = prefs[Keys.DEFAULT_MUTED] ?: false,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setDurationFilter(filter: DurationFilter) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DURATION_ENABLED] = filter.enabled && filter.preset != DurationPreset.ALL
            prefs[Keys.DURATION_PRESET] = filter.preset.name
            prefs[Keys.DURATION_MIN_SEC] = filter.minSeconds.coerceAtLeast(0)
            if (filter.maxSeconds != null) {
                prefs[Keys.DURATION_HAS_MAX] = true
                prefs[Keys.DURATION_MAX_SEC] = filter.maxSeconds.coerceAtLeast(filter.minSeconds)
            } else {
                prefs[Keys.DURATION_HAS_MAX] = false
            }
        }
    }

    suspend fun setAutoScroll(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SCROLL] = enabled }
    }

    suspend fun setDefaultLoop(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_LOOP] = enabled }
    }

    suspend fun setDefaultMuted(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_MUTED] = enabled }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setAllFilesPromptShown(shown: Boolean) {
        context.dataStore.edit { it[Keys.ALL_FILES_PROMPT_SHOWN] = shown }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setSkippedUpdateVersion(version: String?) {
        context.dataStore.edit { prefs ->
            if (version.isNullOrBlank()) {
                prefs.remove(Keys.SKIPPED_UPDATE_VERSION)
            } else {
                prefs[Keys.SKIPPED_UPDATE_VERSION] = version
            }
        }
    }
}
