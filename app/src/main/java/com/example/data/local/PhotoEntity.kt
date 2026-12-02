package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "geotagged_photos")
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val filePath: String,
    val mediaStoreUri: String? = null,
    val fileName: String,
    val capturedAtMillis: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val azimuthDegrees: Float = 0f,
    val city: String = "",
    val stateRegion: String = "",
    val country: String = "",
    val fullAddress: String = "",
    val groupTag: String = "",
    val hasVisualOverlay: Boolean = true,
    val width: Int = 0,
    val height: Int = 0
) {
    val locationLabel: String
        get() = when {
            city.isNotBlank() && stateRegion.isNotBlank() -> "$city, $stateRegion"
            city.isNotBlank() -> city
            country.isNotBlank() -> country
            latitude != null && longitude != null -> "%.4f, %.4f".format(latitude, longitude)
            else -> "No GPS Data"
        }
}
