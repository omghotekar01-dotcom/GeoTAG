package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import com.example.R
import com.example.data.local.PhotoEntity
import com.example.model.ExifMetadataSummary
import com.example.model.GpsTelemetry
import com.example.model.StampConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class PhotoProcessor(private val context: Context) {

    private val photosDir: File
        get() = File(context.filesDir, "captured_photos").apply {
            if (!exists()) mkdirs()
        }

    suspend fun processAndSaveCapture(
        tempRawFile: File,
        telemetry: GpsTelemetry,
        stampConfig: StampConfig,
        isFrontCamera: Boolean
    ): PhotoEntity = withContext(Dispatchers.IO) {
        val capturedMillis = System.currentTimeMillis()
        val timeStampName = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(capturedMillis))
        val fileName = "TerraStamp_$timeStampName.jpg"
        val destFile = File(photosDir, fileName)

        // 1. Decode raw image and normalize orientation
        val rawExif = ExifInterface(tempRawFile.absolutePath)
        val orientation = rawExif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )

        val options = BitmapFactory.Options().apply {
            inMutable = true
        }
        val decoded = BitmapFactory.decodeFile(tempRawFile.absolutePath, options)
            ?: throw IllegalStateException("Failed to decode captured photo")

        var orientedBitmap = applyExifOrientation(decoded, orientation, mirrorHorizontal = isFrontCamera)
        if (orientedBitmap !== decoded) {
            decoded.recycle()
        }

        // Constrain huge 12MP+ buffers slightly for smooth memory & crisp rendering
        val maxEdge = 2560
        if (orientedBitmap.width > maxEdge || orientedBitmap.height > maxEdge) {
            val scale = min(
                maxEdge.toFloat() / orientedBitmap.width,
                maxEdge.toFloat() / orientedBitmap.height
            )
            val scaled = Bitmap.createScaledBitmap(
                orientedBitmap,
                (orientedBitmap.width * scale).toInt().coerceAtLeast(1),
                (orientedBitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== orientedBitmap) {
                orientedBitmap.recycle()
                orientedBitmap = scaled
            }
        }

        val finalBitmap = if (orientedBitmap.isMutable) {
            orientedBitmap
        } else {
            orientedBitmap.copy(Bitmap.Config.ARGB_8888, true).also { orientedBitmap.recycle() }
        }

        // 2. Burn GPS visual overlay if enabled
        if (stampConfig.overlayEnabled) {
            drawGpsOverlayOnBitmap(
                bitmap = finalBitmap,
                telemetry = telemetry,
                config = stampConfig,
                capturedMillis = capturedMillis
            )
        }

        val width = finalBitmap.width
        val height = finalBitmap.height

        // 3. Compress to destination JPEG
        FileOutputStream(destFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        finalBitmap.recycle()

        // 4. Write GPS & metadata directly into the JPEG EXIF header
        writeExifMetadata(
            file = destFile,
            telemetry = telemetry,
            config = stampConfig,
            capturedMillis = capturedMillis
        )

        // 5. Export copy to system MediaStore Pictures/TerraStamp (zero storage permissions needed on API 29+)
        val mediaUri = exportToMediaStore(destFile, fileName, capturedMillis)

        // Clean up temp capture file
        runCatching { tempRawFile.delete() }

        PhotoEntity(
            filePath = destFile.absolutePath,
            mediaStoreUri = mediaUri?.toString(),
            fileName = fileName,
            capturedAtMillis = capturedMillis,
            latitude = telemetry.latitude,
            longitude = telemetry.longitude,
            altitudeMeters = telemetry.altitudeMeters,
            accuracyMeters = telemetry.accuracyMeters,
            azimuthDegrees = telemetry.azimuthDegrees,
            city = telemetry.city,
            stateRegion = telemetry.stateRegion,
            country = telemetry.country,
            fullAddress = telemetry.fullAddress,
            groupTag = stampConfig.groupTag.trim(),
            hasVisualOverlay = stampConfig.overlayEnabled,
            width = width,
            height = height
        )
    }

    private fun applyExifOrientation(
        bitmap: Bitmap,
        orientation: Int,
        mirrorHorizontal: Boolean
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun drawGpsOverlayOnBitmap(
        bitmap: Bitmap,
        telemetry: GpsTelemetry,
        config: StampConfig,
        capturedMillis: Long
    ) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val unit = min(w, h) / 1000f

        val spaceGrotesk = runCatching {
            ResourcesCompat.getFont(context, R.font.space_grotesk)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val jakarta = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.SANS_SERIF
        val mono = runCatching {
            ResourcesCompat.getFont(context, R.font.jetbrains_mono)
        }.getOrNull() ?: Typeface.MONOSPACE

        val outerMargin = 28f * unit
        val cardPadding = 22f * unit
        val miniMapSize = if (config.showMiniMap) 150f * unit else 0f
        val gapBetweenMapAndText = if (config.showMiniMap) 20f * unit else 0f

        val cardWidth = w - (outerMargin * 2f)
        val textMaxWidth = (cardWidth - cardPadding * 2f - miniMapSize - gapBetweenMapAndText)
            .toInt()
            .coerceAtLeast(120)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 31f * unit
            typeface = Typeface.create(spaceGrotesk, Typeface.BOLD)
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 224, 234, 242)
            textSize = 22f * unit
            typeface = jakarta
        }

        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 212, 191) // TealGps
            textSize = 21f * unit
            typeface = Typeface.create(mono, Typeface.BOLD)
        }

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 178, 198, 212)
            textSize = 19f * unit
            typeface = mono
        }

        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 107, 43) // AmberSignal
            textSize = 18f * unit
            typeface = Typeface.create(spaceGrotesk, Typeface.BOLD)
        }

        // Build text layouts cleanly
        val headline = telemetry.headlineLocation
        val headlineLayout = StaticLayout.Builder
            .obtain(headline, 0, headline.length, titlePaint, textMaxWidth)
            .setMaxLines(2)
            .build()

        val addressText = if (config.showAddress) {
            telemetry.fullAddress.ifBlank {
                if (telemetry.hasFix) "Coordinates captured via device GPS" else "Location address unavailable"
            }
        } else ""

        val addressLayout = if (addressText.isNotBlank()) {
            StaticLayout.Builder
                .obtain(addressText, 0, addressText.length, bodyPaint, textMaxWidth)
                .setMaxLines(2)
                .build()
        } else null

        val coordsText = if (config.showCoordinates) telemetry.formattedCoordinates() else ""
        val coordsLayout = if (coordsText.isNotBlank()) {
            StaticLayout.Builder
                .obtain(coordsText, 0, coordsText.length, monoPaint, textMaxWidth)
                .setMaxLines(1)
                .build()
        } else null

        val dateFormatted = SimpleDateFormat("dd MMM yyyy • hh:mm:ss a", Locale.getDefault())
            .format(Date(capturedMillis))
        val metaParts = buildList {
            if (config.showTimestamp) add(dateFormatted)
            if (config.showAltitudeAccuracy) {
                telemetry.altitudeMeters?.let { add("Alt ${it.toInt()}m") }
                telemetry.accuracyMeters?.let { add("±${it.toInt()}m") }
            }
            if (config.showCompass) add(telemetry.compassCardinal())
        }
        val metaText = metaParts.joinToString("  |  ")
        val metaLayout = if (metaText.isNotBlank()) {
            StaticLayout.Builder
                .obtain(metaText, 0, metaText.length, metaPaint, textMaxWidth)
                .setMaxLines(2)
                .build()
        } else null

        val groupText = config.groupTag.trim()
        val groupLineHeight = if (groupText.isNotBlank()) 32f * unit else 0f

        val textStackHeight = headlineLayout.height +
            (addressLayout?.let { it.height + 6f * unit } ?: 0f) +
            (coordsLayout?.let { it.height + 8f * unit } ?: 0f) +
            (metaLayout?.let { it.height + 8f * unit } ?: 0f) +
            groupLineHeight

        val contentHeight = maxOf(miniMapSize, textStackHeight)
        val cardHeight = contentHeight + cardPadding * 2f
        val cardTop = h - outerMargin - cardHeight
        val cardRect = RectF(outerMargin, cardTop, w - outerMargin, h - outerMargin)

        // Draw translucent dark-slate glass card
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(208, 11, 20, 26)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f * unit
        }
        val cornerRadius = 22f * unit
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)

        // Draw mini radar map tile if enabled
        if (config.showMiniMap) {
            val mapLeft = cardRect.left + cardPadding
            val mapTop = cardRect.top + (cardHeight - miniMapSize) / 2f
            val mapRect = RectF(mapLeft, mapTop, mapLeft + miniMapSize, mapTop + miniMapSize)
            drawMiniRadarMap(canvas, mapRect, telemetry.azimuthDegrees, telemetry.hasFix, unit)
        }

        // Draw text column
        val textX = cardRect.left + cardPadding + miniMapSize + gapBetweenMapAndText
        var cursorY = cardRect.top + cardPadding

        // Optional group tag pill + brand tag
        if (groupText.isNotBlank()) {
            val tagDisplay = "# $groupText"
            val tagWidth = badgePaint.measureText(tagDisplay) + 20f * unit
            val tagRect = RectF(textX, cursorY, textX + tagWidth, cursorY + 28f * unit)
            val tagBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(55, 255, 107, 43)
            }
            canvas.drawRoundRect(tagRect, 8f * unit, 8f * unit, tagBg)
            canvas.drawText(tagDisplay, textX + 10f * unit, cursorY + 20f * unit, badgePaint)
            cursorY += groupLineHeight
        }

        canvas.save()
        canvas.translate(textX, cursorY)
        headlineLayout.draw(canvas)
        canvas.restore()
        cursorY += headlineLayout.height + 6f * unit

        addressLayout?.let { layout ->
            canvas.save()
            canvas.translate(textX, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 8f * unit
        }

        coordsLayout?.let { layout ->
            canvas.save()
            canvas.translate(textX, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 8f * unit
        }

        metaLayout?.let { layout ->
            canvas.save()
            canvas.translate(textX, cursorY)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawMiniRadarMap(
        canvas: Canvas,
        rect: RectF,
        azimuthDegrees: Float,
        hasFix: Boolean,
        unit: Float
    ) {
        val mapBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 36, 48)
        }
        val mapBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 45, 212, 191)
            style = Paint.Style.STROKE
            strokeWidth = 2f * unit
        }
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, mapBg)

        val clipSave = canvas.save()
        val clipPath = Path().apply {
            addRoundRect(rect, 16f * unit, 16f * unit, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        // Subtle topographic coordinate grid
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 158, 179, 194)
            strokeWidth = 1.2f * unit
        }
        val step = rect.width() / 4f
        for (i in 1..3) {
            val x = rect.left + step * i
            val y = rect.top + step * i
            canvas.drawLine(x, rect.top, x, rect.bottom, gridPaint)
            canvas.drawLine(rect.left, y, rect.right, y, gridPaint)
        }

        val cx = rect.centerX()
        val cy = rect.centerY()

        // Radar concentric rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(70, 45, 212, 191)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * unit
        }
        canvas.drawCircle(cx, cy, rect.width() * 0.34f, ringPaint)
        canvas.drawCircle(cx, cy, rect.width() * 0.18f, ringPaint)

        // Accuracy halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (hasFix) Color.argb(55, 45, 212, 191) else Color.argb(45, 251, 191, 36)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, rect.width() * 0.22f, haloPaint)

        // Bearing direction tick
        val angleRad = Math.toRadians((azimuthDegrees - 90f).toDouble())
        val needleLen = rect.width() * 0.38f
        val nx = cx + (cos(angleRad) * needleLen).toFloat()
        val ny = cy + (sin(angleRad) * needleLen).toFloat()
        val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 212, 191)
            strokeWidth = 2.6f * unit
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, nx, ny, needlePaint)

        // Center GPS pin dot
        val pinOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        val pinInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 107, 43)
        }
        canvas.drawCircle(cx, cy, 11f * unit, pinOuter)
        canvas.drawCircle(cx, cy, 8f * unit, pinInner)

        canvas.restoreToCount(clipSave)
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, mapBorder)
    }

    private fun writeExifMetadata(
        file: File,
        telemetry: GpsTelemetry,
        config: StampConfig,
        capturedMillis: Long
    ) {
        val exif = ExifInterface(file.absolutePath)
        val exifDateFormat = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
        val dateString = exifDateFormat.format(Date(capturedMillis))
        exif.setAttribute(ExifInterface.TAG_DATETIME, dateString)
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateString)
        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, dateString)
        exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
        exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())

        if (telemetry.latitude != null && telemetry.longitude != null) {
            exif.setLatLong(telemetry.latitude, telemetry.longitude)
        }
        telemetry.altitudeMeters?.let { alt ->
            exif.setAltitude(alt)
        }

        val gpsDateFmt = SimpleDateFormat("yyyy:MM:dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val gpsTimeFmt = SimpleDateFormat("HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, gpsDateFmt.format(Date(capturedMillis)))
        exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, gpsTimeFmt.format(Date(capturedMillis)))

        val json = JSONObject().apply {
            put("app", "TerraStamp")
            put("city", telemetry.city)
            put("state", telemetry.stateRegion)
            put("country", telemetry.country)
            put("address", telemetry.fullAddress)
            put("groupTag", config.groupTag.trim())
            put("overlayStamped", config.overlayEnabled)
            telemetry.accuracyMeters?.let { put("accuracyMeters", it.toDouble()) }
            put("azimuthDegrees", telemetry.azimuthDegrees.toDouble())
        }
        exif.setAttribute(ExifInterface.TAG_USER_COMMENT, json.toString())
        exif.setAttribute(
            ExifInterface.TAG_IMAGE_DESCRIPTION,
            telemetry.fullAddress.ifBlank { telemetry.headlineLocation }
        )
        exif.saveAttributes()
    }

    private fun exportToMediaStore(
        sourceFile: File,
        fileName: String,
        capturedMillis: Long
    ): Uri? {
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.DATE_TAKEN, capturedMillis)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/TerraStamp"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, complete, null, null)
            }
            uri
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readExifMetadata(photo: PhotoEntity): ExifMetadataSummary =
        withContext(Dispatchers.IO) {
            val file = File(photo.filePath)
            if (!file.exists()) {
                return@withContext ExifMetadataSummary(
                    latitude = photo.latitude,
                    longitude = photo.longitude,
                    altitudeMeters = photo.altitudeMeters,
                    dateTime = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
                        .format(Date(photo.capturedAtMillis)),
                    resolution = "${photo.width} × ${photo.height}",
                    address = photo.fullAddress,
                    city = photo.city,
                    country = photo.country,
                    groupTag = photo.groupTag,
                    overlayStamped = photo.hasVisualOverlay,
                    accuracyMeters = photo.accuracyMeters
                )
            }

            val exif = ExifInterface(file.absolutePath)
            val latLong = exif.latLong
            val alt = exif.getAltitude(Double.NaN).takeIf { !it.isNaN() }
            val dt = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                ?: SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
                    .format(Date(photo.capturedAtMillis))

            val imgW = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, photo.width)
            val imgH = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, photo.height)

            var address = photo.fullAddress
            var city = photo.city
            var country = photo.country
            var groupTag = photo.groupTag
            var stamped = photo.hasVisualOverlay
            var accuracy = photo.accuracyMeters

            val comment = exif.getAttribute(ExifInterface.TAG_USER_COMMENT)
            if (!comment.isNullOrBlank() && comment.trimStart().startsWith("{")) {
                runCatching {
                    val obj = JSONObject(comment)
                    address = obj.optString("address", address)
                    city = obj.optString("city", city)
                    country = obj.optString("country", country)
                    groupTag = obj.optString("groupTag", groupTag)
                    stamped = obj.optBoolean("overlayStamped", stamped)
                    if (obj.has("accuracyMeters")) {
                        accuracy = obj.optDouble("accuracyMeters").toFloat()
                    }
                }
            }

            ExifMetadataSummary(
                latitude = latLong?.getOrNull(0) ?: photo.latitude,
                longitude = latLong?.getOrNull(1) ?: photo.longitude,
                altitudeMeters = alt ?: photo.altitudeMeters,
                dateTime = dt,
                resolution = if (imgW > 0 && imgH > 0) "$imgW × $imgH px" else "JPEG",
                address = address,
                city = city,
                country = country,
                groupTag = groupTag,
                overlayStamped = stamped,
                accuracyMeters = accuracy
            )
        }

    fun deletePhotoFiles(photo: PhotoEntity) {
        runCatching { File(photo.filePath).delete() }
        photo.mediaStoreUri?.let { uriStr ->
            runCatching {
                context.contentResolver.delete(Uri.parse(uriStr), null, null)
            }
        }
    }
}
