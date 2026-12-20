package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "converted_themes")
data class ThemeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String,
    val profileLabel: String,
    val outputFilePath: String,
    val outputFileName: String,
    val outputSizeBytes: Long,
    val originalSizeBytes: Long,
    val previewFilePath: String?,
    val wallpaperPathsCsv: String,
    val generatedXml: String,
    val logSummary: String,
    val fixedIssuesCount: Int,
    val componentsCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)
