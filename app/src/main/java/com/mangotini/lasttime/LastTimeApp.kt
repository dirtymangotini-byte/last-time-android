package com.mangotini.lasttime

import android.app.Application
import com.mangotini.lasttime.data.LastTimeDatabase
import com.mangotini.lasttime.data.LastTimeRepository
import com.mangotini.lasttime.data.UpdatePrefs

class LastTimeApp : Application() {
    lateinit var repository: LastTimeRepository
        private set
    lateinit var updatePrefs: UpdatePrefs
        private set

    override fun onCreate() {
        super.onCreate()
        repository = LastTimeRepository(LastTimeDatabase.get(this))
        updatePrefs = UpdatePrefs(this)
    }
}
