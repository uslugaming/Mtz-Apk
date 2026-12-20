package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ThemeDao {
    @Query("SELECT * FROM converted_themes ORDER BY createdAt DESC")
    fun getAllThemes(): Flow<List<ThemeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTheme(theme: ThemeEntity): Long

    @Query("DELETE FROM converted_themes WHERE id = :id")
    suspend fun deleteThemeById(id: Long)

    @Query("SELECT * FROM converted_themes WHERE id = :id LIMIT 1")
    suspend fun getThemeById(id: Long): ThemeEntity?
}
