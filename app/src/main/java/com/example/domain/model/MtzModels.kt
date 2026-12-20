package com.example.domain.model

import androidx.annotation.StringRes
import com.example.R

enum class TargetProfile(
    val label: String,
    val subtitle: String,
    val uiVersion: Int,
    val miuiAdapterVersion: String,
    val platformCode: Int,
    val maxPreviewWidth: Int,
    val maxWallpaperEdge: Int
) {
    HYPEROS_2(
        label = "HyperOS 2",
        subtitle = "uiVersion 15 • Adapter 2.1",
        uiVersion = 15,
        miuiAdapterVersion = "2.1",
        platformCode = 15,
        maxPreviewWidth = 1080,
        maxWallpaperEdge = 2400
    ),
    HYPEROS_1(
        label = "HyperOS 1",
        subtitle = "uiVersion 14 • Adapter 2.0",
        uiVersion = 14,
        miuiAdapterVersion = "2.0",
        platformCode = 14,
        maxPreviewWidth = 1080,
        maxWallpaperEdge = 2400
    ),
    MIUI_14(
        label = "MIUI 14",
        subtitle = "uiVersion 14 • Adapter 2.0",
        uiVersion = 14,
        miuiAdapterVersion = "2.0",
        platformCode = 14,
        maxPreviewWidth = 1080,
        maxWallpaperEdge = 2400
    ),
    MIUI_13(
        label = "MIUI 13",
        subtitle = "uiVersion 13 • Adapter 1.9",
        uiVersion = 13,
        miuiAdapterVersion = "1.9",
        platformCode = 13,
        maxPreviewWidth = 960,
        maxWallpaperEdge = 2160
    ),
    UNIVERSAL(
        label = "Evrensel",
        subtitle = "Tüm Xiaomi / Redmi",
        uiVersion = 15,
        miuiAdapterVersion = "2.1",
        platformCode = 15,
        maxPreviewWidth = 1080,
        maxWallpaperEdge = 2400
    )
}

enum class MtzComponentType(
    @StringRes val labelRes: Int,
    val archiveKey: String
) {
    ICONS(R.string.comp_icons, "icons"),
    LOCKSCREEN(R.string.comp_lockscreen, "lockscreen"),
    WALLPAPER(R.string.comp_wallpaper, "wallpaper"),
    SYSTEM_UI(R.string.comp_systemui, "com.android.systemui"),
    LAUNCHER(R.string.comp_launcher, "com.miui.home"),
    SETTINGS(R.string.comp_settings, "com.android.settings"),
    CONTACTS(R.string.comp_contacts, "com.android.contacts"),
    MMS(R.string.comp_mms, "com.android.mms"),
    FRAMEWORK(R.string.comp_framework, "framework-miui-res"),
    FONTS(R.string.comp_fonts, "fonts"),
    BOOT_ANIMATION(R.string.comp_bootanimation, "boots")
}

data class MtzComponentInfo(
    val type: MtzComponentType,
    val entryNames: List<String>,
    val sizeBytes: Long,
    val isNestedZip: Boolean,
    val hasThemeValuesXml: Boolean,
    val hasXmlIssue: Boolean,
    val issueSummary: String? = null
)

data class MtzMetadata(
    val title: String,
    val author: String,
    val designer: String,
    val version: String,
    val uiVersion: String,
    val miuiAdapterVersion: String,
    val description: String,
    val screen: String,
    val platform: String,
    val rawXml: String
)

data class MtzInspection(
    val sourceFileName: String,
    val sourceSizeBytes: Long,
    val cachedSourcePath: String,
    val metadata: MtzMetadata,
    val components: List<MtzComponentInfo>,
    val previewFiles: List<String>,
    val wallpaperFiles: List<String>,
    val detectedIssues: List<String>,
    val totalEntries: Int,
    val junkEntriesCount: Int,
    val hasDescriptionXml: Boolean,
    val oversizedImagesCount: Int
)

data class ConversionOptions(
    val targetProfile: TargetProfile = TargetProfile.HYPEROS_2,
    val customTitle: String = "",
    val customAuthor: String = "",
    val customDesigner: String = "",
    val customVersion: String = "1.0",
    val rewriteDescriptionXml: Boolean = true,
    val cleanComponentXml: Boolean = true,
    val ensureThemeValuesXml: Boolean = true,
    val normalizePreviews: Boolean = true,
    val normalizeWallpapers: Boolean = true,
    val stripJunkEntries: Boolean = true,
    val selectedComponents: Set<MtzComponentType> = emptySet()
)

enum class LogSeverity {
    INFO, FIXED, OPTIMIZED, WARNING
}

data class ConversionLogEntry(
    val title: String,
    val detail: String,
    val severity: LogSeverity
)

data class ConversionResult(
    val savedThemeId: Long = 0L,
    val title: String,
    val author: String,
    val profileLabel: String,
    val outputFilePath: String,
    val outputFileName: String,
    val outputSizeBytes: Long,
    val originalSizeBytes: Long,
    val generatedXml: String,
    val logs: List<ConversionLogEntry>,
    val previewFilePath: String?,
    val wallpaperFilePaths: List<String>,
    val fixedIssuesCount: Int,
    val componentsCount: Int
)

data class DeviceCompatInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val romSummary: String,
    val isXiaomiFamily: Boolean,
    val isThemeManagerInstalled: Boolean,
    val themeManagerPackage: String?
)
