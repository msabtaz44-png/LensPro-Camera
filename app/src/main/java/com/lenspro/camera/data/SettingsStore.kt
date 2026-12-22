package com.lenspro.camera.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cameraDataStore by preferencesDataStore(name = "lenspro_preferences")

class SettingsStore(private val context: Context) {

    private object Keys {
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val JPEG_QUALITY = intPreferencesKey("jpeg_quality")
        val SAVE_RAW = booleanPreferencesKey("save_raw_dng")
        val GRID_MODE = stringPreferencesKey("grid_mode")
        val SHOW_HISTOGRAM = booleanPreferencesKey("show_histogram")
        val SHOW_LEVEL = booleanPreferencesKey("show_level")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        val SHUTTER_SOUND = booleanPreferencesKey("shutter_sound")
        val VOLUME_SHUTTER = booleanPreferencesKey("volume_shutter")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val VIDEO_FPS = intPreferencesKey("video_fps")
        val SAVE_GPS = booleanPreferencesKey("save_gps")
        val PREFER_MAX_RES = booleanPreferencesKey("prefer_max_res")
    }

    val preferencesFlow: Flow<UserCameraPreferences> = context.cameraDataStore.data.map { prefs ->
        UserCameraPreferences(
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { name ->
                runCatching { AspectRatioOption.valueOf(name) }.getOrNull()
            } ?: AspectRatioOption.RATIO_4_3,
            jpegQuality = prefs[Keys.JPEG_QUALITY] ?: 98,
            saveRawDng = prefs[Keys.SAVE_RAW] ?: false,
            gridMode = prefs[Keys.GRID_MODE]?.let { name ->
                runCatching { GridMode.valueOf(name) }.getOrNull()
            } ?: GridMode.RULE_OF_THIRDS,
            showHistogram = prefs[Keys.SHOW_HISTOGRAM] ?: true,
            showLevel = prefs[Keys.SHOW_LEVEL] ?: true,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            shutterSound = prefs[Keys.SHUTTER_SOUND] ?: true,
            volumeButtonShutter = prefs[Keys.VOLUME_SHUTTER] ?: true,
            videoQuality = prefs[Keys.VIDEO_QUALITY]?.let { name ->
                runCatching { VideoQualityOption.valueOf(name) }.getOrNull()
            } ?: VideoQualityOption.UHD_4K,
            videoFps = prefs[Keys.VIDEO_FPS] ?: 30,
            saveGpsLocation = prefs[Keys.SAVE_GPS] ?: false,
            preferMaxResolution = prefs[Keys.PREFER_MAX_RES] ?: true
        )
    }

    suspend fun update(transform: (UserCameraPreferences) -> UserCameraPreferences) {
        context.cameraDataStore.edit { prefs ->
            val current = UserCameraPreferences(
                aspectRatio = prefs[Keys.ASPECT_RATIO]?.let {
                    runCatching { AspectRatioOption.valueOf(it) }.getOrNull()
                } ?: AspectRatioOption.RATIO_4_3,
                jpegQuality = prefs[Keys.JPEG_QUALITY] ?: 98,
                saveRawDng = prefs[Keys.SAVE_RAW] ?: false,
                gridMode = prefs[Keys.GRID_MODE]?.let {
                    runCatching { GridMode.valueOf(it) }.getOrNull()
                } ?: GridMode.RULE_OF_THIRDS,
                showHistogram = prefs[Keys.SHOW_HISTOGRAM] ?: true,
                showLevel = prefs[Keys.SHOW_LEVEL] ?: true,
                mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
                shutterSound = prefs[Keys.SHUTTER_SOUND] ?: true,
                volumeButtonShutter = prefs[Keys.VOLUME_SHUTTER] ?: true,
                videoQuality = prefs[Keys.VIDEO_QUALITY]?.let {
                    runCatching { VideoQualityOption.valueOf(it) }.getOrNull()
                } ?: VideoQualityOption.UHD_4K,
                videoFps = prefs[Keys.VIDEO_FPS] ?: 30,
                saveGpsLocation = prefs[Keys.SAVE_GPS] ?: false,
                preferMaxResolution = prefs[Keys.PREFER_MAX_RES] ?: true
            )
            val next = transform(current)
            prefs[Keys.ASPECT_RATIO] = next.aspectRatio.name
            prefs[Keys.JPEG_QUALITY] = next.jpegQuality.coerceIn(75, 100)
            prefs[Keys.SAVE_RAW] = next.saveRawDng
            prefs[Keys.GRID_MODE] = next.gridMode.name
            prefs[Keys.SHOW_HISTOGRAM] = next.showHistogram
            prefs[Keys.SHOW_LEVEL] = next.showLevel
            prefs[Keys.MIRROR_FRONT] = next.mirrorFrontCamera
            prefs[Keys.SHUTTER_SOUND] = next.shutterSound
            prefs[Keys.VOLUME_SHUTTER] = next.volumeButtonShutter
            prefs[Keys.VIDEO_QUALITY] = next.videoQuality.name
            prefs[Keys.VIDEO_FPS] = next.videoFps
            prefs[Keys.SAVE_GPS] = next.saveGpsLocation
            prefs[Keys.PREFER_MAX_RES] = next.preferMaxResolution
        }
    }
}
