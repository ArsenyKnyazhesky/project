package com.taskplanner.mobile

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.taskplanner.mobile.data.sync.SyncWorker
import com.taskplanner.mobile.di.AppModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class TaskPlannerApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        applyThemePreference()

        // Инициализация Koin DI
        startKoin {
            androidLogger(Level.INFO)
            androidContext(this@TaskPlannerApplication)
            modules(AppModule)
        }

        // Инициализация WorkManager для синхронизации
        initSyncWorker()
    }

    private fun applyThemePreference() {
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        if (!prefs.contains("dark_theme")) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            return
        }
        val isDark = prefs.getBoolean("dark_theme", false)
        AppCompatDelegate.setDefaultNightMode(
            if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    private fun initSyncWorker() {
        // Периодическая синхронизация каждые 15 минут
        val constraints = androidx.work.Constraints.Builder()
            .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
            .build()

        val syncRequest = androidx.work.PeriodicWorkRequestBuilder<SyncWorker>(15, java.util.concurrent.TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        androidx.work.WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork(
                "periodic_sync",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                syncRequest
            )
    }
}