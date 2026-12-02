package com.example.ui.camera

import android.content.Context
import androidx.camera.core.AspectRatio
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class FlashOption(val imageCaptureMode: Int, val label: String, val isTorch: Boolean = false) {
    AUTO(ImageCapture.FLASH_MODE_AUTO, "Auto"),
    ON(ImageCapture.FLASH_MODE_ON, "Flash"),
    TORCH(ImageCapture.FLASH_MODE_OFF, "Torch", isTorch = true),
    OFF(ImageCapture.FLASH_MODE_OFF, "Off");

    fun next(): FlashOption = when (this) {
        AUTO -> ON
        ON -> TORCH
        TORCH -> OFF
        OFF -> AUTO
    }
}

enum class CameraAspectRatio(val ratio: Int, val label: String) {
    RATIO_4_3(AspectRatio.RATIO_4_3, "4:3"),
    RATIO_16_9(AspectRatio.RATIO_16_9, "16:9");

    fun next(): CameraAspectRatio = if (this == RATIO_4_3) RATIO_16_9 else RATIO_4_3
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    THREE(3, "3s"),
    FIVE(5, "5s"),
    TEN(10, "10s");

    fun next(): TimerOption = when (this) {
        OFF -> THREE
        THREE -> FIVE
        FIVE -> TEN
        TEN -> OFF
    }
}

enum class GridMode(val label: String) {
    OFF("Off"),
    THIRDS("3×3"),
    CROSSHAIR("Cross");

    fun next(): GridMode = when (this) {
        OFF -> THIRDS
        THIRDS -> CROSSHAIR
        CROSSHAIR -> OFF
    }
}

enum class FocusStatus {
    CONTINUOUS,
    FOCUSING,
    FOCUSED,
    AF_AE_LOCKED
}

data class CameraUiState(
    val isCapturing: Boolean = false,
    val flashOption: FlashOption = FlashOption.AUTO,
    val aspectRatio: CameraAspectRatio = CameraAspectRatio.RATIO_4_3,
    val timerOption: TimerOption = TimerOption.OFF,
    val countdownRemaining: Int? = null,
    val gridMode: GridMode = GridMode.OFF,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val minZoomRatio: Float = 1.0f,
    val zoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 6.0f,
    val showZoomSlider: Boolean = false,
    val exposureIndex: Int = 0,
    val minExposureIndex: Int = -6,
    val maxExposureIndex: Int = 6,
    val exposureStep: Float = 0.33f,
    val showExposureSlider: Boolean = false,
    val focusStatus: FocusStatus = FocusStatus.CONTINUOUS,
    val afAeLocked: Boolean = false,
    val splitScreenMode: Boolean = false,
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

    private var countdownJob: Job? = null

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
            stampPreferences.updateOverlayEnabled(!stampConfig.value.overlayEnabled)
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

    fun toggleSplitScreenMode() {
        _uiState.update { it.copy(splitScreenMode = !it.splitScreenMode) }
    }

    fun cycleFlash() {
        _uiState.update { it.copy(flashOption = it.flashOption.next()) }
    }

    fun cycleAspectRatio() {
        _uiState.update { it.copy(aspectRatio = it.aspectRatio.next()) }
    }

    fun cycleTimer() {
        _uiState.update { it.copy(timerOption = it.timerOption.next()) }
    }

    fun cycleGridMode() {
        _uiState.update { it.copy(gridMode = it.gridMode.next()) }
    }

    fun toggleZoomSlider() {
        _uiState.update { it.copy(showZoomSlider = !it.showZoomSlider, showExposureSlider = false) }
    }

    fun toggleExposureSlider() {
        _uiState.update { it.copy(showExposureSlider = !it.showExposureSlider, showZoomSlider = false) }
    }

    fun setExposureIndex(index: Int) {
        _uiState.update { state ->
            state.copy(exposureIndex = index.coerceIn(state.minExposureIndex, state.maxExposureIndex))
        }
    }

    fun updateExposureRange(minIdx: Int, maxIdx: Int, step: Float) {
        _uiState.update { state ->
            state.copy(
                minExposureIndex = minIdx,
                maxExposureIndex = maxIdx,
                exposureStep = step,
                exposureIndex = state.exposureIndex.coerceIn(minIdx, maxIdx)
            )
        }
    }

    fun setFocusStatus(status: FocusStatus) {
        _uiState.update { it.copy(focusStatus = status) }
    }

    fun toggleAfAeLock() {
        _uiState.update { state ->
            val nextLock = !state.afAeLocked
            state.copy(
                afAeLocked = nextLock,
                focusStatus = if (nextLock) FocusStatus.AF_AE_LOCKED else FocusStatus.CONTINUOUS
            )
        }
    }

    fun flipCamera() {
        _uiState.update { state ->
            val nextLens = if (state.lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            state.copy(
                lensFacing = nextLens,
                zoomRatio = 1.0f,
                exposureIndex = 0,
                afAeLocked = false,
                focusStatus = FocusStatus.CONTINUOUS,
                flashOption = if (nextLens == CameraSelector.LENS_FACING_FRONT && state.flashOption == FlashOption.TORCH) {
                    FlashOption.AUTO
                } else state.flashOption
            )
        }
    }

    fun setZoomRatio(zoom: Float) {
        _uiState.update { state ->
            state.copy(zoomRatio = zoom.coerceIn(state.minZoomRatio, state.maxZoomRatio))
        }
    }

    fun updateZoomBounds(minZoom: Float, maxZoom: Float) {
        _uiState.update { state ->
            val safeMin = minZoom.coerceIn(0.5f, 1.0f)
            val safeMax = maxZoom.coerceAtLeast(1.0f)
            state.copy(
                minZoomRatio = safeMin,
                maxZoomRatio = safeMax,
                zoomRatio = state.zoomRatio.coerceIn(safeMin, safeMax)
            )
        }
    }

    fun startTimedCapture(onReadyToShoot: () -> Unit) {
        val seconds = _uiState.value.timerOption.seconds
        if (seconds <= 0) {
            onReadyToShoot()
            return
        }
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update { it.copy(countdownRemaining = remaining) }
                delay(1000L)
            }
            _uiState.update { it.copy(countdownRemaining = null) }
            onReadyToShoot()
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update { it.copy(countdownRemaining = null) }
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
