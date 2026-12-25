package dev.msui.mobile.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.ContextCompat
import dev.msui.mobile.core.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Discovers, caches, and launches installed applications via [PackageManager].
 *
 * Uses event-driven package broadcasts (added/removed/changed/replaced) instead
 * of background polling. Icon drawables are loaded lazily and only if the user
 * enables optional icons in settings.
 */
class AppRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val iconCache = ConcurrentHashMap<String, Drawable>()
    private var receiverRegistered = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val changedPkg = intent?.data?.schemeSpecificPart
            if (changedPkg != null) {
                iconCache.keys.removeAll { it.startsWith("$changedPkg/") || it == changedPkg }
            }
            onPackagesChanged?.invoke()
        }
    }

    var onPackagesChanged: (() -> Unit)? = null

    fun registerPackageReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            packageReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true
    }

    fun unregisterPackageReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(packageReceiver) }
        receiverRegistered = false
    }

    suspend fun refreshCatalog(
        launchCounts: Map<String, Int>,
        lastUsedTimestamps: Map<String, Long>,
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        val selfPackage = context.packageName
        val discovered = resolved
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                if (pkg == selfPackage) return@mapNotNull null
                val activityName = activityInfo.name.orEmpty()
                val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                    .ifEmpty { pkg }
                val enabled = activityInfo.enabled && activityInfo.applicationInfo.enabled
                AppEntry(
                    packageName = pkg,
                    activityName = activityName,
                    label = label,
                    lastUsedMs = lastUsedTimestamps[pkg] ?: 0L,
                    launchCount = launchCounts[pkg] ?: 0,
                    enabled = enabled,
                )
            }
            .distinctBy { it.instanceKey }

        _apps.value = discovered
        discovered
    }

    /**
     * Launches an app by explicit component when available, falling back to the
     * package launch intent so missing or renamed activities fail gracefully.
     */
    fun launchApp(entry: AppEntry): Boolean {
        val componentIntent = if (entry.activityName.isNotEmpty()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(entry.packageName, entry.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        } else {
            null
        }

        if (componentIntent != null) {
            val started = runCatching {
                context.startActivity(componentIntent)
                true
            }.getOrDefault(false)
            if (started) return true
        }

        val fallback = packageManager.getLaunchIntentForPackage(entry.packageName) ?: return false
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }

    fun getIcon(entry: AppEntry): Drawable? {
        return iconCache[entry.instanceKey] ?: runCatching {
            val drawable = if (entry.activityName.isNotEmpty()) {
                packageManager.getActivityIcon(ComponentName(entry.packageName, entry.activityName))
            } else {
                packageManager.getApplicationIcon(entry.packageName)
            }
            iconCache[entry.instanceKey] = drawable
            drawable
        }.getOrNull()
    }

    fun isUserInstalled(packageName: String): Boolean {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0
        }.getOrDefault(false)
    }
}
