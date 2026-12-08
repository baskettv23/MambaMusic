package com.mambamusic.app

import android.app.Application
import com.mambamusic.app.data.MusicRepo

class MambaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MusicRepo.init(this)
    }
}
