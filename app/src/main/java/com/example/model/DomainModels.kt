package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CameraMode(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val suggestedTemplate: WatermarkTemplate
) {
    PERSONAL(
        displayName = "Personal",
        shortLabel = "Personal",
        subtitle = "Clean travel & everyday GPS stamp",
        suggestedTemplate = WatermarkTemplate.TRAVEL_PHOTOGRAPHY
    ),
    FIELD_WORK(
        displayName = "Field Work",
        shortLabel = "Field",
        subtitle = "Project, site, notes & photo numbering",
        suggestedTemplate = WatermarkTemplate.PROFESSIONAL_FIELD
    ),
    CONSTRUCTION(
        displayName = "Construction",
        shortLabel = "Construct",
        subtitle = "Site progress, inspection category & accuracy",
        suggestedTemplate = WatermarkTemplate.CONSTRUCTION_SITE
    ),
    AGRICULTURE(
        displayName = "Agriculture",
        shortLabel = "Agri",
        subtitle = "Farm, village, crop & field survey notes",
        suggestedTemplate = WatermarkTemplate.MAP_CARD_GPS
    );

    companion object {
        fun fromName(name: String?): CameraMode =
            entries.firstOrNull { it.name == name } ?: PERSONAL
    }
}

enum class WatermarkTemplate(
    val displayName: String,
    val description: String
) {
    CLASSIC_GPS(
        displayName = "Classic GPS Stamp",
        description = "Standard address, coordinates, date, time and accuracy"
    ),
    PROFESSIONAL_FIELD(
        displayName = "Professional Field Report",
        description = "Structured inspection header with project, site, photo # and notes"
    ),
    MINIMAL_LOCATION(
        displayName = "Minimal Location Stamp",
        description = "Sleek compact glass pill with coordinates, locality and time"
    ),
    MAP_CARD_GPS(
        displayName = "Map Card GPS",
        description = "Split card featuring location map preview beside full telemetry"
    ),
    CONSTRUCTION_SITE(
        displayName = "Construction Site Report",
        description = "High-contrast technical blueprint banner with inspection specs"
    ),
    TRAVEL_PHOTOGRAPHY(
        displayName = "Travel Photography",
        description = "Editorial location badge highlighting place, coordinates and date"
    );

    companion object {
        fun fromName(name: String?): WatermarkTemplate =
            entries.firstOrNull { it.name == name } ?: CLASSIC_GPS
    }
}

enum class WatermarkPosition(val displayName: String) {
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right"),
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right");

    companion object {
        fun fromName(name: String?): WatermarkPosition =
            entries.firstOrNull { it.name == name } ?: BOTTOM_LEFT
    }
}

enum class WatermarkTheme(val displayName: String) {
    DARK("Dark Charcoal"),
    LIGHT("Crisp White");

