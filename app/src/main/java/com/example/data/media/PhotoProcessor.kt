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
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.exifinterface.media.ExifInterface
import com.example.R
import com.example.data.local.PhotoEntity
import com.example.model.ExifMetadataSummary
import com.example.model.GpsTelemetry
import com.example.model.MapTileStyle
import com.example.model.StampConfig
import com.example.model.StampPosition
import com.example.model.StampStyle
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

        val maxEdge = 2800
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

        FileOutputStream(destFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        finalBitmap.recycle()

        writeExifMetadata(
            file = destFile,
            telemetry = telemetry,
            config = stampConfig,
            capturedMillis = capturedMillis
        )

        val mediaUri = exportToMediaStore(destFile, fileName, capturedMillis)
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
        // Capture a center-cropped scene preview BEFORE drawing the overlay card for MAP_AND_PIP mode
        val sceneThumb: Bitmap? = if (config.stampStyle == StampStyle.MAP_AND_PIP) {
            createCenterSceneThumbnail(bitmap)
        } else null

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
        val cardPadding = if (config.stampStyle == StampStyle.MINIMAL_BANNER) 16f * unit else 22f * unit
        val showMap = config.showMiniMap && config.stampStyle != StampStyle.MINIMAL_BANNER
        val miniMapSize = if (showMap) {
            if (config.stampStyle == StampStyle.FIELD_WATERMARK) 132f * unit else 150f * unit
        } else 0f
        val pipWidth = if (sceneThumb != null) 116f * unit else 0f
        val gapMap = if (showMap) 18f * unit else 0f
        val gapPip = if (sceneThumb != null) 16f * unit else 0f
        val logoBadgeSize = if (config.stampStyle == StampStyle.MINIMAL_BANNER && config.showBrandLogo) 46f * unit else 0f
        val gapLogo = if (logoBadgeSize > 0f) 14f * unit else 0f

        val cardWidth = w - (outerMargin * 2f)
        val textMaxWidth = (
            cardWidth - cardPadding * 2f - miniMapSize - gapMap - pipWidth - gapPip - logoBadgeSize - gapLogo
            ).toInt().coerceAtLeast(120)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (config.stampStyle == StampStyle.MINIMAL_BANNER) 26f * unit else 31f * unit
            typeface = Typeface.create(spaceGrotesk, Typeface.BOLD)
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 224, 234, 242)
            textSize = 22f * unit
            typeface = jakarta
        }

        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 212, 191)
            textSize = 21f * unit
            typeface = Typeface.create(mono, Typeface.BOLD)
        }

        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 216, 196)
            textSize = 20f * unit
            typeface = jakarta
        }

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 178, 198, 212)
            textSize = 19f * unit
            typeface = mono
        }

        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 107, 43)
            textSize = 18f * unit
            typeface = Typeface.create(spaceGrotesk, Typeface.BOLD)
        }

        val headline = telemetry.headlineLocation
        val headlineLayout = StaticLayout.Builder
            .obtain(headline, 0, headline.length, titlePaint, textMaxWidth)
            .setMaxLines(2)
            .build()

        val addressText = if (config.showAddress && config.stampStyle != StampStyle.MINIMAL_BANNER) {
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

        val coordsText = if (config.showCoordinates) telemetry.formattedCoordinates(config.coordFormat) else ""
        val coordsLayout = if (coordsText.isNotBlank()) {
            StaticLayout.Builder
                .obtain(coordsText, 0, coordsText.length, monoPaint, textMaxWidth)
                .setMaxLines(1)
                .build()
        } else null

        val noteText = config.customNote.trim()
        val noteLayout = if (noteText.isNotBlank() && config.stampStyle != StampStyle.MINIMAL_BANNER) {
            StaticLayout.Builder
                .obtain(noteText, 0, noteText.length, notePaint, textMaxWidth)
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
        val headerRowHeight = if (groupText.isNotBlank() || config.showBrandLogo || config.stampStyle == StampStyle.FIELD_WATERMARK) {
            if (config.stampStyle == StampStyle.MINIMAL_BANNER) 0f else 34f * unit
        } else 0f

        val textStackHeight = headerRowHeight +
            headlineLayout.height +
            (addressLayout?.let { it.height + 5f * unit } ?: 0f) +
            (coordsLayout?.let { it.height + 7f * unit } ?: 0f) +
            (noteLayout?.let { it.height + 5f * unit } ?: 0f) +
            (metaLayout?.let { it.height + 7f * unit } ?: 0f)

        val contentHeight = maxOf(miniMapSize, textStackHeight, logoBadgeSize)
        val cardHeight = contentHeight + cardPadding * 2f
        val cardTop = if (config.stampPosition == StampPosition.TOP) {
            outerMargin
        } else {
            h - outerMargin - cardHeight
        }
        val cardRect = RectF(outerMargin, cardTop, w - outerMargin, cardTop + cardHeight)

        val bgAlphaInt = (config.stampAlpha.coerceIn(0.45f, 0.96f) * 255).toInt()
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.stampStyle == StampStyle.FIELD_WATERMARK) {
                Color.argb(bgAlphaInt, 10, 22, 32)
            } else {
                Color.argb(bgAlphaInt, 11, 20, 26)
            }
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.stampStyle == StampStyle.FIELD_WATERMARK) {
                Color.argb(150, 255, 107, 43)
            } else {
                Color.argb(72, 255, 255, 255)
            }
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * unit
        }
        val cornerRadius = 22f * unit
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)

        var currentX = cardRect.left + cardPadding

        if (logoBadgeSize > 0f) {
            val logoCy = cardRect.top + cardHeight / 2f
            drawBrandMark(canvas, currentX + logoBadgeSize / 2f, logoCy, logoBadgeSize / 2f)
            currentX += logoBadgeSize + gapLogo
        }

        if (showMap) {
            val mapTop = cardRect.top + (cardHeight - miniMapSize) / 2f
            val mapRect = RectF(currentX, mapTop, currentX + miniMapSize, mapTop + miniMapSize)
            drawMapTile(canvas, mapRect, telemetry.azimuthDegrees, telemetry.hasFix, config.mapTileStyle, unit)
            currentX += miniMapSize + gapMap
        }

        if (sceneThumb != null) {
            val pipTop = cardRect.top + (cardHeight - miniMapSize) / 2f
            val pipRect = RectF(currentX, pipTop, currentX + pipWidth, pipTop + miniMapSize)
            drawScenePipThumbnail(canvas, sceneThumb, pipRect, unit)
            sceneThumb.recycle()
            currentX += pipWidth + gapPip
        }

        var cursorY = cardRect.top + cardPadding

        if (headerRowHeight > 0f) {
            var headerTextX = currentX
            if (config.showBrandLogo) {
                val markR = 12f * unit
                drawBrandMark(canvas, headerTextX + markR, cursorY + 13f * unit, markR)
                headerTextX += markR * 2f + 8f * unit
            }
            val label = if (config.stampStyle == StampStyle.FIELD_WATERMARK) {
                "TERRASTAMP FIELD REPORT"
            } else {
                "TERRASTAMP GPS"
            }
            val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (config.stampStyle == StampStyle.FIELD_WATERMARK) {
                    Color.rgb(255, 107, 43)
                } else {
                    Color.rgb(45, 212, 191)
                }
                textSize = 16.5f * unit
                typeface = Typeface.create(mono, Typeface.BOLD)
            }
            canvas.drawText(label, headerTextX, cursorY + 19f * unit, headerPaint)

            if (groupText.isNotBlank()) {
                val tagDisplay = "#$groupText"
                val tagWidth = badgePaint.measureText(tagDisplay) + 20f * unit
                val tagLeft = cardRect.right - cardPadding - tagWidth
                val tagRect = RectF(tagLeft, cursorY, cardRect.right - cardPadding, cursorY + 26f * unit)
                val tagBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(58, 255, 107, 43)
                }
                canvas.drawRoundRect(tagRect, 8f * unit, 8f * unit, tagBg)
                canvas.drawText(tagDisplay, tagLeft + 10f * unit, cursorY + 19f * unit, badgePaint)
            }
            cursorY += headerRowHeight
        }

        canvas.save()
        canvas.translate(currentX, cursorY)
        headlineLayout.draw(canvas)
        canvas.restore()
        cursorY += headlineLayout.height + 5f * unit

        addressLayout?.let { layout ->
            canvas.save()
            canvas.translate(currentX, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 7f * unit
        }

        coordsLayout?.let { layout ->
            canvas.save()
            canvas.translate(currentX, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 6f * unit
        }

        noteLayout?.let { layout ->
            canvas.save()
            canvas.translate(currentX, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + 5f * unit
        }

        metaLayout?.let { layout ->
            canvas.save()
            canvas.translate(currentX, cursorY)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun createCenterSceneThumbnail(source: Bitmap): Bitmap {
        val size = min(source.width, source.height) / 2
        val left = ((source.width - size) / 2).coerceAtLeast(0)
        val top = ((source.height - size) / 2).coerceAtLeast(0)
        val crop = Bitmap.createBitmap(source, left, top, size.coerceAtLeast(1), size.coerceAtLeast(1))
        return Bitmap.createScaledBitmap(crop, 220, 280, true).also {
            if (it !== crop) crop.recycle()
        }
    }

    private fun drawScenePipThumbnail(
        canvas: Canvas,
        thumb: Bitmap,
        rect: RectF,
        unit: Float
    ) {
        val clipSave = canvas.save()
        val clipPath = Path().apply {
            addRoundRect(rect, 14f * unit, 14f * unit, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(thumb, Rect(0, 0, thumb.width, thumb.height), rect, Paint(Paint.FILTER_BITMAP_FLAG))

        val labelBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 11, 20, 26)
        }
        canvas.drawRect(rect.left, rect.bottom - 24f * unit, rect.right, rect.bottom, labelBg)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f * unit
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SCENE", rect.centerX(), rect.bottom - 7f * unit, labelPaint)
        canvas.restoreToCount(clipSave)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 107, 43)
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * unit
        }
        canvas.drawRoundRect(rect, 14f * unit, 14f * unit, border)
    }

    private fun drawBrandMark(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 31, 42) }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 212, 191)
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.20f
        }
        val pin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 107, 43) }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        canvas.drawCircle(cx, cy, radius, bg)
        canvas.drawCircle(cx, cy, radius * 0.84f, ring)
        canvas.drawCircle(cx, cy, radius * 0.42f, pin)
        canvas.drawCircle(cx, cy, radius * 0.16f, dot)
    }

    private fun drawMapTile(
        canvas: Canvas,
        rect: RectF,
        azimuthDegrees: Float,
        hasFix: Boolean,
        tileStyle: MapTileStyle,
        unit: Float
    ) {
        val mapBgColor = when (tileStyle) {
            MapTileStyle.RADAR_DARK -> Color.rgb(16, 34, 46)
            MapTileStyle.SATELLITE_GRID -> Color.rgb(18, 41, 34)
            MapTileStyle.LIGHT_CARTO -> Color.rgb(234, 240, 236)
        }
        val mapBorderColor = when (tileStyle) {
            MapTileStyle.RADAR_DARK -> Color.argb(120, 45, 212, 191)
            MapTileStyle.SATELLITE_GRID -> Color.argb(135, 52, 211, 153)
            MapTileStyle.LIGHT_CARTO -> Color.rgb(148, 163, 184)
        }

        val mapBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mapBgColor }
        val mapBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mapBorderColor
            style = Paint.Style.STROKE
            strokeWidth = 2f * unit
        }
        canvas.drawRoundRect(rect, 16f * unit, 16f * unit, mapBg)

        val clipSave = canvas.save()
        val clipPath = Path().apply {
            addRoundRect(rect, 16f * unit, 16f * unit, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        val cx = rect.centerX()
        val cy = rect.centerY()

        when (tileStyle) {
            MapTileStyle.RADAR_DARK -> {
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
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(75, 45, 212, 191)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f * unit
                }
                canvas.drawCircle(cx, cy, rect.width() * 0.34f, ringPaint)
                canvas.drawCircle(cx, cy, rect.width() * 0.18f, ringPaint)
            }

            MapTileStyle.SATELLITE_GRID -> {
                val contourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(75, 52, 211, 153)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.6f * unit
                }
                canvas.drawCircle(cx * 0.96f, cy * 0.96f, rect.width() * 0.42f, contourPaint)
                canvas.drawCircle(cx, cy, rect.width() * 0.28f, contourPaint)
                canvas.drawCircle(cx, cy, rect.width() * 0.16f, contourPaint)
                val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(55, 167, 243, 208)
                    strokeWidth = 1.2f * unit
                }
                canvas.drawLine(cx, rect.top, cx, rect.bottom, crossPaint)
                canvas.drawLine(rect.left, cy, rect.right, cy, crossPaint)
            }

            MapTileStyle.LIGHT_CARTO -> {
                val park = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(205, 231, 208) }
                canvas.drawRect(
                    rect.left + rect.width() * 0.08f,
                    rect.top + rect.height() * 0.10f,
                    rect.left + rect.width() * 0.42f,
                    rect.top + rect.height() * 0.38f,
                    park
                )
                val riverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(147, 197, 253)
                    style = Paint.Style.STROKE
                    strokeWidth = 10f * unit
                }
                val river = Path().apply {
                    moveTo(rect.left, rect.top + rect.height() * 0.78f)
                    quadTo(cx, rect.top + rect.height() * 0.56f, rect.right, rect.top + rect.height() * 0.72f)
                }
                canvas.drawPath(river, riverPaint)

                val minorRoad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    strokeWidth = 3f * unit
                }
                val majorRoad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(252, 211, 77)
                    strokeWidth = 4.5f * unit
                }
                canvas.drawLine(rect.left + rect.width() * 0.28f, rect.top, rect.left + rect.width() * 0.28f, rect.bottom, minorRoad)
                canvas.drawLine(rect.left, rect.top + rect.height() * 0.36f, rect.right, rect.top + rect.height() * 0.36f, minorRoad)
                canvas.drawLine(rect.left, rect.top + rect.height() * 0.62f, rect.right, rect.top + rect.height() * 0.25f, majorRoad)
                canvas.drawLine(rect.left + rect.width() * 0.64f, rect.top, rect.left + rect.width() * 0.56f, rect.bottom, majorRoad)
            }
        }

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (hasFix) Color.argb(55, 45, 212, 191) else Color.argb(45, 251, 191, 36)
        }
        canvas.drawCircle(cx, cy, rect.width() * 0.22f, haloPaint)

        val angleRad = Math.toRadians((azimuthDegrees - 90f).toDouble())
        val needleLen = rect.width() * 0.36f
        val nx = cx + (cos(angleRad) * needleLen).toFloat()
        val ny = cy + (sin(angleRad) * needleLen).toFloat()
        val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (tileStyle == MapTileStyle.LIGHT_CARTO) Color.rgb(15, 118, 110) else Color.rgb(45, 212, 191)
            strokeWidth = 2.6f * unit
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, nx, ny, needlePaint)

        val pinOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val pinInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 107, 43) }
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
            put("customNote", config.customNote.trim())
            put("stampStyle", config.stampStyle.name)
            put("mapTileStyle", config.mapTileStyle.name)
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
