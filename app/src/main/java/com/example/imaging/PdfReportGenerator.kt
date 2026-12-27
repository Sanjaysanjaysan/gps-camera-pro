package com.example.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.model.AppSettings
import com.example.model.CameraMode
import com.example.model.formatDate
import com.example.model.formatDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

sealed class PdfReportResult {
    data class Success(val pdfFile: File, val photoCount: Int) : PdfReportResult()
    data class Error(val message: String) : PdfReportResult()
}

/**
 * Generates clean A4 (595 x 842 pt) multi-page field documentation PDF reports locally.
 */
class PdfReportGenerator(private val context: Context) {

    private val reportsDir: File
        get() = File(context.filesDir, "reports").apply { if (!exists()) mkdirs() }

    suspend fun generateReport(
        photos: List<PhotoEntity>,
        project: ProjectEntity?,
        settings: AppSettings,
        reportTitle: String = "Field Photo Documentation Report"
    ): PdfReportResult = withContext(Dispatchers.IO) {
        if (photos.isEmpty()) {
            return@withContext PdfReportResult.Error("Select at least one photo to generate a PDF report.")
        }

        val pageWidth = 595 // A4 width in PostScript points (72 dpi)
        val pageHeight = 842 // A4 height in PostScript points
        val margin = 36f
        val contentWidth = pageWidth - margin * 2f

        val pdf = PdfDocument()
        try {
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas
            var cursorY = drawHeaderAndProjectSummary(
                canvas = canvas,
                pageWidth = pageWidth.toFloat(),
                margin = margin,
                contentWidth = contentWidth,
                reportTitle = reportTitle,
                project = project,
                photoCount = photos.size,
                settings = settings
            )

            val itemCardHeight = 166f
            val itemGap = 14f

            photos.forEachIndexed { index, photo ->
                if (cursorY + itemCardHeight > pageHeight - 48f) {
                    drawFooter(canvas, pageWidth.toFloat(), pageHeight.toFloat(), margin, pageNumber)
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    cursorY = drawContinuationHeader(canvas, pageWidth.toFloat(), margin, project?.name ?: reportTitle)
                }

                drawPhotoEntryCard(
                    canvas = canvas,
                    left = margin,
                    top = cursorY,
                    width = contentWidth,
                    height = itemCardHeight,
                    index = index + 1,
                    photo = photo,
                    settings = settings
                )
                cursorY += itemCardHeight + itemGap
            }

            drawFooter(canvas, pageWidth.toFloat(), pageHeight.toFloat(), margin, pageNumber)
            pdf.finishPage(page)

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeProj = (project?.name ?: "FieldReport")
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(24)
            val outputFile = File(reportsDir, "GPSCameraPro_${safeProj}_$stamp.pdf")
            FileOutputStream(outputFile).use { out ->
                pdf.writeTo(out)
            }
            PdfReportResult.Success(outputFile, photos.size)
        } catch (e: Exception) {
            PdfReportResult.Error("PDF generation failed: ${e.localizedMessage ?: "Unknown error"}")
        } finally {
            pdf.close()
        }
    }