    companion object {
        fun fromName(name: String?): WatermarkTheme =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

enum class FlashPreference(val displayName: String) {
    AUTO("Auto"),
    ON("On"),
    OFF("Off");

    fun next(): FlashPreference = when (this) {
        AUTO -> ON
        ON -> OFF
        OFF -> AUTO
    }

    companion object {
        fun fromName(name: String?): FlashPreference =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class CameraLensPreference(val displayName: String) {
    BACK("Rear Camera"),
    FRONT("Front Camera");

    fun toggle(): CameraLensPreference = if (this == BACK) FRONT else BACK

    companion object {
        fun fromName(name: String?): CameraLensPreference =
            entries.firstOrNull { it.name == name } ?: BACK
    }
}

enum class PhotoResolutionPreset(
    val displayName: String,
    val shortLabel: String,
    val targetWidth: Int?,
    val targetHeight: Int?
) {
    MAX_AVAILABLE("Maximum Device HD", "MAX", null, null),
    UHD_4K("Ultra HD (4032 x 3024)", "12MP", 4032, 3024),
    QHD_2K("High (2560 x 1920)", "5MP", 2560, 1920),
    FHD_1080P("Standard HD (1920 x 1440)", "HD", 1920, 1440);

    companion object {
        fun fromName(name: String?): PhotoResolutionPreset =
            entries.firstOrNull { it.name == name } ?: MAX_AVAILABLE
    }
}

enum class DateFormatOption(val displayName: String, val pattern: String) {
    DD_MM_YYYY("DD-MM-YYYY", "dd-MM-yyyy"),
    YYYY_MM_DD("YYYY-MM-DD", "yyyy-MM-dd"),
    MM_DD_YYYY("MM-DD-YYYY", "MM-dd-yyyy"),
    DD_MMM_YYYY("DD MMM YYYY", "dd MMM yyyy");

    companion object {
        fun fromName(name: String?): DateFormatOption =
            entries.firstOrNull { it.name == name } ?: DD_MM_YYYY
    }
}

enum class TimeFormatOption(val displayName: String, val pattern: String) {
    H24("24-Hour (HH:MM:SS)", "HH:mm:ss"),
    H12("12-Hour (hh:mm:ss AM/PM)", "hh:mm:ss a");

    companion object {
        fun fromName(name: String?): TimeFormatOption =
            entries.firstOrNull { it.name == name } ?: H24
    }
}

enum class DistanceUnit(val displayName: String, val shortUnit: String) {
    METRES("Metres (m)", "m"),
    KILOMETRES("Kilometres (km)", "km");

    fun formatAccuracy(accuracyMeters: Float?): String {
        if (accuracyMeters == null || accuracyMeters < 0f) return "Unavailable"
        return when (this) {
            METRES -> String.format(Locale.US, "± %.1f m", accuracyMeters)
            KILOMETRES -> if (accuracyMeters >= 1000f) {
                String.format(Locale.US, "± %.2f km", accuracyMeters / 1000f)
            } else {
                String.format(Locale.US, "± %.3f km (%.0f m)", accuracyMeters / 1000f, accuracyMeters)
            }
        }
    }

    companion object {
        fun fromName(name: String?): DistanceUnit =
            entries.firstOrNull { it.name == name } ?: METRES
    }
}

enum class GpsSignalStatus {
    LOCKED,
    LAST_KNOWN,
    ACQUIRING,
    DISABLED,
    PERMISSION_DENIED,
    UNAVAILABLE
}

data class GpsLocationState(
    val status: GpsSignalStatus = GpsSignalStatus.ACQUIRING,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val locationTimestampMillis: Long? = null,
    val isFreshFix: Boolean = false,
    val fullAddress: String? = null,
    val streetAddress: String? = null,
    val localityOrVillage: String? = null,
    val cityOrDistrict: String? = null,
    val state: String? = null,
    val country: String? = null,
    val postalCode: String? = null,
    val geocoderStatusMessage: String? = null,
    val errorMessage: String? = null
) {
    val hasValidCoordinates: Boolean
        get() = latitude != null && longitude != null

    val isLowAccuracy: Boolean
        get() = accuracyMeters != null && accuracyMeters > 35f

    fun formattedLatitude(): String =
        latitude?.let { String.format(Locale.US, "%.6f° %s", kotlin.math.abs(it), if (it >= 0) "N" else "S") }
            ?: "Unavailable"

    fun formattedLongitude(): String =
        longitude?.let { String.format(Locale.US, "%.6f° %s", kotlin.math.abs(it), if (it >= 0) "E" else "W") }
            ?: "Unavailable"

    fun decimalCoordinates(): String? =
        if (latitude != null && longitude != null) {
            String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
        } else null

    fun googleMapsUrl(): String? =
        if (latitude != null && longitude != null) {
            String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)
        } else null

    fun conciseLocationLine(): String {
        val parts = listOfNotNull(
            localityOrVillage?.takeIf { it.isNotBlank() },
            cityOrDistrict?.takeIf { it.isNotBlank() && it != localityOrVillage },
            state?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() }
        )
        return when {
            !fullAddress.isNullOrBlank() -> fullAddress
            parts.isNotEmpty() -> parts.joinToString(", ")
            hasValidCoordinates -> "Coordinates locked (Address unavailable)"
            else -> "Location unavailable"
        }
    }
}

data class CaptureFieldMetadata(
    val cameraMode: CameraMode = CameraMode.PERSONAL,
    val projectId: Long? = null,
    val projectName: String = "",
    val siteName: String = "",
    val companyName: String = "",
    val customTitle: String = "",
    val inspectionCategory: String = "",
    val cropName: String = "",
    val villageName: String = "",
    val notes: String = "",
    val photoNumber: Int = 1
)

data class WatermarkConfig(
    val template: WatermarkTemplate = WatermarkTemplate.CLASSIC_GPS,
    val position: WatermarkPosition = WatermarkPosition.BOTTOM_LEFT,
    val fontScale: Float = 1.0f, // 0.75f .. 1.4f
    val opacity: Float = 0.95f, // 0.35f .. 1.0f
    val backgroundAlpha: Float = 0.76f, // 0.15f .. 0.95f
    val theme: WatermarkTheme = WatermarkTheme.DARK,
    val showMapCard: Boolean = true,
    val showQrCode: Boolean = false,
    val showMapsLink: Boolean = false,
    val showAccuracy: Boolean = true,
    val showAddress: Boolean = true,
    val showDateTime: Boolean = true,
    val customTitle: String = "GPS CAMERA PRO",
    val companyName: String = "",
    val customLogoPath: String? = null
)

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val defaultCamera: CameraLensPreference = CameraLensPreference.BACK,
    val photoResolution: PhotoResolutionPreset = PhotoResolutionPreset.MAX_AVAILABLE,
    val flashPreference: FlashPreference = FlashPreference.AUTO,
    val activeCameraMode: CameraMode = CameraMode.PERSONAL,
    val activeProjectId: Long? = null,
    val dateFormat: DateFormatOption = DateFormatOption.DD_MM_YYYY,
    val timeFormat: TimeFormatOption = TimeFormatOption.H24,
    val distanceUnit: DistanceUnit = DistanceUnit.METRES,
    val saveOriginalPhotos: Boolean = true,
    val saveStampedPhotos: Boolean = true,
    val darkTheme: Boolean = true,
    val watermarkConfig: WatermarkConfig = WatermarkConfig()
)

fun formatDate(millis: Long, format: DateFormatOption): String {
    return SimpleDateFormat(format.pattern, Locale.getDefault()).format(Date(millis))
}

fun formatTime(millis: Long, format: TimeFormatOption): String {
    return SimpleDateFormat(format.pattern, Locale.getDefault()).format(Date(millis))
}

fun formatDateTime(millis: Long, dateFormat: DateFormatOption, timeFormat: TimeFormatOption): String {
    return "${formatDate(millis, dateFormat)}  ${formatTime(millis, timeFormat)}"
}
