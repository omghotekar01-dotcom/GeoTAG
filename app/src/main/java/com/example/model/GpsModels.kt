package com.example.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class StampStyle(val label: String) {
    CLASSIC_CARD("Classic Card"),
    MAP_AND_PIP("Map + Scene PiP"),
    FIELD_WATERMARK("Field Pro"),
    MINIMAL_BANNER("Minimal")
}

enum class MapTileStyle(val label: String) {
    RADAR_DARK("Radar Dark"),
    SATELLITE_GRID("Topo Grid"),
    LIGHT_CARTO("Light Map")
}

enum class CoordFormat(val label: String) {
    DECIMAL("Decimal"),
    DMS("DMS")
}

enum class StampPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top")
}

data class GpsTelemetry(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val azimuthDegrees: Float = 0f,
    val timestampMillis: Long = System.currentTimeMillis(),
    val city: String = "",
    val stateRegion: String = "",
    val country: String = "",
    val fullAddress: String = "",
    val isAcquiring: Boolean = true,
    val hasPermission: Boolean = false
) {
    val hasFix: Boolean
        get() = latitude != null && longitude != null

    val headlineLocation: String
        get() = buildString {
            if (city.isNotBlank()) append(city)
            if (stateRegion.isNotBlank()) {
                if (isNotEmpty()) append(", ")
                append(stateRegion)
            }
            if (country.isNotBlank() && isEmpty()) append(country)
            if (isEmpty()) {
                if (hasFix) append("GPS Coordinates Fixed")
                else append("Waiting for GPS Lock")
            }
        }

    fun formattedCoordinates(format: CoordFormat = CoordFormat.DECIMAL): String {
        val lat = latitude ?: return "--.-----°, --.-----°"
        val lon = longitude ?: return "--.-----°, --.-----°"
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return when (format) {
            CoordFormat.DECIMAL -> String.format(
                Locale.US,
                "%.5f° %s, %.5f° %s",
                abs(lat),
                latDir,
                abs(lon),
                lonDir
            )
            CoordFormat.DMS -> "${toDms(abs(lat), latDir)}, ${toDms(abs(lon), lonDir)}"
        }
    }

    private fun toDms(value: Double, dir: String): String {
        val deg = value.toInt()
        val minFloat = (value - deg) * 60.0
        val min = minFloat.toInt()
        val sec = (minFloat - min) * 60.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", deg, min, sec, dir)
    }

    fun compassCardinal(): String {
        val normalized = ((azimuthDegrees % 360f) + 360f) % 360f
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = (((normalized + 22.5f) / 45f).toInt()) % 8
        return "${dirs[index]} ${normalized.toInt()}°"
    }
}

data class StampConfig(
    val overlayEnabled: Boolean = true,
    val showMiniMap: Boolean = true,
    val showAddress: Boolean = true,
    val showCoordinates: Boolean = true,
    val showAltitudeAccuracy: Boolean = true,
    val showTimestamp: Boolean = true,
    val showCompass: Boolean = true,
    val groupTag: String = "",
    val stampStyle: StampStyle = StampStyle.CLASSIC_CARD,
    val mapTileStyle: MapTileStyle = MapTileStyle.RADAR_DARK,
    val coordFormat: CoordFormat = CoordFormat.DECIMAL,
    val stampPosition: StampPosition = StampPosition.BOTTOM,
    val showBrandLogo: Boolean = true,
    val stampAlpha: Float = 0.82f,
    val customNote: String = ""
)

enum class GallerySortOption(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    NEAREST("Nearest to Me"),
    LOCATION_AZ("Location (A–Z)")
}

data class ExifMetadataSummary(
    val latitude: Double?,
    val longitude: Double?,
    val altitudeMeters: Double?,
    val dateTime: String,
    val resolution: String,
    val address: String,
    val city: String,
    val country: String,
    val groupTag: String,
    val overlayStamped: Boolean,
    val accuracyMeters: Float?
)

object GeoMath {
    /**
     * Haversine distance in meters between two WGS84 coordinates.
     */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000.0) {
            "${meters.toInt()} m away"
        } else if (meters < 100_000.0) {
            String.format(Locale.US, "%.1f km away", meters / 1000.0)
        } else {
            String.format(Locale.US, "%.0f km away", meters / 1000.0)
        }
    }
}
