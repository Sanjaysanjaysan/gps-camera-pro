package com.example.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.model.AppSettings
import com.example.model.CameraMode
import com.example.model.CaptureFieldMetadata
import com.example.model.GpsLocationState
import com.example.model.WatermarkConfig
import com.example.model.WatermarkPosition
import com.example.model.WatermarkTemplate
import com.example.model.WatermarkTheme
import com.example.model.formatDate
import com.example.model.formatTime
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders high-resolution native Canvas GPS watermarks onto a separate copy of the captured image.
 * Supports 6 distinct professional templates, 4 corner positions, proportional scaling, automatic
 * text wrapping with strict boundary clamping, optional scannable Google Maps QR codes, custom logo,
 * and a professional Location Information Card (no API key or fake map images required).
 */
object WatermarkRenderer {

    data class StampInput(
        val location: GpsLocationState,
        val metadata: CaptureFieldMetadata,
        val settings: AppSettings,
        val capturedAtMillis: Long
    )

    fun renderStampedBitmap(
        source: Bitmap,
        input: StampInput
    ): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        drawWatermarkOnCanvas(
            canvas = Canvas(output),
            imageWidth = output.width.toFloat(),
            imageHeight = output.height.toFloat(),
            input = input
        )
        return output
    }

    fun drawWatermarkOnCanvas(
        canvas: Canvas,
        imageWidth: Float,
        imageHeight: Float,
        input: StampInput
    ) {
        val config = input.settings.watermarkConfig
        val shortEdge = min(imageWidth, imageHeight).coerceAtLeast(320f)
        val unit = (shortEdge / 1080f) * config.fontScale.coerceIn(0.75f, 1.4f)
        val margin = (shortEdge * 0.032f).coerceIn(14f, imageWidth * 0.08f)

        val maxCardWidth = (imageWidth - margin * 2f).coerceAtLeast(200f)
        val targetWidthRatio = when (config.template) {
            WatermarkTemplate.MINIMAL_LOCATION -> 0.72f
            WatermarkTemplate.TRAVEL_PHOTOGRAPHY -> 0.78f
            WatermarkTemplate.CLASSIC_GPS -> 0.88f
            WatermarkTemplate.MAP_CARD_GPS -> 0.94f
            WatermarkTemplate.PROFESSIONAL_FIELD -> 0.94f
            WatermarkTemplate.CONSTRUCTION_SITE -> 0.94f
        }
        val cardWidth = min(maxCardWidth, max(imageWidth * targetWidthRatio, min(maxCardWidth, 420f * unit)))

        val palette = resolvePalette(config)
        val padding = 22f * unit
        val cornerRadius = when (config.template) {
            WatermarkTemplate.CONSTRUCTION_SITE -> 10f * unit
            WatermarkTemplate.MINIMAL_LOCATION -> 26f * unit
            else -> 18f * unit
        }

        // Load optional custom logo safely
        val customLogo: Bitmap? = config.customLogoPath
            ?.takeIf { it.isNotBlank() && File(it).exists() }
            ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }

        // Optional QR code bitmap encoding the real clickable Google Maps URL
        val mapsUrl = input.location.googleMapsUrl()
        val qrSizePx = (118f * unit).roundToInt().coerceIn(64, (cardWidth * 0.25f).roundToInt().coerceAtLeast(64))
        val qrBitmap: Bitmap? = if (config.showQrCode && mapsUrl != null) {
            generateQrBitmap(mapsUrl, qrSizePx)
        } else null

        // Determine whether to include the professional Location Information Card side panel
        val includeInfoCardPanel = config.showMapCard &&
            (config.template == WatermarkTemplate.MAP_CARD_GPS ||
                config.template == WatermarkTemplate.CLASSIC_GPS ||
                config.template == WatermarkTemplate.PROFESSIONAL_FIELD ||
                config.template == WatermarkTemplate.CONSTRUCTION_SITE)

        val sidePanelWidth = if (includeInfoCardPanel) {
            min(cardWidth * 0.30f, 220f * unit).coerceAtLeast(110f * unit)
        } else 0f
        val sideGap = if (includeInfoCardPanel) 18f * unit else 0f
        val qrBlockWidth = if (qrBitmap != null) qrSizePx + 14f * unit else 0f
        val textAvailableWidth = (cardWidth - padding * 2f - sidePanelWidth - sideGap - qrBlockWidth)
            .roundToInt()
            .coerceAtLeast(120)

        // Build styled lines tailored to each of the 6 templates
        val lines = buildTemplateLines(input, config)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.titleColor
            textSize = 26f * unit
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            alpha = palette.contentAlpha
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
            textSize = 20f * unit
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            alpha = palette.contentAlpha
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.bodyColor
            textSize = 20f * unit
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            alpha = palette.contentAlpha
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.monoColor
            textSize = 19f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            alpha = palette.contentAlpha
        }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.mutedColor
            textSize = 16.5f * unit
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            alpha = palette.contentAlpha
        }

        val layouts = lines.map { line ->
            val paint = when (line.style) {
                LineStyle.TITLE -> titlePaint
                LineStyle.ACCENT_BADGE -> subtitlePaint
                LineStyle.MONO -> monoPaint
                LineStyle.MUTED -> smallPaint
                LineStyle.BODY -> bodyPaint
            }
            val layout = StaticLayout.Builder
                .obtain(line.text, 0, line.text.length, paint, textAvailableWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f * unit, 1.05f)
                .setIncludePad(false)
                .build()
            line to layout
        }

        val logoRowHeight = if (customLogo != null) 34f * unit + 8f * unit else 0f
        val lineSpacing = 6f * unit
        val totalTextHeight = logoRowHeight + layouts.sumOf { it.second.height.toDouble() }.toFloat() +
            (layouts.size - 1).coerceAtLeast(0) * lineSpacing

        val minPanelHeight = if (includeInfoCardPanel) 148f * unit else 0f
        val qrMinHeight = if (qrBitmap != null) qrSizePx.toFloat() + 18f * unit else 0f
        val rawCardHeight = max(max(totalTextHeight, minPanelHeight), qrMinHeight) + padding * 2f
        val maxAllowedHeight = imageHeight - margin * 2f
        val cardHeight = min(rawCardHeight, maxAllowedHeight)

        // Position card in requested corner while clamping strictly inside image boundaries
        val left = when (config.position) {
            WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.TOP_LEFT -> margin
            WatermarkPosition.BOTTOM_RIGHT, WatermarkPosition.TOP_RIGHT ->
                (imageWidth - margin - cardWidth).coerceAtLeast(margin)
        }
        val top = when (config.position) {
            WatermarkPosition.TOP_LEFT, WatermarkPosition.TOP_RIGHT -> margin
            WatermarkPosition.BOTTOM_LEFT, WatermarkPosition.BOTTOM_RIGHT ->
                (imageHeight - margin - cardHeight).coerceAtLeast(margin)
        }
        val cardRect = RectF(left, top, left + cardWidth, top + cardHeight)

        // Save canvas state and clip to card bounds to guarantee zero overflow
        val saveCount = canvas.save()

        // Card background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.backgroundColor
            alpha = (config.backgroundAlpha.coerceIn(0.15f, 0.95f) * config.opacity * 255f).roundToInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)

        // Crisp subtle border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.borderColor
            alpha = (config.opacity * 170f).roundToInt()
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, 2f * unit)
        }
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)

        // Template-specific accent bar (left stripe for Field/Construction, top accent for Travel)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
            alpha = palette.contentAlpha
            style = Paint.Style.FILL
        }
        when (config.template) {
            WatermarkTemplate.CONSTRUCTION_SITE, WatermarkTemplate.PROFESSIONAL_FIELD -> {
                val stripeRect = RectF(cardRect.left, cardRect.top, cardRect.left + 8f * unit, cardRect.bottom)
                canvas.drawRoundRect(stripeRect, 4f * unit, 4f * unit, accentPaint)
            }
            WatermarkTemplate.TRAVEL_PHOTOGRAPHY -> {
                val topBar = RectF(
                    cardRect.left + padding,
                    cardRect.top + 8f * unit,
                    cardRect.left + padding + 64f * unit,
                    cardRect.top + 12f * unit
                )
                canvas.drawRoundRect(topBar, 2f * unit, 2f * unit, accentPaint)
            }
            else -> Unit
        }

        // Clip interior to guarantee text and decorations never escape card bounds
        val clipPath = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        var contentStartX = cardRect.left + padding
        if (config.template == WatermarkTemplate.CONSTRUCTION_SITE ||
            config.template == WatermarkTemplate.PROFESSIONAL_FIELD
        ) {
            contentStartX += 6f * unit
        }

        // Draw Professional Location Information Card on left side (no fake map image!)
        if (includeInfoCardPanel) {
            val panelRect = RectF(
                contentStartX,
                cardRect.top + padding,
                contentStartX + sidePanelWidth,
                cardRect.bottom - padding
            )
            drawLocationInfoCard(
                canvas = canvas,
                rect = panelRect,
                location = input.location,
                unit = unit,
                palette = palette,
                distanceUnit = input.settings.distanceUnit
            )
            contentStartX = panelRect.right + sideGap
        }

        // Draw optional custom logo above text
        var cursorY = cardRect.top + padding
        if (customLogo != null) {
            val logoH = 32f * unit
            val aspect = customLogo.width.toFloat() / customLogo.height.coerceAtLeast(1).toFloat()
            val logoW = (logoH * aspect).coerceAtMost(textAvailableWidth * 0.45f)
            val dst = RectF(contentStartX, cursorY, contentStartX + logoW, cursorY + logoH)
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = palette.contentAlpha
            }
            canvas.drawBitmap(customLogo, null, dst, logoPaint)
            cursorY += logoH + 8f * unit
        }

        // Draw wrapped text layouts
        for ((_, layout) in layouts) {
            if (cursorY + 8f * unit > cardRect.bottom - padding) break
            canvas.save()
            canvas.translate(contentStartX, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + lineSpacing
        }

        // Draw optional QR code on right side
        if (qrBitmap != null) {
            val qrLeft = cardRect.right - padding - qrSizePx
            val qrTop = cardRect.top + (cardHeight - qrSizePx) / 2f
            val qrBgRect = RectF(qrLeft - 5f * unit, qrTop - 5f * unit, qrLeft + qrSizePx + 5f * unit, qrTop + qrSizePx + 5f * unit)
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                alpha = palette.contentAlpha
            }
            canvas.drawRoundRect(qrBgRect, 8f * unit, 8f * unit, whitePaint)
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = palette.contentAlpha }
            canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, qrTop, qrLeft + qrSizePx, qrTop + qrSizePx), bmpPaint)
        }

        canvas.restoreToCount(saveCount)
    }

    /**
     * Draws a clean, professional GPS Location Information Card showing pin emblem,
     * lock badge, coordinates, and region summary — NEVER a fake road map!
     */
    private fun drawLocationInfoCard(
        canvas: Canvas,
        rect: RectF,
        location: GpsLocationState,
        unit: Float,
        palette: StampPalette,
        distanceUnit: com.example.model.DistanceUnit
    ) {
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.subCardBackground
            alpha = palette.contentAlpha
            style = Paint.Style.FILL
        }
        val radius = 12f * unit
        canvas.drawRoundRect(rect, radius, radius, cardBg)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
            alpha = (palette.contentAlpha * 0.55f).roundToInt()
            style = Paint.Style.STROKE
            strokeWidth = max(1.2f, 1.6f * unit)
        }
        canvas.drawRoundRect(rect, radius, radius, border)

        // Subtle precision telemetry reticle rings (not a fake road map — pure GPS coordinate emblem)
        val cx = rect.centerX()
        val pinCenterY = rect.top + rect.height() * 0.34f
        val ringRadius = min(rect.width(), rect.height()) * 0.22f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentColor
            alpha = (palette.contentAlpha * 0.26f).roundToInt()
            style = Paint.Style.STROKE
            strokeWidth = max(1f, 1.5f * unit)
        }
        canvas.drawCircle(cx, pinCenterY, ringRadius * 1.35f, ringPaint)
        canvas.drawCircle(cx, pinCenterY, ringRadius * 0.85f, ringPaint)

        // GPS location pin emblem
        val pinFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (location.hasValidCoordinates) palette.accentColor else Color.parseColor("#EF4444")
            alpha = palette.contentAlpha
            style = Paint.Style.FILL
        }
        val pinR = (13f * unit).coerceAtMost(rect.width() * 0.14f)
        val pinPath = Path().apply {
            moveTo(cx, pinCenterY + pinR * 1.5f)
            cubicTo(
                cx - pinR * 1.3f, pinCenterY + pinR * 0.2f,
                cx - pinR * 1.15f, pinCenterY - pinR * 1.15f,
                cx, pinCenterY - pinR * 1.15f
            )
            cubicTo(
                cx + pinR * 1.15f, pinCenterY - pinR * 1.15f,
                cx + pinR * 1.3f, pinCenterY + pinR * 0.2f,
                cx, pinCenterY + pinR * 1.5f
            )
            close()
        }
        canvas.drawPath(pinPath, pinFill)
        val pinHole = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.subCardBackground
            alpha = palette.contentAlpha
        }
        canvas.drawCircle(cx, pinCenterY - pinR * 0.15f, pinR * 0.42f, pinHole)

        // Telemetry labels inside Location Information Card
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (location.hasValidCoordinates) {
                if (location.isFreshFix) Color.parseColor("#22C55E") else Color.parseColor("#F59E0B")
            } else {
                Color.parseColor("#EF4444")
            }
            textSize = 13.5f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            alpha = palette.contentAlpha
        }
        val statusLabel = when {
            location.hasValidCoordinates && location.isFreshFix -> "GPS VERIFIED"
            location.hasValidCoordinates -> "LAST KNOWN FIX"
            else -> "NO GPS FIX"
        }
        val labelY = pinCenterY + pinR * 2.5f
        canvas.drawText(statusLabel, cx, labelY, badgePaint)

        val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.titleColor
            textSize = 13f * unit
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            alpha = palette.contentAlpha
        }
        if (location.hasValidCoordinates) {
            val latShort = String.format(Locale.US, "%.4f°", location.latitude)
            val lngShort = String.format(Locale.US, "%.4f°", location.longitude)
            if (labelY + 18f * unit < rect.bottom - 8f * unit) {
                canvas.drawText("$latShort, $lngShort", cx, labelY + 18f * unit, coordPaint)
            }
            val accText = location.accuracyMeters?.let { distanceUnit.formatAccuracy(it) }
            if (accText != null && labelY + 35f * unit < rect.bottom - 6f * unit) {
                coordPaint.color = palette.mutedColor
                coordPaint.textSize = 12f * unit
                canvas.drawText(accText, cx, labelY + 35f * unit, coordPaint)
            }
        } else if (labelY + 18f * unit < rect.bottom - 8f * unit) {
            coordPaint.color = palette.mutedColor
            canvas.drawText("Location Info", cx, labelY + 18f * unit, coordPaint)
        }
    }

    private enum class LineStyle { TITLE, ACCENT_BADGE, BODY, MONO, MUTED }
    private data class StyledLine(val text: String, val style: LineStyle)

    private fun buildTemplateLines(input: StampInput, config: WatermarkConfig): List<StyledLine> {
        val loc = input.location
        val meta = input.metadata
        val settings = input.settings
        val dateStr = formatDate(input.capturedAtMillis, settings.dateFormat)
        val timeStr = formatTime(input.capturedAtMillis, settings.timeFormat)
        val title = meta.customTitle.ifBlank { config.customTitle }.ifBlank { "GPS CAMERA PRO" }
        val company = meta.companyName.ifBlank { config.companyName }
        val accuracyStr = settings.distanceUnit.formatAccuracy(loc.accuracyMeters)
        val fixBadge = when {
            !loc.hasValidCoordinates -> "UNVERIFIED — LOCATION UNAVAILABLE"
            loc.isFreshFix -> "VERIFIED GPS FIX"
            else -> "LAST KNOWN GPS FIX"
        }

        val list = mutableListOf<StyledLine>()

        when (config.template) {
            WatermarkTemplate.CLASSIC_GPS -> {
                list += StyledLine(title.uppercase(Locale.getDefault()), LineStyle.TITLE)
                if (company.isNotBlank()) list += StyledLine(company, LineStyle.ACCENT_BADGE)
                if (config.showAddress) {
                    list += StyledLine(loc.conciseLocationLine(), LineStyle.BODY)
                }
                if (loc.hasValidCoordinates) {
                    list += StyledLine("Latitude:  ${loc.formattedLatitude()}", LineStyle.MONO)
                    list += StyledLine("Longitude: ${loc.formattedLongitude()}", LineStyle.MONO)
                } else {
                    list += StyledLine("Location unavailable (No verified GPS fix)", LineStyle.ACCENT_BADGE)
                }
                if (config.showDateTime) {
                    list += StyledLine("Date: $dateStr   Time: $timeStr", LineStyle.MONO)
                }
                if (config.showAccuracy && loc.hasValidCoordinates) {
                    list += StyledLine("Accuracy: $accuracyStr  •  $fixBadge", LineStyle.MUTED)
                }
                appendOptionalMetadata(list, meta, loc, config)
            }

            WatermarkTemplate.PROFESSIONAL_FIELD -> {
                val header = if (meta.projectName.isNotBlank()) {
                    "${meta.projectName.uppercase(Locale.getDefault())}  #${meta.photoNumber}"
                } else {
                    "$title  •  FIELD REPORT #${meta.photoNumber}"
                }
                list += StyledLine(header, LineStyle.TITLE)
                val subParts = listOfNotNull(
                    company.takeIf { it.isNotBlank() },
                    meta.siteName.takeIf { it.isNotBlank() }?.let { "Site: $it" },
                    meta.cameraMode.displayName
                )
                if (subParts.isNotEmpty()) list += StyledLine(subParts.joinToString("  |  "), LineStyle.ACCENT_BADGE)
                if (config.showAddress) list += StyledLine(loc.conciseLocationLine(), LineStyle.BODY)
                if (loc.hasValidCoordinates) {
                    list += StyledLine("LAT ${loc.formattedLatitude()}   LNG ${loc.formattedLongitude()}", LineStyle.MONO)
                } else {
                    list += StyledLine("GPS: Location unavailable (No verified fix)", LineStyle.ACCENT_BADGE)
                }
                if (config.showDateTime) {
                    val accPart = if (config.showAccuracy && loc.hasValidCoordinates) "  |  ACC $accuracyStr" else ""
                    list += StyledLine("$dateStr  $timeStr$accPart", LineStyle.MONO)
                }
                if (meta.notes.isNotBlank()) list += StyledLine("Notes: ${meta.notes}", LineStyle.BODY)
                if (config.showMapsLink && loc.googleMapsUrl() != null) {
                    list += StyledLine(loc.googleMapsUrl()!!, LineStyle.MUTED)
                }
            }

            WatermarkTemplate.MINIMAL_LOCATION -> {
                val place = listOfNotNull(
                    loc.localityOrVillage?.takeIf { it.isNotBlank() },
                    loc.cityOrDistrict?.takeIf { it.isNotBlank() && it != loc.localityOrVillage },
                    loc.country?.takeIf { it.isNotBlank() }
                ).joinToString(", ").ifBlank { loc.conciseLocationLine() }
                list += StyledLine(place, LineStyle.TITLE)
                if (loc.hasValidCoordinates) {
                    list += StyledLine("${loc.decimalCoordinates()}  •  $accuracyStr", LineStyle.MONO)
                } else {
                    list += StyledLine("No verified GPS fix attached", LineStyle.ACCENT_BADGE)
                }
                if (config.showDateTime) {
                    list += StyledLine("$dateStr  •  $timeStr  •  $title", LineStyle.MUTED)
                }
                if (config.showMapsLink && loc.googleMapsUrl() != null) {
                    list += StyledLine(loc.googleMapsUrl()!!, LineStyle.MUTED)
                }
            }

            WatermarkTemplate.MAP_CARD_GPS -> {
                list += StyledLine(title.uppercase(Locale.getDefault()), LineStyle.TITLE)
                if (config.showAddress) {
                    list += StyledLine(loc.conciseLocationLine(), LineStyle.BODY)
                    val regionParts = listOfNotNull(
                        loc.cityOrDistrict?.takeIf { it.isNotBlank() },
                        loc.state?.takeIf { it.isNotBlank() },
                        loc.postalCode?.takeIf { it.isNotBlank() },
                        loc.country?.takeIf { it.isNotBlank() }
                    ).distinct()
                    if (regionParts.isNotEmpty() && loc.fullAddress == null) {
                        list += StyledLine(regionParts.joinToString(", "), LineStyle.MUTED)
                    }
                }
                if (loc.hasValidCoordinates) {
                    list += StyledLine("Lat: ${loc.formattedLatitude()}  |  Lng: ${loc.formattedLongitude()}", LineStyle.MONO)
                } else {
                    list += StyledLine("Location unavailable — No verified GPS fix", LineStyle.ACCENT_BADGE)
                }
                if (config.showDateTime) {
                    list += StyledLine("$dateStr  $timeStr", LineStyle.MONO)
                }
                if (config.showAccuracy && loc.hasValidCoordinates) {
                    list += StyledLine("Accuracy: $accuracyStr  ($fixBadge)", LineStyle.MUTED)
                }
                appendOptionalMetadata(list, meta, loc, config)
            }

            WatermarkTemplate.CONSTRUCTION_SITE -> {
                val badge = listOfNotNull(
                    "SITE INSPECTION #${meta.photoNumber}",
                    meta.inspectionCategory.takeIf { it.isNotBlank() }?.uppercase(Locale.getDefault())
                ).joinToString("  •  ")
                list += StyledLine(badge, LineStyle.ACCENT_BADGE)
                val projTitle = meta.projectName.ifBlank { title }
                list += StyledLine(projTitle, LineStyle.TITLE)
                val locLine = listOfNotNull(
                    meta.siteName.takeIf { it.isNotBlank() }?.let { "Structure/Site: $it" },
                    company.takeIf { it.isNotBlank() }
                ).joinToString("  |  ")
                if (locLine.isNotBlank()) list += StyledLine(locLine, LineStyle.BODY)
                if (config.showAddress) list += StyledLine(loc.conciseLocationLine(), LineStyle.BODY)
                if (loc.hasValidCoordinates) {
                    list += StyledLine("GPS ${loc.decimalCoordinates()}   ACC $accuracyStr", LineStyle.MONO)
                } else {
                    list += StyledLine("GPS UNAVAILABLE — UNVERIFIED LOCATION", LineStyle.ACCENT_BADGE)
                }
                if (config.showDateTime) list += StyledLine("CAPTURED $dateStr  $timeStr", LineStyle.MONO)
                if (meta.notes.isNotBlank()) list += StyledLine("Progress: ${meta.notes}", LineStyle.BODY)
                if (config.showMapsLink && loc.googleMapsUrl() != null) {
                    list += StyledLine(loc.googleMapsUrl()!!, LineStyle.MUTED)
                }
            }

            WatermarkTemplate.TRAVEL_PHOTOGRAPHY -> {
                val heading = listOfNotNull(
                    loc.cityOrDistrict?.takeIf { it.isNotBlank() } ?: loc.localityOrVillage?.takeIf { it.isNotBlank() },
                    loc.country?.takeIf { it.isNotBlank() }
                ).joinToString(", ").ifBlank { title }
                list += StyledLine(heading, LineStyle.TITLE)
                if (config.showAddress && !loc.fullAddress.isNullOrBlank()) {
                    list += StyledLine(loc.fullAddress, LineStyle.BODY)
                }
                if (loc.hasValidCoordinates) {
                    list += StyledLine("${loc.formattedLatitude()}  •  ${loc.formattedLongitude()}", LineStyle.MONO)
                } else {
                    list += StyledLine("Location unavailable", LineStyle.ACCENT_BADGE)
                }
                if (config.showDateTime) {
                    val acc = if (config.showAccuracy && loc.hasValidCoordinates) "  •  $accuracyStr" else ""
                    list += StyledLine("$dateStr  •  $timeStr$acc", LineStyle.MUTED)
                }
                if (meta.notes.isNotBlank()) list += StyledLine(meta.notes, LineStyle.BODY)
                if (config.showMapsLink && loc.googleMapsUrl() != null) {
                    list += StyledLine(loc.googleMapsUrl()!!, LineStyle.MUTED)
                }
            }
        }

        return list
    }

    private fun appendOptionalMetadata(
        list: MutableList<StyledLine>,
        meta: CaptureFieldMetadata,
        loc: GpsLocationState,
        config: WatermarkConfig
    ) {
        val metaParts = mutableListOf<String>()
        if (meta.projectName.isNotBlank()) metaParts += "Project: ${meta.projectName}"
        if (meta.siteName.isNotBlank()) {
            val label = if (meta.cameraMode == CameraMode.AGRICULTURE) "Farm/Field" else "Site"
            metaParts += "$label: ${meta.siteName}"
        }
        if (meta.villageName.isNotBlank()) metaParts += "Village: ${meta.villageName}"
        if (meta.cropName.isNotBlank()) metaParts += "Crop: ${meta.cropName}"
        if (meta.inspectionCategory.isNotBlank()) metaParts += "Category: ${meta.inspectionCategory}"
        if (meta.cameraMode != CameraMode.PERSONAL) metaParts += "Photo #${meta.photoNumber}"
        if (metaParts.isNotEmpty()) {
            list += StyledLine(metaParts.joinToString("  •  "), LineStyle.BODY)
        }
        if (meta.notes.isNotBlank()) {
            list += StyledLine("Note: ${meta.notes}", LineStyle.MUTED)
        }
        if (config.showMapsLink && loc.googleMapsUrl() != null) {
            list += StyledLine(loc.googleMapsUrl()!!, LineStyle.MUTED)
        }
    }

    private data class StampPalette(
        val backgroundColor: Int,
        val subCardBackground: Int,
        val borderColor: Int,
        val titleColor: Int,
        val bodyColor: Int,
        val monoColor: Int,
        val mutedColor: Int,
        val accentColor: Int,
        val contentAlpha: Int
    )

    private fun resolvePalette(config: WatermarkConfig): StampPalette {
        val alpha = (config.opacity.coerceIn(0.35f, 1.0f) * 255f).roundToInt()
        return when (config.theme) {
            WatermarkTheme.DARK -> StampPalette(
                backgroundColor = Color.parseColor("#0D1117"),
                subCardBackground = Color.parseColor("#161E29"),
                borderColor = Color.parseColor("#3B82F6"),
                titleColor = Color.parseColor("#F8FAFC"),
                bodyColor = Color.parseColor("#E2E8F0"),
                monoColor = Color.parseColor("#93C5FD"),
                mutedColor = Color.parseColor("#94A3B8"),
                accentColor = Color.parseColor("#3B82F6"),
                contentAlpha = alpha
            )
            WatermarkTheme.LIGHT -> StampPalette(
                backgroundColor = Color.parseColor("#F8FAFC"),
                subCardBackground = Color.parseColor("#E2E8F0"),
                borderColor = Color.parseColor("#2563EB"),
                titleColor = Color.parseColor("#0F172A"),
                bodyColor = Color.parseColor("#1E293B"),
                monoColor = Color.parseColor("#1D4ED8"),
                mutedColor = Color.parseColor("#475569"),
                accentColor = Color.parseColor("#2563EB"),
                contentAlpha = alpha
            )
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }
}
