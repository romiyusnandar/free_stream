package com.freestream.app

import android.app.Application
import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.local.FreeStreamDatabase
import com.freestream.app.data.remote.NetworkModule
import com.freestream.app.data.repository.AnimeRepository

class FreeStreamApp : Application() {

    lateinit var repository: AnimeRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
        val database = FreeStreamDatabase.getInstance(this)
        repository = AnimeRepository(
            api = NetworkModule.apiService,
            favoriteDao = database.favoriteDao(),
            watchHistoryDao = database.watchHistoryDao(),
            downloadDao = database.downloadDao(),
            watchedEpisodeDao = database.watchedEpisodeDao()
        )
    }
}
