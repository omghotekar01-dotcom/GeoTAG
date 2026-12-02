package com.example.ui.camera

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PhotoEntity
import com.example.data.location.LocationTracker
import com.example.data.preferences.StampPreferencesRepository
import com.example.data.repository.PhotoRepository
import com.example.model.GpsTelemetry
import com.example.model.StampConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class FlashOption(val imageCaptureMode: Int, val label: String) {
    AUTO(ImageCapture.FLASH_MODE_AUTO, "Auto"),
    ON(ImageCapture.FLASH_MODE_ON, "On"),
    OFF(ImageCapture.FLASH_MODE_OFF, "Off");

    fun next(): FlashOption = when (this) {
        AUTO -> ON
        ON -> OFF
        OFF -> AUTO
    }
}

data class CameraUiState(
    val isCapturing: Boolean = false,
    val flashOption: FlashOption = FlashOption.AUTO,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val zoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 4.0f,
    val showCustomizeSheet: Boolean = false,
    val lastCaptureMessage: String? = null
)

class CameraViewModel(
    private val locationTracker: LocationTracker,
    private val stampPreferences: StampPreferencesRepository,
    private val photoRepository: PhotoRepository
) : ViewModel() {

    val gpsTelemetry: StateFlow<GpsTelemetry> = locationTracker.telemetry

    val stampConfig: StateFlow<StampConfig> = stampPreferences.stampConfigFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StampConfig()
        )

    val latestPhoto: StateFlow<PhotoEntity?> = photoRepository.allPhotos
        .map { it.firstOrNull() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val totalPhotoCount: StateFlow<Int> = photoRepository.allPhotos
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    fun startLocationUpdates() {
        locationTracker.startTracking()
    }

    fun stopLocationUpdates() {
        locationTracker.stopTracking()
    }

    fun refreshLocation() {
        locationTracker.refreshNow()
    }

    fun toggleOverlay() {
        viewModelScope.launch {
            val next = !stampConfig.value.overlayEnabled
            stampPreferences.updateOverlayEnabled(next)
        }
    }

    fun updateStampConfig(transform: (StampConfig) -> StampConfig) {
        viewModelScope.launch {
            stampPreferences.updateConfig(transform)
        }
    }

    fun setCustomizeSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCustomizeSheet = visible) }
    }

    fun cycleFlash() {
        _uiState.update { it.copy(flashOption = it.flashOption.next()) }
    }

    fun flipCamera() {
        _uiState.update { state ->
            val nextLens = if (state.lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            state.copy(lensFacing = nextLens, zoomRatio = 1.0f)
        }
    }

    fun setZoomRatio(zoom: Float) {
        _uiState.update { state ->
            state.copy(zoomRatio = zoom.coerceIn(1.0f, state.maxZoomRatio))
        }
    }

    fun updateMaxZoom(maxZoom: Float) {
        _uiState.update { it.copy(maxZoomRatio = maxZoom.coerceAtLeast(1.0f)) }
    }

    fun setCapturing(capturing: Boolean) {
        _uiState.update { it.copy(isCapturing = capturing) }
    }

    fun clearCaptureMessage() {
        _uiState.update { it.copy(lastCaptureMessage = null) }
    }

    fun processCapturedFile(tempFile: File) {
        viewModelScope.launch {
            try {
                val saved = photoRepository.saveCapturedPhoto(
                    tempRawFile = tempFile,
                    telemetry = gpsTelemetry.value,
                    stampConfig = stampConfig.value,
                    isFrontCamera = _uiState.value.lensFacing == CameraSelector.LENS_FACING_FRONT
                )
                val statusMsg = if (saved.latitude != null) {
                    if (saved.hasVisualOverlay) "Saved with GPS stamp & EXIF" else "Saved with EXIF GPS metadata"
                } else {
                    "Photo saved (GPS signal pending)"
                }
                _uiState.update { it.copy(isCapturing = false, lastCaptureMessage = statusMsg) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isCapturing = false,
                        lastCaptureMessage = "Capture failed: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    class Factory(
        private val context: Context,
        private val locationTracker: LocationTracker,
        private val stampPreferences: StampPreferencesRepository,
        private val photoRepository: PhotoRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CameraViewModel(locationTracker, stampPreferences, photoRepository) as T
        }
    }
}
