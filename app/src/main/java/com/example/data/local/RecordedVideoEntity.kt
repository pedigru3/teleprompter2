package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recorded_videos")
data class RecordedVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val mediaUri: String,
    val filePath: String = "",
    val resolutionLabel: String,
    val isLandscape: Boolean,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val micUsed: String,
    val scriptTitle: String,
    val notes: String = "",
    val thumbnailPath: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
