package com.mambamusic.app

import android.app.Application
import com.mambamusic.app.data.Library
import com.mambamusic.app.data.MusicRepo
import com.mambamusic.app.data.Settings

class MambaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Settings.init(this)
        MusicRepo.init(this)
        Library.init(this)
        com.mambamusic.app.playback.Downloads.init(this)
    }
}
