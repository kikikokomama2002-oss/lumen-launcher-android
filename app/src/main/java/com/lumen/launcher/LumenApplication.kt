package com.lumen.launcher

import android.app.Application
import com.lumen.launcher.data.db.LumenDatabase
import com.lumen.launcher.data.prefs.PreferencesDataStore
import com.lumen.launcher.data.repo.LayoutRepository
import com.lumen.launcher.data.repo.SmartFeedRepository
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.system.LauncherAppsMonitor
import com.lumen.launcher.system.WallpaperThemeEngine
import com.lumen.launcher.widgets.LumenAppWidgetHost

class LumenAppContainer(application: Application) {
    val database: LumenDatabase by lazy { LumenDatabase.getInstance(application) }
    val preferencesStore: PreferencesDataStore by lazy { PreferencesDataStore(application) }
    val layoutRepository: LayoutRepository by lazy { LayoutRepository(database.launcherDao()) }
    val smartFeedRepository: SmartFeedRepository by lazy { SmartFeedRepository(application) }
    val launcherAppsMonitor: LauncherAppsMonitor by lazy { LauncherAppsMonitor(application) }
    val iconLoaderPipeline: IconLoaderPipeline by lazy { IconLoaderPipeline(application) }
    val wallpaperThemeEngine: WallpaperThemeEngine by lazy { WallpaperThemeEngine(application) }
    val appWidgetHost: LumenAppWidgetHost by lazy { LumenAppWidgetHost(application) }
}

class LumenApplication : Application() {
    lateinit var container: LumenAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = LumenAppContainer(this)
        container.launcherAppsMonitor.start()
        container.wallpaperThemeEngine.start()
    }
}
