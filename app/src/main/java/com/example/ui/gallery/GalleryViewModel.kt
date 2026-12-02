package com.example.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PhotoEntity
import com.example.data.location.LocationTracker
import com.example.data.repository.PhotoRepository
import com.example.model.ExifMetadataSummary
import com.example.model.GallerySortOption
import com.example.model.GeoMath
import com.example.model.GpsTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GalleryPhotoItem(
    val photo: PhotoEntity,
    val distanceMeters: Double? = null
)

data class GalleryFilterState(
    val searchQuery: String = "",
    val selectedLocationChip: String? = null, // null = All
    val stampedOnly: Boolean = false,
    val hasGpsOnly: Boolean = false,
    val sortOption: GallerySortOption = GallerySortOption.NEWEST
)

class GalleryViewModel(
    private val photoRepository: PhotoRepository,
    private val locationTracker: LocationTracker
) : ViewModel() {

    private val _filterState = MutableStateFlow(GalleryFilterState())
    val filterState: StateFlow<GalleryFilterState> = _filterState.asStateFlow()

    val currentTelemetry: StateFlow<GpsTelemetry> = locationTracker.telemetry

    private val _selectedExif = MutableStateFlow<ExifMetadataSummary?>(null)
    val selectedExif: StateFlow<ExifMetadataSummary?> = _selectedExif.asStateFlow()

    val availableLocationChips: StateFlow<List<String>> = photoRepository.allPhotos
        .map { photos ->
            photos.mapNotNull { photo ->
                photo.city.takeIf { it.isNotBlank() }
                    ?: photo.country.takeIf { it.isNotBlank() }
            }
                .distinct()
                .sorted()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val availableGroupTags: StateFlow<List<String>> = photoRepository.allPhotos
        .map { photos ->
            photos.mapNotNull { it.groupTag.takeIf { tag -> tag.isNotBlank() } }
                .distinct()
                .sorted()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredPhotos: StateFlow<List<GalleryPhotoItem>> = combine(
        photoRepository.allPhotos,
        _filterState,
        locationTracker.telemetry
    ) { photos, filter, telemetry ->
        val userLat = telemetry.latitude
        val userLon = telemetry.longitude

        val mapped = photos.map { photo ->
            val dist = if (userLat != null && userLon != null &&
                photo.latitude != null && photo.longitude != null
            ) {
                GeoMath.distanceMeters(userLat, userLon, photo.latitude, photo.longitude)
            } else {
                null
            }
            GalleryPhotoItem(photo = photo, distanceMeters = dist)
        }

        val query = filter.searchQuery.trim().lowercase()
        val filtered = mapped.filter { item ->
            val p = item.photo
            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                p.city.lowercase().contains(query) ||
                    p.stateRegion.lowercase().contains(query) ||
                    p.country.lowercase().contains(query) ||
                    p.fullAddress.lowercase().contains(query) ||
                    p.groupTag.lowercase().contains(query) ||
                    p.fileName.lowercase().contains(query)
            }

            val matchesChip = if (filter.selectedLocationChip == null) {
                true
            } else {
                p.city.equals(filter.selectedLocationChip, ignoreCase = true) ||
                    p.country.equals(filter.selectedLocationChip, ignoreCase = true) ||
                    p.groupTag.equals(filter.selectedLocationChip, ignoreCase = true)
            }

            val matchesStamped = !filter.stampedOnly || p.hasVisualOverlay
            val matchesGps = !filter.hasGpsOnly || (p.latitude != null && p.longitude != null)

            matchesQuery && matchesChip && matchesStamped && matchesGps
        }

        when (filter.sortOption) {
            GallerySortOption.NEWEST -> filtered.sortedByDescending { it.photo.capturedAtMillis }
            GallerySortOption.OLDEST -> filtered.sortedBy { it.photo.capturedAtMillis }
            GallerySortOption.NEAREST -> filtered.sortedWith(
                compareBy<GalleryPhotoItem> { it.distanceMeters ?: Double.MAX_VALUE }
                    .thenByDescending { it.photo.capturedAtMillis }
            )
            GallerySortOption.LOCATION_AZ -> filtered.sortedWith(
                compareBy<GalleryPhotoItem> { it.photo.locationLabel.lowercase() }
                    .thenByDescending { it.photo.capturedAtMillis }
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setSearchQuery(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    fun selectLocationChip(chip: String?) {
        _filterState.update { current ->
            val next = if (current.selectedLocationChip == chip) null else chip
            current.copy(selectedLocationChip = next)
        }
    }

    fun toggleStampedOnly() {
        _filterState.update { it.copy(stampedOnly = !it.stampedOnly) }
    }

    fun toggleHasGpsOnly() {
        _filterState.update { it.copy(hasGpsOnly = !it.hasGpsOnly) }
    }

    fun setSortOption(option: GallerySortOption) {
        _filterState.update { it.copy(sortOption = option) }
    }

    fun clearFilters() {
        _filterState.value = GalleryFilterState()
    }

    fun loadExifMetadata(photo: PhotoEntity) {
        viewModelScope.launch {
            _selectedExif.value = photoRepository.readExifMetadata(photo)
        }
    }

    fun clearExifMetadata() {
        _selectedExif.value = null
    }

    fun deletePhoto(photo: PhotoEntity) {
        viewModelScope.launch {
            photoRepository.deletePhoto(photo)
        }
    }

    class Factory(
        private val photoRepository: PhotoRepository,
        private val locationTracker: LocationTracker
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GalleryViewModel(photoRepository, locationTracker) as T
        }
    }
}
