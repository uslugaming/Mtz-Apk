package com.example.data.db

import com.example.domain.model.ConversionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class ThemeRepository(private val themeDao: ThemeDao) {
    val allThemes: Flow<List<ThemeEntity>> = themeDao.getAllThemes()

    suspend fun saveConversionResult(result: ConversionResult): Long {
        val logSummary = result.logs.joinToString("\n") { entry ->
            "${entry.severity.name}|${entry.title}|${entry.detail}"
        }
        val entity = ThemeEntity(
            title = result.title,
            author = result.author,
            profileLabel = result.profileLabel,
            outputFilePath = result.outputFilePath,
            outputFileName = result.outputFileName,
            outputSizeBytes = result.outputSizeBytes,
            originalSizeBytes = result.originalSizeBytes,
            previewFilePath = result.previewFilePath,
            wallpaperPathsCsv = result.wallpaperFilePaths.joinToString("|"),
            generatedXml = result.generatedXml,
            logSummary = logSummary,
            fixedIssuesCount = result.fixedIssuesCount,
            componentsCount = result.componentsCount
        )
        return themeDao.insertTheme(entity)
    }

    suspend fun deleteTheme(theme: ThemeEntity) = withContext(Dispatchers.IO) {
        themeDao.deleteThemeById(theme.id)
        try {
            val outFile = File(theme.outputFilePath)
            val parent = outFile.parentFile
            if (parent != null && parent.name.startsWith("mtz_")) {
                parent.deleteRecursively()
            } else if (outFile.exists()) {
                outFile.delete()
            }
        } catch (_: Exception) {
            // Keep UI resilient if file already removed
        }
    }
}
