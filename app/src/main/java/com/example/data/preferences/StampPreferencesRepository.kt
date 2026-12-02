package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.StampConfig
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
    }

    val stampConfigFlow: Flow<StampConfig> = context.stampDataStore.data.map { prefs ->
        StampConfig(
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
            showMiniMap = prefs[Keys.SHOW_MINI_MAP] ?: true,
            showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
            showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
            showAltitudeAccuracy = prefs[Keys.SHOW_ALTITUDE_ACCURACY] ?: true,
            showTimestamp = prefs[Keys.SHOW_TIMESTAMP] ?: true,
            showCompass = prefs[Keys.SHOW_COMPASS] ?: true,
            groupTag = prefs[Keys.GROUP_TAG] ?: ""
        )
    }

    suspend fun updateOverlayEnabled(enabled: Boolean) {
        context.stampDataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun updateConfig(transform: (StampConfig) -> StampConfig) {
        context.stampDataStore.edit { prefs ->
            val current = StampConfig(
                overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
                showMiniMap = prefs[Keys.SHOW_MINI_MAP] ?: true,
                showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
                showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
                showAltitudeAccuracy = prefs[Keys.SHOW_ALTITUDE_ACCURACY] ?: true,
                showTimestamp = prefs[Keys.SHOW_TIMESTAMP] ?: true,
                showCompass = prefs[Keys.SHOW_COMPASS] ?: true,
                groupTag = prefs[Keys.GROUP_TAG] ?: ""
            )
            val updated = transform(current)
            prefs[Keys.OVERLAY_ENABLED] = updated.overlayEnabled
            prefs[Keys.SHOW_MINI_MAP] = updated.showMiniMap
            prefs[Keys.SHOW_ADDRESS] = updated.showAddress
            prefs[Keys.SHOW_COORDINATES] = updated.showCoordinates
            prefs[Keys.SHOW_ALTITUDE_ACCURACY] = updated.showAltitudeAccuracy
            prefs[Keys.SHOW_TIMESTAMP] = updated.showTimestamp
            prefs[Keys.SHOW_COMPASS] = updated.showCompass
            prefs[Keys.GROUP_TAG] = updated.groupTag
        }
    }
}
