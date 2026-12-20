package com.example.data.platform

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.domain.model.DeviceCompatInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class WallpaperTarget {
    HOME, LOCK, BOTH
}

class ThemeManagerBridge(private val context: Context) {

    private val authority: String
        get() = "${context.packageName}.fileprovider"

    fun inspectDevice(): DeviceCompatInfo {
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        val isXiaomiFamily = listOf("xiaomi", "redmi", "poco").any {
            Build.MANUFACTURER.contains(it, ignoreCase = true) ||
                Build.BRAND.contains(it, ignoreCase = true)
        }
        val installedPackage = THEME_MANAGER_PACKAGES.firstOrNull { isPackageInstalled(it) }
        val osLabel = readSystemProperty("ro.mi.os.version.name")
            ?.takeIf { it.isNotBlank() }
            ?.let { "HyperOS $it" }
            ?: readSystemProperty("ro.miui.ui.version.name")
                ?.takeIf { it.isNotBlank() }
                ?.let { "MIUI $it" }
            ?: "Android ${Build.VERSION.RELEASE}"

        return DeviceCompatInfo(
            manufacturer = manufacturer,
            model = model,
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            romSummary = osLabel,
            isXiaomiFamily = isXiaomiFamily,
            isThemeManagerInstalled = installedPackage != null,
            themeManagerPackage = installedPackage
        )
    }

    fun getDisplayName(uri: Uri): String {
        var result = "secilen_tema.mtz"
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            result = cursor.getString(idx) ?: result
                        }
                    }
                }
        } catch (_: Exception) {
            result = uri.lastPathSegment?.substringAfterLast('/') ?: result
        }
        return result
    }

    /**
     * Hands the converted .mtz file directly to the native Xiaomi/Redmi Theme Manager
     * using FileProvider + read permission grant (zero root, zero Shizuku, zero storage permissions).
     * Returns true if direct Theme Manager intent launched, false if fell back to system chooser.
     */
    fun openInThemeManager(filePath: String): Result<Boolean> = runCatching {
        val file = File(filePath)
        require(file.exists()) { "Dönüştürülen MTZ dosyası bulunamadı." }

        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val deviceInfo = inspectDevice()
        val managerPkg = deviceInfo.themeManagerPackage

        if (managerPkg != null) {
            val directIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/octet-stream")
                setPackage(managerPkg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (directIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(directIntent)
                return@runCatching true
            }

            // Secondary attempt with generic zip MIME targeting Theme Manager
            val zipIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/zip")
                setPackage(managerPkg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (zipIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(zipIntent)
                return@runCatching true
            }
        }

        // Graceful fallback: open chooser so user can pick Temalar / Files
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            clipData = ClipData.newRawUri("MTZ Tema", contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "MTZ Temayı Aç veya Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        false
    }

    fun shareMtz(filePath: String, title: String): Result<Unit> = runCatching {
        val file = File(filePath)
        require(file.exists()) { "Dosya bulunamadı." }
        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "MTZ Dosyasını Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openNativeThemeManagerApp(): Result<Unit> = runCatching {
        val pkg = THEME_MANAGER_PACKAGES.firstOrNull { isPackageInstalled(it) }
            ?: error("Bu cihazda Xiaomi Tema Yöneticisi bulunamadı.")
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: error("Tema Yöneticisi başlatılamadı.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    }

    suspend fun exportToUri(sourcePath: String, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(sourcePath)
            require(source.exists()) { "Kaynak dosya bulunamadı." }
            context.contentResolver.openOutputStream(destUri)?.use { output ->
                source.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: error("Hedef konum açılamadı.")
            Unit
        }
    }

    suspend fun applyWallpaper(imagePath: String, target: WallpaperTarget): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(imagePath)
            require(file.exists()) { "Duvar kağıdı dosyası bulunamadı." }
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                ?: error("Görsel okunamadı.")
            val wm = WallpaperManager.getInstance(context)
            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            wm.setBitmap(bitmap, null, true, flags)
            bitmap.recycle()
            Unit
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    suspend fun exportWallpaperToCacheForShare(imagePath: String): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val src = File(imagePath)
        val dst = File(exportDir, src.name)
        FileOutputStream(dst).use { out ->
            src.inputStream().use { it.copyTo(out) }
        }
        dst
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun readSystemProperty(key: String): String? {
        return try {
            val sysProps = Class.forName("android.os.SystemProperties")
            val getMethod = sysProps.getMethod("get", String::class.java)
            (getMethod.invoke(null, key) as? String)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val THEME_MANAGER_PACKAGES = listOf(
            "com.android.thememanager",
            "com.miui.theme"
        )
    }
}