    private fun drawHeaderAndProjectSummary(
        canvas: Canvas,
        pageWidth: Float,
        margin: Float,
        contentWidth: Float,
        reportTitle: String,
        project: ProjectEntity?,
        photoCount: Int,
        settings: AppSettings
    ): Float {
        // Deep charcoal architectural header banner
        val headerHeight = 82f
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        canvas.drawRect(0f, 0f, pageWidth, headerHeight, bannerPaint)

        // Subtle cobalt accent rule
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6") }
        canvas.drawRect(0f, headerHeight - 4f, pageWidth, headerHeight, accentPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#60A5FA")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("GPS CAMERA PRO  •  HD LOCATION DOCUMENTATION", margin, 28f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(project?.name?.ifBlank { reportTitle } ?: reportTitle, margin, 54f, titlePaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        val generatedStr = formatDateTime(System.currentTimeMillis(), settings.dateFormat, settings.timeFormat)
        canvas.drawText("Generated: $generatedStr", pageWidth - margin, 40f, metaPaint)
        canvas.drawText("Total Photos: $photoCount", pageWidth - margin, 56f, metaPaint)

        var y = headerHeight + 18f

        // Project information summary box when project is linked
        if (project != null) {
            val boxRect = RectF(margin, y, margin + contentWidth, y + 76f)
            val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(boxRect, 8f, 8f, boxBg)
            canvas.drawRoundRect(boxRect, 8f, 8f, boxStroke)

            val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val leftColX = margin + 12f
            val rightColX = margin + contentWidth * 0.52f

            canvas.drawText("Client / Org: ${project.clientOrOrganization.ifBlank { "—" }}", leftColX, y + 20f, labelP)
            canvas.drawText("Location: ${project.location.ifBlank { "—" }}", rightColX, y + 20f, labelP)
            canvas.drawText(
                "Start Date: ${formatDate(project.startDateMillis, settings.dateFormat)}",
                leftColX, y + 38f, valP
            )
            if (project.description.isNotBlank()) {
                canvas.drawText("Scope: ${project.description.take(72)}", leftColX, y + 54f, valP)
            }
            if (project.notes.isNotBlank()) {
                canvas.drawText("Notes: ${project.notes.take(80)}", leftColX, y + 68f, valP)
            }
            y += 90f
        }

        return y
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        pageWidth: Float,
        margin: Float,
        title: String
    ): Float {
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("GPS CAMERA PRO  —  $title", margin, 32f, headerPaint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        canvas.drawLine(margin, 40f, pageWidth - margin, 40f, linePaint)
        return 52f
    }

    private fun drawPhotoEntryCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        index: Int,
        photo: PhotoEntity,
        settings: AppSettings
    ) {
        val cardRect = RectF(left, top, left + width, top + height)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(cardRect, 8f, 8f, bgPaint)
        canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

        // Thumbnail frame on left
        val thumbPad = 10f
        val thumbW = 148f
        val thumbH = height - thumbPad * 2f
        val thumbRect = RectF(left + thumbPad, top + thumbPad, left + thumbPad + thumbW, top + thumbPad + thumbH)
        val thumbBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        canvas.drawRoundRect(thumbRect, 6f, 6f, thumbBg)

        val thumbPath = photo.stampedFilePath ?: photo.originalFilePath
        val thumbBitmap = thumbPath?.let { decodeSampledBitmap(it, 360, 360) }
        if (thumbBitmap != null) {
            drawBitmapCenterCrop(canvas, thumbBitmap, thumbRect)
            thumbBitmap.recycle()
        } else {
            val missingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Image unavailable", thumbRect.centerX(), thumbRect.centerY(), missingPaint)
        }

        // Metadata details column on right
        val textX = thumbRect.right + 14f
        val textWidth = (cardRect.right - textX - 10f).toInt().coerceAtLeast(120)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val modeLabel = CameraMode.fromName(photo.cameraMode).displayName
        val headerLine = "Photo #$index (Ref #${photo.photoNumber})  •  $modeLabel"
        var curY = top + 12f
        curY = drawWrappedLine(canvas, headerLine, titlePaint, textX, curY, textWidth, 1) + 4f

        val capturedStr = formatDateTime(photo.capturedAtMillis, settings.dateFormat, settings.timeFormat)
        curY = drawWrappedLine(canvas, "Captured: $capturedStr", mutedPaint, textX, curY, textWidth, 1) + 4f

        val coordLine = if (photo.hasVerifiedGps && photo.latitude != null && photo.longitude != null) {
            val acc = settings.distanceUnit.formatAccuracy(photo.accuracyMeters)
            String.format(Locale.US, "GPS: %.6f, %.6f  (%s)", photo.latitude, photo.longitude, acc)
        } else {
            "GPS: Location unavailable (No verified fix attached)"
        }
        curY = drawWrappedLine(canvas, coordLine, monoPaint, textX, curY, textWidth, 1) + 4f

        val addressLine = photo.fullAddress?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(photo.localityOrVillage, photo.cityOrDistrict, photo.state, photo.country)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
                .ifBlank { "Address unavailable" }
        curY = drawWrappedLine(canvas, "Address: $addressLine", bodyPaint, textX, curY, textWidth, 2) + 4f

        if (photo.hasVerifiedGps && photo.latitude != null && photo.longitude != null) {
            val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", photo.latitude, photo.longitude)
            curY = drawWrappedLine(canvas, "Maps: $mapsUrl", mutedPaint, textX, curY, textWidth, 1) + 4f
        }

        val extraParts = listOfNotNull(
            photo.siteName.takeIf { it.isNotBlank() }?.let { "Site: $it" },
            photo.inspectionCategory.takeIf { it.isNotBlank() }?.let { "Category: $it" },
            photo.cropName.takeIf { it.isNotBlank() }?.let { "Crop: $it" }
        )
        if (extraParts.isNotEmpty() && curY < cardRect.bottom - 24f) {
            curY = drawWrappedLine(canvas, extraParts.joinToString("  •  "), bodyPaint, textX, curY, textWidth, 1) + 3f
        }

        if (photo.notes.isNotBlank() && curY < cardRect.bottom - 14f) {
            drawWrappedLine(canvas, "Notes: ${photo.notes}", bodyPaint, textX, curY, textWidth, 2)
        }
    }

    private fun drawWrappedLine(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        maxLines: Int
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun drawFooter(canvas: Canvas, pageWidth: Float, pageHeight: Float, margin: Float, pageNumber: Int) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }
        canvas.drawLine(margin, pageHeight - 34f, pageWidth - margin, pageHeight - 34f, linePaint)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Generated locally by GPS Camera Pro — Verified Field Documentation", margin, pageHeight - 18f, footerPaint)
        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber", pageWidth - margin, pageHeight - 18f, footerPaint)
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var inSampleSize = 1
            if (bounds.outHeight > reqHeight || bounds.outWidth > reqWidth) {
                val halfH = bounds.outHeight / 2
                val halfW = bounds.outWidth / 2
                while ((halfH / inSampleSize) >= reqHeight && (halfW / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2
                }
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            })
        }.getOrNull()
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bitmap: Bitmap, dst: RectF) {
        val srcAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
        val dstAspect = dst.width() / dst.height().coerceAtLeast(1f)
        val srcRect = if (srcAspect > dstAspect) {
            val scaledW = (bitmap.height * dstAspect).toInt()
            val xOff = (bitmap.width - scaledW) / 2
            Rect(xOff, 0, xOff + scaledW, bitmap.height)
        } else {
            val scaledH = (bitmap.width / dstAspect).toInt()
            val yOff = (bitmap.height - scaledH) / 2
            Rect(0, yOff, bitmap.width, yOff + scaledH)
        }
        canvas.drawBitmap(bitmap, srcRect, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }
}
