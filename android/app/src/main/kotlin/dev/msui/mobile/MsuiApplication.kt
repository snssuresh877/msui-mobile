package dev.msui.mobile

import android.app.Application
import dev.msui.mobile.data.AppRepository
import dev.msui.mobile.data.LauncherRepository
import dev.msui.mobile.data.SettingsRepository
import dev.msui.mobile.data.UsageRepository

/**
 * Lightweight dependency container without heavy DI framework overhead.
 * Initializes repositories lazily with application context.
 */
class MsuiApplication : Application() {
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val appRepository: AppRepository by lazy { AppRepository(this) }
    val usageRepository: UsageRepository by lazy { UsageRepository(this) }
    val launcherRepository: LauncherRepository by lazy {
        LauncherRepository(appRepository, settingsRepository)
    }
}
