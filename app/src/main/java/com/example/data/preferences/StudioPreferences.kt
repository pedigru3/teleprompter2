package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focoscript_studio_prefs"
)

enum class OrientationMode(val label: String) {
    PORTRAIT("Vertical"),
    LANDSCAPE("Horizontal"),
    AUTO("Auto")
}

enum class AntiBandingMode(val label: String) {
    AUTO("Auto"),
    HZ_60("60 Hz"),
    HZ_50("50 Hz"),
    OFF("Desl.")
}

data class StudioSettings(
    val prompterSpeed: Float = 1.4f,          // 0.3x .. 5.0x
    val fontSizeSp: Float = 24f,              // 16sp .. 48sp
    val bgColorArgb: Long = 0xFF0A0C10L,      // Preset ARGB color
    val bgOpacity: Float = 0.72f,             // 0.0f .. 0.96f
    val textColorArgb: Long = 0xFFFFFFFFL,    // Preset ARGB text color
    val isMirror: Boolean = false,
    val showGuideLine: Boolean = true,
    val countdownSeconds: Int = 3,            // 0, 3, 5
    val autoScrollOnRecord: Boolean = true,
    val showGrid: Boolean = false,
    val preferredQuality: String = "FHD",     // "UHD", "FHD", "HD", "SD"
    val orientationMode: OrientationMode = OrientationMode.PORTRAIT,
    val antiBandingMode: AntiBandingMode = AntiBandingMode.HZ_60,
    val activeScriptId: Long = -1L,
    val prompterOffsetXFraction: Float = 0f,  // -0.4f .. 0.4f relative to container
    val prompterOffsetYFraction: Float = -0.18f, // default near top camera lens
    val prompterWidthFraction: Float = 0.88f, // 0.45f .. 0.96f
    val prompterHeightFraction: Float = 0.30f // 0.16f .. 0.72f
)

class StudioPreferences(private val context: Context) {

    private object Keys {
        val SPEED = floatPreferencesKey("prompter_speed")
        val FONT_SIZE = floatPreferencesKey("prompter_font_size")
        val BG_COLOR = longPreferencesKey("prompter_bg_color")
        val BG_OPACITY = floatPreferencesKey("prompter_bg_opacity")
        val TEXT_COLOR = longPreferencesKey("prompter_text_color")
        val IS_MIRROR = booleanPreferencesKey("prompter_is_mirror")
        val SHOW_GUIDE = booleanPreferencesKey("prompter_show_guide")
        val COUNTDOWN = intPreferencesKey("countdown_seconds")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll_on_record")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val ANTI_BANDING_MODE = stringPreferencesKey("anti_banding_mode")
        val ACTIVE_SCRIPT_ID = longPreferencesKey("active_script_id")
        val OFFSET_X = floatPreferencesKey("prompter_offset_x")
        val OFFSET_Y = floatPreferencesKey("prompter_offset_y")
        val WIDTH_FRAC = floatPreferencesKey("prompter_width_frac")
        val HEIGHT_FRAC = floatPreferencesKey("prompter_height_frac")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val orientName = prefs[Keys.ORIENTATION_MODE] ?: OrientationMode.PORTRAIT.name
        val orientMode = runCatching { OrientationMode.valueOf(orientName) }
            .getOrDefault(OrientationMode.PORTRAIT)
        val abName = prefs[Keys.ANTI_BANDING_MODE] ?: AntiBandingMode.HZ_60.name
        val abMode = runCatching { AntiBandingMode.valueOf(abName) }
            .getOrDefault(AntiBandingMode.HZ_60)

        StudioSettings(
            prompterSpeed = prefs[Keys.SPEED] ?: 1.4f,
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 24f,
            bgColorArgb = prefs[Keys.BG_COLOR] ?: 0xFF0A0C10L,
            bgOpacity = prefs[Keys.BG_OPACITY] ?: 0.72f,
            textColorArgb = prefs[Keys.TEXT_COLOR] ?: 0xFFFFFFFFL,
            isMirror = prefs[Keys.IS_MIRROR] ?: false,
            showGuideLine = prefs[Keys.SHOW_GUIDE] ?: true,
            countdownSeconds = prefs[Keys.COUNTDOWN] ?: 3,
            autoScrollOnRecord = prefs[Keys.AUTO_SCROLL] ?: true,
            showGrid = prefs[Keys.SHOW_GRID] ?: false,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "FHD",
            orientationMode = orientMode,
            antiBandingMode = abMode,
            activeScriptId = prefs[Keys.ACTIVE_SCRIPT_ID] ?: -1L,
            prompterOffsetXFraction = prefs[Keys.OFFSET_X] ?: 0f,
            prompterOffsetYFraction = prefs[Keys.OFFSET_Y] ?: -0.18f,
            prompterWidthFraction = prefs[Keys.WIDTH_FRAC] ?: 0.88f,
            prompterHeightFraction = prefs[Keys.HEIGHT_FRAC] ?: 0.30f
        )
    }

