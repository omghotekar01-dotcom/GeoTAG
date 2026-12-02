package com.example.data.repository

import com.example.data.local.PhotoDao
import com.example.data.local.PhotoEntity
import com.example.data.media.PhotoProcessor
import com.example.model.ExifMetadataSummary
import com.example.model.GpsTelemetry
import com.example.model.StampConfig
import kotlinx.coroutines.flow.Flow
import java.io.File

class PhotoRepository(
    private val photoDao: PhotoDao,
    private val photoProcessor: PhotoProcessor
) {
    val allPhotos: Flow<List<PhotoEntity>> = photoDao.observeAllPhotos()

    suspend fun saveCapturedPhoto(
        tempRawFile: File,
        telemetry: GpsTelemetry,
        stampConfig: StampConfig,
        isFrontCamera: Boolean
    ): PhotoEntity {
        val entity = photoProcessor.processAndSaveCapture(
            tempRawFile = tempRawFile,
            telemetry = telemetry,
            stampConfig = stampConfig,
            isFrontCamera = isFrontCamera
        )
        val generatedId = photoDao.insertPhoto(entity)
        return entity.copy(id = generatedId)
    }

    suspend fun readExifMetadata(photo: PhotoEntity): ExifMetadataSummary {
        return photoProcessor.readExifMetadata(photo)
    }

    suspend fun deletePhoto(photo: PhotoEntity) {
        photoProcessor.deletePhotoFiles(photo)
        photoDao.deletePhotoById(photo.id)
    }
}
