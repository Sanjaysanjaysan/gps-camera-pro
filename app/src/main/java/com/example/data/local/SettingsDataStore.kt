package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.CameraLensPreference
import com.example.model.CameraMode
import com.example.model.DateFormatOption
import com.example.model.DistanceUnit
import com.example.model.FlashPreference
import com.example.model.PhotoResolutionPreset
import com.example.model.TimeFormatOption
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import com.example.model.WatermarkTemplate
import com.example.model.WatermarkTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gps_camera_pro_prefs"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEFAULT_CAMERA = stringPreferencesKey("default_camera")
        val PHOTO_RESOLUTION = stringPreferencesKey("photo_resolution")
        val FLASH_PREFERENCE = stringPreferencesKey("flash_preference")
        val ACTIVE_CAMERA_MODE = stringPreferencesKey("active_camera_mode")
        val ACTIVE_PROJECT_ID = longPreferencesKey("active_project_id")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val SAVE_ORIGINALS = booleanPreferencesKey("save_originals")
        val SAVE_STAMPED = booleanPreferencesKey("save_stamped")
        val DARK_THEME = booleanPreferencesKey("dark_theme")

        // Watermark configuration keys
        val WM_TEMPLATE = stringPreferencesKey("wm_template")
        val WM_POSITION = stringPreferencesKey("wm_position")
        val WM_FONT_SCALE = floatPreferencesKey("wm_font_scale")
        val WM_OPACITY = floatPreferencesKey("wm_opacity")
        val WM_BG_ALPHA = floatPreferencesKey("wm_bg_alpha")
        val WM_THEME = stringPreferencesKey("wm_theme")
        val WM_SHOW_MAP = booleanPreferencesKey("wm_show_map")
        val WM_SHOW_QR = booleanPreferencesKey("wm_show_qr")
        val WM_SHOW_MAPS_LINK = booleanPreferencesKey("wm_show_maps_link")
        val WM_SHOW_ACCURACY = booleanPreferencesKey("wm_show_accuracy")
        val WM_SHOW_ADDRESS = booleanPreferencesKey("wm_show_address")
        val WM_SHOW_DATETIME = booleanPreferencesKey("wm_show_datetime")
        val WM_CUSTOM_TITLE = stringPreferencesKey("wm_custom_title")
        val WM_COMPANY_NAME = stringPreferencesKey("wm_company_name")
        val WM_CUSTOM_LOGO_PATH = stringPreferencesKey("wm_custom_logo_path")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val projectId = prefs[Keys.ACTIVE_PROJECT_ID]?.takeIf { it > 0L }
        AppSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            defaultCamera = CameraLensPreference.fromName(prefs[Keys.DEFAULT_CAMERA]),
            photoResolution = PhotoResolutionPreset.fromName(prefs[Keys.PHOTO_RESOLUTION]),
            flashPreference = FlashPreference.fromName(prefs[Keys.FLASH_PREFERENCE]),
            activeCameraMode = CameraMode.fromName(prefs[Keys.ACTIVE_CAMERA_MODE]),
            activeProjectId = projectId,
            dateFormat = DateFormatOption.fromName(prefs[Keys.DATE_FORMAT]),
            timeFormat = TimeFormatOption.fromName(prefs[Keys.TIME_FORMAT]),
            distanceUnit = DistanceUnit.fromName(prefs[Keys.DISTANCE_UNIT]),
            saveOriginalPhotos = prefs[Keys.SAVE_ORIGINALS] ?: true,
            saveStampedPhotos = prefs[Keys.SAVE_STAMPED] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            watermarkConfig = WatermarkConfig(
                template = WatermarkTemplate.fromName(prefs[Keys.WM_TEMPLATE]),
                position = WatermarkPosition.fromName(prefs[Keys.WM_POSITION]),
                fontScale = (prefs[Keys.WM_FONT_SCALE] ?: 1.0f).coerceIn(0.75f, 1.4f),
                opacity = (prefs[Keys.WM_OPACITY] ?: 0.95f).coerceIn(0.35f, 1.0f),
                backgroundAlpha = (prefs[Keys.WM_BG_ALPHA] ?: 0.76f).coerceIn(0.15f, 0.95f),
                theme = WatermarkTheme.fromName(prefs[Keys.WM_THEME]),
                showMapCard = prefs[Keys.WM_SHOW_MAP] ?: true,
                showQrCode = prefs[Keys.WM_SHOW_QR] ?: false,
                showMapsLink = prefs[Keys.WM_SHOW_MAPS_LINK] ?: false,
                showAccuracy = prefs[Keys.WM_SHOW_ACCURACY] ?: true,
                showAddress = prefs[Keys.WM_SHOW_ADDRESS] ?: true,
                showDateTime = prefs[Keys.WM_SHOW_DATETIME] ?: true,
                customTitle = prefs[Keys.WM_CUSTOM_TITLE] ?: "GPS CAMERA PRO",
                companyName = prefs[Keys.WM_COMPANY_NAME] ?: "",
                customLogoPath = prefs[Keys.WM_CUSTOM_LOGO_PATH]?.takeIf { it.isNotBlank() }
            )
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDefaultCamera(lens: CameraLensPreference) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_CAMERA] = lens.name }
    }

    suspend fun setPhotoResolution(preset: PhotoResolutionPreset) {
        context.settingsDataStore.edit { it[Keys.PHOTO_RESOLUTION] = preset.name }
    }

    suspend fun setFlashPreference(flash: FlashPreference) {
        context.settingsDataStore.edit { it[Keys.FLASH_PREFERENCE] = flash.name }
    }

    suspend fun setActiveCameraMode(mode: CameraMode, applySuggestedTemplate: Boolean = false) {
        context.settingsDataStore.edit {
            it[Keys.ACTIVE_CAMERA_MODE] = mode.name
            if (applySuggestedTemplate) {
                it[Keys.WM_TEMPLATE] = mode.suggestedTemplate.name
            }
        }
    }

    suspend fun setActiveProjectId(projectId: Long?) {
        context.settingsDataStore.edit {
            if (projectId == null) it.remove(Keys.ACTIVE_PROJECT_ID)
            else it[Keys.ACTIVE_PROJECT_ID] = projectId
        }
    }

    suspend fun setDateFormat(format: DateFormatOption) {
        context.settingsDataStore.edit { it[Keys.DATE_FORMAT] = format.name }
    }

    suspend fun setTimeFormat(format: TimeFormatOption) {
        context.settingsDataStore.edit { it[Keys.TIME_FORMAT] = format.name }
    }

    suspend fun setDistanceUnit(unit: DistanceUnit) {
        context.settingsDataStore.edit { it[Keys.DISTANCE_UNIT] = unit.name }
    }

    suspend fun setSaveOriginalPhotos(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SAVE_ORIGINALS] = enabled }
    }

    suspend fun setSaveStampedPhotos(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SAVE_STAMPED] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun updateWatermarkConfig(transform: (WatermarkConfig) -> WatermarkConfig) {
        context.settingsDataStore.edit { prefs ->
            val current = WatermarkConfig(
                template = WatermarkTemplate.fromName(prefs[Keys.WM_TEMPLATE]),
                position = WatermarkPosition.fromName(prefs[Keys.WM_POSITION]),
                fontScale = prefs[Keys.WM_FONT_SCALE] ?: 1.0f,
                opacity = prefs[Keys.WM_OPACITY] ?: 0.95f,
                backgroundAlpha = prefs[Keys.WM_BG_ALPHA] ?: 0.76f,
                theme = WatermarkTheme.fromName(prefs[Keys.WM_THEME]),
                showMapCard = prefs[Keys.WM_SHOW_MAP] ?: true,
                showQrCode = prefs[Keys.WM_SHOW_QR] ?: false,
                showMapsLink = prefs[Keys.WM_SHOW_MAPS_LINK] ?: false,
                showAccuracy = prefs[Keys.WM_SHOW_ACCURACY] ?: true,
                showAddress = prefs[Keys.WM_SHOW_ADDRESS] ?: true,
                showDateTime = prefs[Keys.WM_SHOW_DATETIME] ?: true,
                customTitle = prefs[Keys.WM_CUSTOM_TITLE] ?: "GPS CAMERA PRO",
                companyName = prefs[Keys.WM_COMPANY_NAME] ?: "",
                customLogoPath = prefs[Keys.WM_CUSTOM_LOGO_PATH]?.takeIf { it.isNotBlank() }
            )
            val updated = transform(current)
            prefs[Keys.WM_TEMPLATE] = updated.template.name
            prefs[Keys.WM_POSITION] = updated.position.name
            prefs[Keys.WM_FONT_SCALE] = updated.fontScale.coerceIn(0.75f, 1.4f)
            prefs[Keys.WM_OPACITY] = updated.opacity.coerceIn(0.35f, 1.0f)
            prefs[Keys.WM_BG_ALPHA] = updated.backgroundAlpha.coerceIn(0.15f, 0.95f)
            prefs[Keys.WM_THEME] = updated.theme.name
            prefs[Keys.WM_SHOW_MAP] = updated.showMapCard
            prefs[Keys.WM_SHOW_QR] = updated.showQrCode
            prefs[Keys.WM_SHOW_MAPS_LINK] = updated.showMapsLink
            prefs[Keys.WM_SHOW_ACCURACY] = updated.showAccuracy
            prefs[Keys.WM_SHOW_ADDRESS] = updated.showAddress
            prefs[Keys.WM_SHOW_DATETIME] = updated.showDateTime
            prefs[Keys.WM_CUSTOM_TITLE] = updated.customTitle
            prefs[Keys.WM_COMPANY_NAME] = updated.companyName
            if (updated.customLogoPath.isNullOrBlank()) {
                prefs.remove(Keys.WM_CUSTOM_LOGO_PATH)
            } else {
                prefs[Keys.WM_CUSTOM_LOGO_PATH] = updated.customLogoPath
            }
        }
    }
}