    suspend fun update(transform: (StudioSettings) -> StudioSettings) {
        context.studioDataStore.edit { prefs ->
            val current = StudioSettings(
                prompterSpeed = prefs[Keys.SPEED] ?: 1.4f,
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 24f,
                bgColorArgb = prefs[Keys.BG_COLOR] ?: 0xFF0A0C10L,
                bgOpacity = prefs[Keys.BG_OPACITY] ?: 0.72f,
                textColorArgb = prefs[Keys.TEXT_COLOR] ?: 0xFFFFFFFFL,
                isMirror = prefs[Keys.IS_MIRROR] ?: false,
                showGuideLine = prefs[Keys.SHOW_GUIDE] ?: true,
                countdownSeconds = prefs[Keys.COUNTDOWN] ?: 3,
                autoScrollOnRecord = prefs[Keys.AUTO_SCROLL] ?: true,
                showGrid = prefs[Keys.SHOW_GRID] ?: false,
                preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "FHD",
                orientationMode = runCatching {
                    OrientationMode.valueOf(prefs[Keys.ORIENTATION_MODE] ?: OrientationMode.PORTRAIT.name)
                }.getOrDefault(OrientationMode.PORTRAIT),
                antiBandingMode = runCatching {
                    AntiBandingMode.valueOf(prefs[Keys.ANTI_BANDING_MODE] ?: AntiBandingMode.HZ_60.name)
                }.getOrDefault(AntiBandingMode.HZ_60),
                activeScriptId = prefs[Keys.ACTIVE_SCRIPT_ID] ?: -1L,
                prompterOffsetXFraction = prefs[Keys.OFFSET_X] ?: 0f,
                prompterOffsetYFraction = prefs[Keys.OFFSET_Y] ?: -0.18f,
                prompterWidthFraction = prefs[Keys.WIDTH_FRAC] ?: 0.88f,
                prompterHeightFraction = prefs[Keys.HEIGHT_FRAC] ?: 0.30f
            )
            val updated = transform(current)
            prefs[Keys.SPEED] = updated.prompterSpeed.coerceIn(0.3f, 5.0f)
            prefs[Keys.FONT_SIZE] = updated.fontSizeSp.coerceIn(16f, 48f)
            prefs[Keys.BG_COLOR] = updated.bgColorArgb
            prefs[Keys.BG_OPACITY] = updated.bgOpacity.coerceIn(0f, 0.96f)
            prefs[Keys.TEXT_COLOR] = updated.textColorArgb
            prefs[Keys.IS_MIRROR] = updated.isMirror
            prefs[Keys.SHOW_GUIDE] = updated.showGuideLine
            prefs[Keys.COUNTDOWN] = updated.countdownSeconds
            prefs[Keys.AUTO_SCROLL] = updated.autoScrollOnRecord
            prefs[Keys.SHOW_GRID] = updated.showGrid
            prefs[Keys.PREFERRED_QUALITY] = updated.preferredQuality
            prefs[Keys.ORIENTATION_MODE] = updated.orientationMode.name
            prefs[Keys.ANTI_BANDING_MODE] = updated.antiBandingMode.name
            prefs[Keys.ACTIVE_SCRIPT_ID] = updated.activeScriptId
            prefs[Keys.OFFSET_X] = updated.prompterOffsetXFraction.coerceIn(-0.45f, 0.45f)
            prefs[Keys.OFFSET_Y] = updated.prompterOffsetYFraction.coerceIn(-0.42f, 0.42f)
            prefs[Keys.WIDTH_FRAC] = updated.prompterWidthFraction.coerceIn(0.45f, 0.96f)
            prefs[Keys.HEIGHT_FRAC] = updated.prompterHeightFraction.coerceIn(0.16f, 0.72f)
        }
    }
}
