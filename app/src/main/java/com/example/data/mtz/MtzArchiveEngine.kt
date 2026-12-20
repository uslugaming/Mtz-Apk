package com.example.data.mtz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import com.example.domain.model.ConversionLogEntry
import com.example.domain.model.ConversionOptions
import com.example.domain.model.ConversionResult
import com.example.domain.model.LogSeverity
import com.example.domain.model.MtzComponentInfo
import com.example.domain.model.MtzComponentType
import com.example.domain.model.MtzInspection
import com.example.domain.model.MtzMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MtzArchiveEngine(private val context: Context) {

    private val workCacheDir: File
        get() = File(context.cacheDir, "mtz_work").apply { mkdirs() }

    private val inspectPreviewDir: File
        get() = File(context.cacheDir, "inspect_previews").apply { mkdirs() }

    private val inspectWallpaperDir: File
        get() = File(context.cacheDir, "inspect_wallpapers").apply { mkdirs() }

    private val savedThemesRootDir: File
        get() = File(context.filesDir, "themes").apply { mkdirs() }

    suspend fun copyUriToCache(uri: Uri, displayName: String): File = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(displayName.ifBlank { "imported_theme.mtz" })
        val outFile = File(workCacheDir, "${System.currentTimeMillis()}_$safeName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                copyWithLimit(input, output, MAX_ARCHIVE_BYTES)
            }
        } ?: throw IllegalStateException("Dosya açılamadı")
        outFile
    }

    suspend fun inspectArchive(
        sourceFile: File,
        displayName: String
    ): MtzInspection = withContext(Dispatchers.IO) {
        clearDirectory(inspectPreviewDir)
        clearDirectory(inspectWallpaperDir)

        var totalEntries = 0
        var junkEntriesCount = 0
        var oversizedImagesCount = 0
        var descriptionBytes: ByteArray? = null
        val previewPaths = mutableListOf<String>()
        val wallpaperPaths = mutableListOf<String>()
        val componentMap = linkedMapOf<MtzComponentType, ComponentAccumulator>()

        sourceFile.inputStream().buffered().use { rawIn ->
            ZipInputStream(rawIn).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!isSafeZipPath(name) || entry.isDirectory) {
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }

                    totalEntries++
                    if (isJunkEntry(name)) {
                        junkEntriesCount++
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }

                    val lower = name.lowercase(Locale.ROOT)
                    when {
                        lower == "description.xml" -> {
                            descriptionBytes = readEntryBytesLimited(zis, MAX_XML_BYTES)
                        }

                        lower.startsWith("preview/") && isImageFile(lower) -> {
                            val bytes = readEntryBytesLimited(zis, MAX_IMAGE_BYTES)
                            if (isImageOversized(bytes, 1080)) oversizedImagesCount++
                            val outPreview = File(
                                inspectPreviewDir,
                                "prev_${previewPaths.size}_${File(name).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                            )
                            saveThumbnailForUi(bytes, outPreview, maxEdge = 900)
                            if (outPreview.exists()) previewPaths.add(outPreview.absolutePath)
                        }

                        lower.startsWith("wallpaper/") && isImageFile(lower) -> {
                            val bytes = readEntryBytesLimited(zis, MAX_IMAGE_BYTES)
                            if (isImageOversized(bytes, 2400)) oversizedImagesCount++
                            val outWallpaper = File(
                                inspectWallpaperDir,
                                "wp_${wallpaperPaths.size}_${File(name).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                            )
                            saveThumbnailForUi(bytes, outWallpaper, maxEdge = 1280)
                            if (outWallpaper.exists()) wallpaperPaths.add(outWallpaper.absolutePath)
                            val acc = componentMap.getOrPut(MtzComponentType.WALLPAPER) { ComponentAccumulator() }
                            acc.entryNames.add(name)
                            acc.totalSize += bytes.size
                        }

                        else -> {
                            val type = classifyComponent(lower)
                            if (type != null) {
                                val bytes = readEntryBytesLimited(zis, MAX_COMPONENT_BYTES)
                                val acc = componentMap.getOrPut(type) { ComponentAccumulator() }
                                acc.entryNames.add(name)
                                acc.totalSize += bytes.size
                                val nested = isNestedZipBytes(bytes)
                                if (nested) {
                                    acc.isNestedZip = true
                                    inspectNestedZip(bytes, acc)
                                }
                            }
                        }
                    }

                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        if (totalEntries == 0) {
            throw IllegalArgumentException("INVALID_MTZ")
        }

        val fallbackTitle = displayName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Adsız Tema" }

        val metadata = MtzXmlHelper.parseDescriptionXml(descriptionBytes, fallbackTitle)
        val issues = mutableListOf<String>()

        if (descriptionBytes == null) {
            issues.add("description.xml eksik — HyperOS/MIUI temayı tanıyamaz")
        } else {
            if (MtzXmlHelper.hasBom(descriptionBytes!!)) {
                issues.add("description.xml dosyasında BOM karakteri tespit edildi")
            }
            val parsedUi = metadata.uiVersion.toIntOrNull()
            if (parsedUi == null || parsedUi < 14) {
                issues.add("uiVersion eski veya eksik (${metadata.uiVersion.ifBlank { "yok" }})")
            }
            if (metadata.miuiAdapterVersion.isBlank()) {
                issues.add("miuiAdapterVersion alanı eksik")
            }
            if (!metadata.rawXml.contains("tr_TR")) {
                issues.add("Türkçe (tr_TR) başlık yerelleştirmesi eksik")
            }
        }
        if (junkEntriesCount > 0) {
            issues.add("$junkEntriesCount adet gereksiz sistem dosyası (__MACOSX/.DS_Store)")
        }
        if (oversizedImagesCount > 0) {
            issues.add("$oversizedImagesCount adet yüksek boyutlu görsel optimize edilmeli")
        }

        val components = componentMap.entries.map { (type, acc) ->
            val note = buildString {
                if (acc.xmlIssuesCount > 0) append("${acc.xmlIssuesCount} XML düzeltmesi gerekiyor")
                if (!acc.hasThemeValuesXml && isUiPackageComponent(type)) {
                    if (isNotEmpty()) append(" • ")
                    append("theme_values.xml eksik")
                }
            }.ifBlank { null }

            if (note != null) {
                issues.add("${type.archiveKey}: $note")
            }

            MtzComponentInfo(
                type = type,
                entryNames = acc.entryNames,
                sizeBytes = acc.totalSize,
                isNestedZip = acc.isNestedZip,
                hasThemeValuesXml = acc.hasThemeValuesXml,
                hasXmlIssue = acc.xmlIssuesCount > 0 || (!acc.hasThemeValuesXml && isUiPackageComponent(type)),
                issueSummary = note
            )
        }.sortedBy { it.type.ordinal }

        MtzInspection(
            sourceFileName = displayName,
            sourceSizeBytes = sourceFile.length(),
            cachedSourcePath = sourceFile.absolutePath,
            metadata = metadata,
            components = components,
            previewFiles = previewPaths,
            wallpaperFiles = wallpaperPaths,
            detectedIssues = issues,
            totalEntries = totalEntries,
            junkEntriesCount = junkEntriesCount,
            hasDescriptionXml = descriptionBytes != null,
            oversizedImagesCount = oversizedImagesCount
        )
    }

    suspend fun convertTheme(
        inspection: MtzInspection,
        options: ConversionOptions,
        onProgress: (Float, String) -> Unit
    ): ConversionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<ConversionLogEntry>()
        var fixedIssues = 0

        val sourceFile = File(inspection.cachedSourcePath)
        if (!sourceFile.exists()) {
            throw IllegalStateException("Kaynak MTZ dosyası bulunamadı")
        }

        onProgress(0.12f, "Arşiv yapısı hazırlanıyor…")

        val safeFolderName = "mtz_${System.currentTimeMillis()}"
        val targetDir = File(savedThemesRootDir, safeFolderName).apply { mkdirs() }
        val finalTitle = options.customTitle.trim().ifBlank { inspection.metadata.title }
        val outFileName = "${sanitizeFileName(finalTitle)}_${options.targetProfile.name.lowercase(Locale.ROOT)}.mtz"
        val outFile = File(targetDir, outFileName)

        val generatedXml = if (options.rewriteDescriptionXml || !inspection.hasDescriptionXml) {
            MtzXmlHelper.buildNormalizedDescriptionXml(inspection.metadata, options)
        } else {
            inspection.metadata.rawXml.ifBlank {
                MtzXmlHelper.buildNormalizedDescriptionXml(inspection.metadata, options)
            }
        }

        var savedPreviewPath: String? = null
        val savedWallpapers = mutableListOf<String>()
        var previewIndex = 0
        var wallpaperIndex = 0
        var junkRemoved = 0
        var xmlNormalizedCount = 0
        var imagesOptimized = 0
        var descriptionWritten = false

        val totalSteps = max(1, inspection.totalEntries)
        var processed = 0

        FileOutputStream(outFile).buffered().use { fos ->
            ZipOutputStream(fos).use { zos ->
                // 1. Write normalized description.xml first (standard Xiaomi MTZ layout)
                val descBytes = generatedXml.toByteArray(StandardCharsets.UTF_8)
                writeDeflatedEntry(zos, "description.xml", descBytes)
                descriptionWritten = true
                fixedIssues++
                logs.add(
                    ConversionLogEntry(
                        title = "description.xml Yeniden Yazıldı",
                        detail = "uiVersion=${options.targetProfile.uiVersion}, miuiAdapterVersion=${options.targetProfile.miuiAdapterVersion}, tr_TR başlık eklendi.",
                        severity = LogSeverity.FIXED
                    )
                )

                sourceFile.inputStream().buffered().use { rawIn ->
                    ZipInputStream(rawIn).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            processed++
                            val pct = 0.18f + (processed.toFloat() / totalSteps.toFloat()) * 0.72f
                            val name = entry.name

                            if (!isSafeZipPath(name) || entry.isDirectory) {
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }

                            val lower = name.lowercase(Locale.ROOT)

                            // Skip old description.xml (already replaced cleanly)
                            if (lower == "description.xml") {
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }

                            // Strip junk files
                            if (options.stripJunkEntries && isJunkEntry(name)) {
                                junkRemoved++
                                fixedIssues++
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }

                            // Check component selection
                            val compType = classifyComponent(lower)
                            if (compType != null &&
                                options.selectedComponents.isNotEmpty() &&
                                compType !in options.selectedComponents
                            ) {
                                logs.add(
                                    ConversionLogEntry(
                                        title = "${compType.archiveKey} Hariç Tutuldu",
                                        detail = "Kullanıcı seçimi doğrultusunda paketten çıkarıldı.",
                                        severity = LogSeverity.INFO
                                    )
                                )
                                zis.closeEntry()
                                entry = zis.nextEntry
                                continue
                            }

                            onProgress(pct.coerceIn(0.18f, 0.90f), "İşleniyor: ${File(name).name}")

                            when {
                                lower.startsWith("preview/") && isImageFile(lower) -> {
                                    val bytes = readEntryBytesLimited(zis, MAX_IMAGE_BYTES)
                                    val (processedBytes, wasOptimized) = if (options.normalizePreviews) {
                                        normalizeImage(
                                            bytes = bytes,
                                            maxWidth = options.targetProfile.maxPreviewWidth,
                                            maxHeight = 2400,
                                            jpegQuality = 88
                                        )
                                    } else {
                                        bytes to false
                                    }
                                    if (wasOptimized) {
                                        imagesOptimized++
                                        fixedIssues++
                                    }
                                    val outEntryName = if (options.normalizePreviews) {
                                        val base = File(name).nameWithoutExtension
                                        "preview/$base.jpg"
                                    } else {
                                        name
                                    }
                                    writeDeflatedEntry(zos, outEntryName, processedBytes)

                                    if (savedPreviewPath == null) {
                                        val prevFile = File(targetDir, "preview_thumb_$previewIndex.jpg")
                                        saveThumbnailForUi(processedBytes, prevFile, maxEdge = 900)
                                        if (prevFile.exists()) savedPreviewPath = prevFile.absolutePath
                                    }
                                    previewIndex++
                                }

                                lower.startsWith("wallpaper/") && isImageFile(lower) -> {
                                    val bytes = readEntryBytesLimited(zis, MAX_IMAGE_BYTES)
                                    val (processedBytes, wasOptimized) = if (options.normalizeWallpapers) {
                                        val edge = options.targetProfile.maxWallpaperEdge
                                        normalizeImage(
                                            bytes = bytes,
                                            maxWidth = edge,
                                            maxHeight = edge,
                                            jpegQuality = 92
                                        )
                                    } else {
                                        bytes to false
                                    }
                                    if (wasOptimized) {
                                        imagesOptimized++
                                        fixedIssues++
                                    }
                                    writeDeflatedEntry(zos, name, processedBytes)

                                    val wpFile = File(targetDir, "wallpaper_$wallpaperIndex.jpg")
                                    FileOutputStream(wpFile).use { it.write(processedBytes) }
                                    savedWallpapers.add(wpFile.absolutePath)
                                    wallpaperIndex++
                                }

                                compType != null -> {
                                    val bytes = readEntryBytesLimited(zis, MAX_COMPONENT_BYTES)
                                    val isNested = isNestedZipBytes(bytes)
                                    if (isNested && (options.cleanComponentXml || options.ensureThemeValuesXml)) {
                                        val (repacked, xmlFixes, injected) = repackComponentZip(
                                            rawZipBytes = bytes,
                                            compType = compType,
                                            cleanXml = options.cleanComponentXml,
                                            ensureThemeValues = options.ensureThemeValuesXml
                                        )
                                        if (xmlFixes > 0) {
                                            xmlNormalizedCount += xmlFixes
                                            fixedIssues += xmlFixes
                                            logs.add(
                                                ConversionLogEntry(
                                                    title = "${compType.archiveKey} XML Temizlendi",
                                                    detail = "$xmlFixes XML dosyası UTF-8 standardına getirildi.",
                                                    severity = LogSeverity.FIXED
                                                )
                                            )
                                        }
                                        if (injected) {
                                            fixedIssues++
                                            logs.add(
                                                ConversionLogEntry(
                                                    title = "${compType.archiveKey} Onarıldı",
                                                    detail = "Eksik theme_values.xml dosyası eklendi.",
                                                    severity = LogSeverity.FIXED
                                                )
                                            )
                                        }
                                        // Store nested module archives uncompressed (STORED + CRC32) for fast Xiaomi Theme Manager parsing
                                        writeStoredEntry(zos, name, repacked)
                                    } else if (isNested) {
                                        writeStoredEntry(zos, name, bytes)
                                    } else if (lower.endsWith(".xml") && options.cleanComponentXml) {
                                        val (cleanBytes, fixes) = MtzXmlHelper.sanitizeXml(bytes)
                                        if (fixes.isNotEmpty()) {
                                            xmlNormalizedCount++
                                            fixedIssues++
                                        }
                                        writeDeflatedEntry(zos, name, cleanBytes)
                                    } else {
                                        writeDeflatedEntry(zos, name, bytes)
                                    }
                                }

                                else -> {
                                    val bytes = readEntryBytesLimited(zis, MAX_COMPONENT_BYTES)
                                    if (lower.endsWith(".xml") && options.cleanComponentXml) {
                                        val (cleanBytes, fixes) = MtzXmlHelper.sanitizeXml(bytes)
                                        if (fixes.isNotEmpty()) {
                                            xmlNormalizedCount++
                                            fixedIssues++
                                        }
                                        writeDeflatedEntry(zos, name, cleanBytes)
                                    } else {
                                        writeDeflatedEntry(zos, name, bytes)
                                    }
                                }
                            }

                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }

                if (!descriptionWritten) {
                    writeDeflatedEntry(zos, "description.xml", descBytes)
                }
            }
        }

        if (junkRemoved > 0) {
            logs.add(
                ConversionLogEntry(
                    title = "Gereksiz Dosyalar Temizlendi",
                    detail = "$junkRemoved adet gizli sistem dosyası arşivden çıkarıldı.",
                    severity = LogSeverity.OPTIMIZED
                )
            )
        }
        if (imagesOptimized > 0) {
            logs.add(
                ConversionLogEntry(
                    title = "Görseller Optimize Edildi",
                    detail = "$imagesOptimized adet önizleme/duvar kağıdı ${options.targetProfile.label} boyutlarına uyarlandı.",
                    severity = LogSeverity.OPTIMIZED
                )
            )
        }
        if (xmlNormalizedCount == 0 && options.cleanComponentXml) {
            logs.add(
                ConversionLogEntry(
                    title = "Bileşen XML Kontrolü",
                    detail = "Alt modüllerdeki tüm XML dosyaları geçerli UTF-8 yapısında.",
                    severity = LogSeverity.INFO
                )
            )
        }

        // Write fallback preview thumbnail if archive had wallpaper but no preview/
        if (savedPreviewPath == null && savedWallpapers.isNotEmpty()) {
            savedPreviewPath = savedWallpapers.first()
        }

        onProgress(1.0f, "Paket doğrulandı ve kaydedildi!")

        ConversionResult(
            title = finalTitle,
            author = options.customAuthor.trim().ifBlank { inspection.metadata.author },
            profileLabel = options.targetProfile.label,
            outputFilePath = outFile.absolutePath,
            outputFileName = outFileName,
            outputSizeBytes = outFile.length(),
            originalSizeBytes = inspection.sourceSizeBytes,
            generatedXml = generatedXml,
            logs = logs,
            previewFilePath = savedPreviewPath,
            wallpaperFilePaths = savedWallpapers,
            fixedIssuesCount = fixedIssues,
            componentsCount = if (options.selectedComponents.isNotEmpty()) {
                options.selectedComponents.size
            } else {
                inspection.components.size
            }
        )
    }

    /**
     * Generates a genuine legacy-formatted .mtz ZIP archive so users can immediately test the real
     * parser, XML sanitizer, image optimizer, and Theme Manager handoff without searching for files.
     */
    suspend fun createSampleMtzFile(): File = withContext(Dispatchers.IO) {
        val sampleFile = File(workCacheDir, "Obsidian_Pulse_Legacy.mtz")
        val legacyXmlWithBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            """<?xml version="1.0" encoding="ISO-8859-1"?>
<theme>
    <title>Obsidian Pulse & Glow</title>
    <author>Redmi Community</author>
    <designer>Kaan Studio</designer>
    <version>1.2</version>
    <uiVersion>11</uiVersion>
    <description>Koyu cam ikonlar & turuncu kontrol merkezi.</description>
</theme>""".toByteArray(StandardCharsets.UTF_8)

        val previewBytes = renderGradientWallpaperBytes(
            width = 1280,
            height = 2400,
            topColor = 0xFF0E1117.toInt(),
            midColor = 0xFF1F273B.toInt(),
            accentColor = 0xFFFF6B2B.toInt(),
            secondaryAccent = 0xFF2ED8C3.toInt(),
            labelText = "MTZ"
        )
        val wallpaperBytes = renderGradientWallpaperBytes(
            width = 1440,
            height = 2880,
            topColor = 0xFF0A0D13.toInt(),
            midColor = 0xFF182230.toInt(),
            accentColor = 0xFF2ED8C3.toInt(),
            secondaryAccent = 0xFFFF6B2B.toInt(),
            labelText = null
        )
        val systemUiZip = buildNestedZip(
            mapOf(
                "res/drawable/bg_panel.txt" to "obsidian_glass".toByteArray(),
                // Intentionally missing theme_values.xml so the converter repairs it!
            )
        )
        val homeZip = buildNestedZip(
            mapOf(
                "theme_values.xml" to (byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
                    "<MIUI_Theme_Values><color name=\"workspace_bg\">#FF0E1117</color></MIUI_Theme_Values>"
                        .toByteArray(StandardCharsets.UTF_8))
            )
        )
        val iconsZip = buildNestedZip(
            mapOf(
                "transform_config.xml" to
                    "<?xml version=\"1.0\" encoding=\"utf-8\"?><Theme><Scale>1.0</Scale></Theme>"
                        .toByteArray(StandardCharsets.UTF_8)
            )
        )
        val lockscreenZip = buildNestedZip(
            mapOf(
                "advance/manifest.xml" to
                    "<Lockscreen version=\"1\" frameRate=\"60\" screenWidth=\"1080\"></Lockscreen>"
                        .toByteArray(StandardCharsets.UTF_8)
            )
        )

        FileOutputStream(sampleFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                writeDeflatedEntry(zos, "description.xml", legacyXmlWithBom)
                writeDeflatedEntry(zos, "__MACOSX/._description.xml", byteArrayOf(1, 2, 3))
                writeDeflatedEntry(zos, ".DS_Store", byteArrayOf(0, 0, 1))
                writeDeflatedEntry(zos, "preview/preview_lockscreen_0.png", previewBytes)
                writeDeflatedEntry(zos, "wallpaper/default_wallpaper.jpg", wallpaperBytes)
                writeStoredEntry(zos, "com.android.systemui", systemUiZip)
                writeStoredEntry(zos, "com.miui.home", homeZip)
                writeStoredEntry(zos, "icons", iconsZip)
                writeStoredEntry(zos, "lockscreen", lockscreenZip)
            }
        }
        sampleFile
    }

    private fun renderGradientWallpaperBytes(
        width: Int,
        height: Int,
        topColor: Int,
        midColor: Int,
        accentColor: Int,
        secondaryAccent: Int,
        labelText: String?
    ): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(topColor, midColor, topColor),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Luminous abstract layered orbs
        val orb1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            alpha = 115
        }
        canvas.drawCircle(width * 0.78f, height * 0.34f, width * 0.42f, orb1)

        val orb2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryAccent
            alpha = 95
        }
        canvas.drawCircle(width * 0.22f, height * 0.68f, width * 0.38f, orb2)

        // Layered glass rounded cards representing theme modules
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            alpha = 28
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = 0xFFFFFFFF.toInt()
            alpha = 65
        }
        val rect = RectF(width * 0.14f, height * 0.26f, width * 0.86f, height * 0.62f)
        canvas.drawRoundRect(rect, 72f, 72f, cardPaint)
        canvas.drawRoundRect(rect, 72f, 72f, strokePaint)

        val smallRect = RectF(width * 0.22f, height * 0.66f, width * 0.78f, height * 0.76f)
        canvas.drawRoundRect(smallRect, 48f, 48f, cardPaint)
        canvas.drawRoundRect(smallRect, 48f, 48f, strokePaint)

        if (labelText != null) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF3F6FB.toInt()
                textSize = width * 0.16f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            canvas.drawText(labelText, width * 0.5f, height * 0.46f, textPaint)
        }

        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, bos)
        bmp.recycle()
        return bos.toByteArray()
    }

    private fun buildNestedZip(entries: Map<String, ByteArray>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            entries.forEach { (name, data) ->
                writeDeflatedEntry(zos, name, data)
            }
        }
        return bos.toByteArray()
    }

    private fun inspectNestedZip(zipBytes: ByteArray, acc: ComponentAccumulator) {
        try {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var inner = zis.nextEntry
                while (inner != null) {
                    val lower = inner.name.lowercase(Locale.ROOT)
                    if (!inner.isDirectory && isSafeZipPath(inner.name)) {
                        if (lower.endsWith("theme_values.xml")) {
                            acc.hasThemeValuesXml = true
                        }
                        if (lower.endsWith(".xml")) {
                            val xmlBytes = readEntryBytesLimited(zis, MAX_XML_BYTES)
                            if (MtzXmlHelper.hasXmlFormattingIssues(xmlBytes)) {
                                acc.xmlIssuesCount++
                            }
                        }
                    }
                    zis.closeEntry()
                    inner = zis.nextEntry
                }
            }
        } catch (_: Exception) {
            acc.xmlIssuesCount++
        }
    }

    private fun repackComponentZip(
        rawZipBytes: ByteArray,
        compType: MtzComponentType,
        cleanXml: Boolean,
        ensureThemeValues: Boolean
    ): Triple<ByteArray, Int, Boolean> {
        var xmlFixes = 0
        var hasThemeValues = false
        val out = ByteArrayOutputStream()
        val seenNames = mutableSetOf<String>()

        ZipOutputStream(out).use { zos ->
            ZipInputStream(ByteArrayInputStream(rawZipBytes)).use { zis ->
                var inner = zis.nextEntry
                while (inner != null) {
                    val name = inner.name
                    if (!inner.isDirectory && isSafeZipPath(name) && !isJunkEntry(name) && seenNames.add(name)) {
                        val lower = name.lowercase(Locale.ROOT)
                        val bytes = readEntryBytesLimited(zis, MAX_COMPONENT_BYTES)
                        if (lower.endsWith("theme_values.xml")) {
                            hasThemeValues = true
                        }
                        val payload = if (cleanXml && lower.endsWith(".xml")) {
                            val (cleaned, fixes) = MtzXmlHelper.sanitizeXml(
                                bytes,
                                ensureThemeValuesRoot = lower.endsWith("theme_values.xml")
                            )
                            if (fixes.isNotEmpty()) xmlFixes++
                            cleaned
                        } else {
                            bytes
                        }
                        writeDeflatedEntry(zos, name, payload)
                    }
                    zis.closeEntry()
                    inner = zis.nextEntry
                }
            }

            val shouldInject = ensureThemeValues && !hasThemeValues && isUiPackageComponent(compType)
            if (shouldInject) {
                writeDeflatedEntry(
                    zos,
                    "theme_values.xml",
                    MtzXmlHelper.buildMinimalThemeValuesXml().toByteArray(StandardCharsets.UTF_8)
                )
            }
            return Triple(out.toByteArray(), xmlFixes, shouldInject)
        }
    }

    private fun normalizeImage(
        bytes: ByteArray,
        maxWidth: Int,
        maxHeight: Int,
        jpegQuality: Int
    ): Pair<ByteArray, Boolean> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return bytes to false
        }

        val needsResize = bounds.outWidth > maxWidth || bounds.outHeight > maxHeight
        val isLargeFile = bytes.size > 1_200_000
        val isJpegMime = bounds.outMimeType?.contains("jpeg", ignoreCase = true) == true
        if (!needsResize && !isLargeFile && isJpegMime) {
            return bytes to false
        }

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxWidth * 2 || bounds.outHeight / sampleSize > maxHeight * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return bytes to false

        val scale = min(
            1f,
            min(
                maxWidth.toFloat() / decoded.width.toFloat(),
                maxHeight.toFloat() / decoded.height.toFloat()
            )
        )
        val finalBitmap = if (scale < 0.99f) {
            val targetW = max(1, (decoded.width * scale).roundToInt())
            val targetH = max(1, (decoded.height * scale).roundToInt())
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        finalBitmap.recycle()
        return out.toByteArray() to true
    }

    private fun saveThumbnailForUi(bytes: ByteArray, dest: File, maxEdge: Int) {
        try {
            val (optimized, _) = normalizeImage(bytes, maxEdge, maxEdge, 86)
            FileOutputStream(dest).use { it.write(optimized) }
        } catch (_: Exception) {
            // Skip unreadable image gracefully
        }
    }

    private fun isImageOversized(bytes: ByteArray, maxWidth: Int): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        return bounds.outWidth > maxWidth || bytes.size > 1_500_000
    }

    private fun writeDeflatedEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        val entry = ZipEntry(name).apply { method = ZipEntry.DEFLATED }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun writeStoredEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        val crc = CRC32().apply { update(data) }
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = data.size.toLong()
            compressedSize = data.size.toLong()
            this.crc = crc.value
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun classifyComponent(lowerPath: String): MtzComponentType? {
        val base = lowerPath.substringAfterLast('/')
        return when {
            lowerPath.startsWith("wallpaper/") || base.startsWith("wallpaper") -> MtzComponentType.WALLPAPER
            base == "icons" || lowerPath.startsWith("icons/") -> MtzComponentType.ICONS
            base == "lockscreen" || lowerPath.startsWith("lockscreen/") -> MtzComponentType.LOCKSCREEN
            base.contains("com.android.systemui") -> MtzComponentType.SYSTEM_UI
            base.contains("com.miui.home") -> MtzComponentType.LAUNCHER
            base.contains("com.android.settings") -> MtzComponentType.SETTINGS
            base.contains("com.android.contacts") -> MtzComponentType.CONTACTS
            base.contains("com.android.mms") -> MtzComponentType.MMS
            base.contains("framework") -> MtzComponentType.FRAMEWORK
            lowerPath.startsWith("fonts/") || base == "fonts" -> MtzComponentType.FONTS
            lowerPath.startsWith("boots/") || base.contains("bootanimation") -> MtzComponentType.BOOT_ANIMATION
            else -> null
        }
    }

    private fun isUiPackageComponent(type: MtzComponentType): Boolean {
        return type == MtzComponentType.SYSTEM_UI ||
            type == MtzComponentType.LAUNCHER ||
            type == MtzComponentType.SETTINGS ||
            type == MtzComponentType.CONTACTS ||
            type == MtzComponentType.MMS
    }

    private fun isImageFile(lower: String): Boolean {
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
    }

    private fun isJunkEntry(path: String): Boolean {
        val lower = path.lowercase(Locale.ROOT)
        return lower.contains("__macosx") ||
            lower.endsWith(".ds_store") ||
            lower.endsWith("thumbs.db") ||
            lower.substringAfterLast('/').startsWith("._")
    }

    private fun isSafeZipPath(path: String): Boolean {
        if (path.isBlank() || path.startsWith("/") || path.startsWith("\\")) return false
        if (path.contains("..")) return false
        return true
    }

    private fun isNestedZipBytes(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte())
    }

    private fun readEntryBytesLimited(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("Arşiv bileşeni boyut sınırını aşıyor")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun copyWithLimit(input: InputStream, output: FileOutputStream, maxBytes: Long) {
        val buffer = ByteArray(16384)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("Dosya çok büyük (maks. 150 MB)")
            }
            output.write(buffer, 0, read)
        }
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(64)
            .ifBlank { "mtz_theme" }
    }

    private fun clearDirectory(dir: File) {
        dir.listFiles()?.forEach { it.delete() }
    }

    private data class ComponentAccumulator(
        val entryNames: MutableList<String> = mutableListOf(),
        var totalSize: Long = 0L,
        var isNestedZip: Boolean = false,
        var hasThemeValuesXml: Boolean = false,
        var xmlIssuesCount: Int = 0
    )

    companion object {
        private const val MAX_ARCHIVE_BYTES = 150L * 1024L * 1024L
        private const val MAX_COMPONENT_BYTES = 40 * 1024 * 1024
        private const val MAX_IMAGE_BYTES = 18 * 1024 * 1024
        private const val MAX_XML_BYTES = 2 * 1024 * 1024
    }
}
