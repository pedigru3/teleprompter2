package com.example.di

import android.content.Context
import com.example.data.local.FocoScriptDatabase
import com.example.data.preferences.StudioPreferences
import com.example.data.repository.StudioRepository
import com.example.media.AudioInputManager
import com.example.media.GalleryStorageManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = FocoScriptDatabase.getInstance(appContext)
    private val preferences = StudioPreferences(appContext)

    val repository = StudioRepository(
        scriptDao = database.scriptDao(),
        videoDao = database.videoDao(),
        preferences = preferences
    )

    val audioInputManager = AudioInputManager(appContext)
    val galleryStorageManager = GalleryStorageManager(appContext)
}
