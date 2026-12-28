package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScriptDao {
    @Query("SELECT * FROM teleprompter_scripts ORDER BY updatedAt DESC")
    fun observeAllScripts(): Flow<List<TeleprompterScriptEntity>>

    @Query("SELECT * FROM teleprompter_scripts WHERE id = :id LIMIT 1")
    suspend fun getScriptById(id: Long): TeleprompterScriptEntity?

    @Query("SELECT COUNT(*) FROM teleprompter_scripts")
    suspend fun countScripts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScript(script: TeleprompterScriptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(scripts: List<TeleprompterScriptEntity>)

    @Update
    suspend fun updateScript(script: TeleprompterScriptEntity)

    @Delete
    suspend fun deleteScript(script: TeleprompterScriptEntity)

    @Query("DELETE FROM teleprompter_scripts WHERE id = :id")
    suspend fun deleteScriptById(id: Long)
}

@Dao
interface VideoDao {
    @Query("SELECT * FROM recorded_videos ORDER BY createdAt DESC")
    fun observeAllVideos(): Flow<List<RecordedVideoEntity>>

    @Query("SELECT * FROM recorded_videos WHERE id = :id LIMIT 1")
    fun observeVideoById(id: Long): Flow<RecordedVideoEntity?>

    @Query("SELECT * FROM recorded_videos WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: Long): RecordedVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: RecordedVideoEntity): Long

    @Update
    suspend fun updateVideo(video: RecordedVideoEntity)

    @Query("DELETE FROM recorded_videos WHERE id = :id")
    suspend fun deleteVideoById(id: Long)
}
