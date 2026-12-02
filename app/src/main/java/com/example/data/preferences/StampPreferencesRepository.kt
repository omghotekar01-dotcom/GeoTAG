package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CoordFormat
import com.example.model.MapTileStyle
import com.example.model.StampConfig
import com.example.model.StampPosition
import com.example.model.StampStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.stampDataStore: DataStore<Preferences> by preferencesDataStore(name = "stamp_prefs")

class StampPreferencesRepository(private val context: Context) {

    private object Keys {
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val SHOW_MINI_MAP = booleanPreferencesKey("show_mini_map")
        val SHOW_ADDRESS = booleanPreferencesKey("show_address")
        val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
        val SHOW_ALTITUDE_ACCURACY = booleanPreferencesKey("show_altitude_accuracy")
        val SHOW_TIMESTAMP = booleanPreferencesKey("show_timestamp")
        val SHOW_COMPASS = booleanPreferencesKey("show_compass")
        val GROUP_TAG = stringPreferencesKey("group_tag")
        val STAMP_STYLE = stringPreferencesKey("stamp_style")
        val MAP_TILE_STYLE = stringPreferencesKey("map_tile_style")
        val COORD_FORMAT = stringPreferencesKey("coord_format")
        val STAMP_POSITION = stringPreferencesKey("stamp_position")
        val SHOW_BRAND_LOGO = booleanPreferencesKey("show_brand_logo")
        val STAMP_ALPHA = floatPreferencesKey("stamp_alpha")
        val CUSTOM_NOTE = stringPreferencesKey("custom_note")
    }

    val stampConfigFlow: Flow<StampConfig> = context.stampDataStore.data.map { prefs ->
        readConfigFromPrefs(prefs)
    }

    private fun readConfigFromPrefs(prefs: Preferences): StampConfig {
        val stampStyle = prefs[Keys.STAMP_STYLE]
            ?.let { runCatching { StampStyle.valueOf(it) }.getOrNull() }
            ?: StampStyle.CLASSIC_CARD
        val mapTileStyle = prefs[Keys.MAP_TILE_STYLE]
            ?.let { runCatching { MapTileStyle.valueOf(it) }.getOrNull() }
            ?: MapTileStyle.RADAR_DARK
        val coordFormat = prefs[Keys.COORD_FORMAT]
            ?.let { runCatching { CoordFormat.valueOf(it) }.getOrNull() }
            ?: CoordFormat.DECIMAL
        val stampPosition = prefs[Keys.STAMP_POSITION]
            ?.let { runCatching { StampPosition.valueOf(it) }.getOrNull() }
            ?: StampPosition.BOTTOM

        return StampConfig(
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
            showMiniMap = prefs[Keys.SHOW_MINI_MAP] ?: true,
            showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
            showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
            showAltitudeAccuracy = prefs[Keys.SHOW_ALTITUDE_ACCURACY] ?: true,
            showTimestamp = prefs[Keys.SHOW_TIMESTAMP] ?: true,
            showCompass = prefs[Keys.SHOW_COMPASS] ?: true,
            groupTag = prefs[Keys.GROUP_TAG] ?: "",
            stampStyle = stampStyle,
            mapTileStyle = mapTileStyle,
            coordFormat = coordFormat,
            stampPosition = stampPosition,
            showBrandLogo = prefs[Keys.SHOW_BRAND_LOGO] ?: true,
            stampAlpha = (prefs[Keys.STAMP_ALPHA] ?: 0.82f).coerceIn(0.45f, 0.96f),
            customNote = prefs[Keys.CUSTOM_NOTE] ?: ""
        )
    }

    suspend fun updateOverlayEnabled(enabled: Boolean) {
        context.stampDataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun updateConfig(transform: (StampConfig) -> StampConfig) {
        context.stampDataStore.edit { prefs ->
            val current = readConfigFromPrefs(prefs)
            val updated = transform(current)
            prefs[Keys.OVERLAY_ENABLED] = updated.overlayEnabled
            prefs[Keys.SHOW_MINI_MAP] = updated.showMiniMap
            prefs[Keys.SHOW_ADDRESS] = updated.showAddress
            prefs[Keys.SHOW_COORDINATES] = updated.showCoordinates
            prefs[Keys.SHOW_ALTITUDE_ACCURACY] = updated.showAltitudeAccuracy
            prefs[Keys.SHOW_TIMESTAMP] = updated.showTimestamp
            prefs[Keys.SHOW_COMPASS] = updated.showCompass
            prefs[Keys.GROUP_TAG] = updated.groupTag
            prefs[Keys.STAMP_STYLE] = updated.stampStyle.name
            prefs[Keys.MAP_TILE_STYLE] = updated.mapTileStyle.name
            prefs[Keys.COORD_FORMAT] = updated.coordFormat.name
            prefs[Keys.STAMP_POSITION] = updated.stampPosition.name
            prefs[Keys.SHOW_BRAND_LOGO] = updated.showBrandLogo
            prefs[Keys.STAMP_ALPHA] = updated.stampAlpha
            prefs[Keys.CUSTOM_NOTE] = updated.customNote
        }
    }
}
