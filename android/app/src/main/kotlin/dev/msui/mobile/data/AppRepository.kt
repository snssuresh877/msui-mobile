package dev.msui.mobile.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.DisplayMetrics
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.IconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Discovers, caches, and launches installed applications using [LauncherApps] + [UserManager].
 *
 * Clean-room architecture:
 * - Multi-profile aware (personal, Work Profile, Samsung Dual Messenger).
 * - Event-driven via [LauncherApps.Callback] (zero polling timers or services).
 * - Lazy icon loading into an [LruCache] with optional icon-pack + adaptive shaping.
 * - App shortcut queries via [LauncherApps.getShortcuts] (active when default HOME launcher).
 */
class AppRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val launcherApps: LauncherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager: UserManager = context.getSystemService(UserManager::class.java)
    val iconPackManager = IconPackManager(context)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val iconCache = object : LruCache<String, ImageBitmap>(180) {}
    private var lastIconStyleKey: String = ""
    private var callbackRegistered = false

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
            evictPackageIcons(packageName)
            onPackagesChanged?.invoke()
        }

        override fun onPackageAdded(packageName: String?, user: UserHandle?) {
            evictPackageIcons(packageName)
            onPackagesChanged?.invoke()
        }

        override fun onPackageChanged(packageName: String?, user: UserHandle?) {
            evictPackageIcons(packageName)
            onPackagesChanged?.invoke()
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean,
        ) {
            packageNames?.forEach(::evictPackageIcons)
            onPackagesChanged?.invoke()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean,
        ) {
            packageNames?.forEach(::evictPackageIcons)
            onPackagesChanged?.invoke()
        }
    }

    var onPackagesChanged: (() -> Unit)? = null

    fun registerPackageReceiver() {
        if (callbackRegistered) return
        runCatching {
            launcherApps.registerCallback(launcherCallback)
            callbackRegistered = true
        }
    }

    fun unregisterPackageReceiver() {
        if (!callbackRegistered) return
        runCatching { launcherApps.unregisterCallback(launcherCallback) }
        callbackRegistered = false
    }

    private fun evictPackageIcons(packageName: String?) {
        if (packageName == null) return
        val keys = iconCache.snapshot().keys
        for (key in keys) {
            if (key.startsWith("$packageName/") || key.startsWith("$packageName@")) {
                iconCache.remove(key)
            }
        }
    }

    private fun userHandleFor(serial: Long): UserHandle {
        return if (serial == 0L) {
            Process.myUserHandle()
        } else {
            userManager.getUserForSerialNumber(serial) ?: Process.myUserHandle()
        }
    }

    suspend fun refreshCatalog(
        launchCounts: Map<String, Int>,
        lastUsedTimestamps: Map<String, Long>,
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val selfPackage = context.packageName
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(listOf(Process.myUserHandle()))
        val discovered = ArrayList<AppEntry>()

        for (profile in profiles) {
            val serial = if (profile == Process.myUserHandle()) {
                0L
            } else {
                userManager.getSerialNumberForUser(profile)
            }
            val activities = runCatching { launcherApps.getActivityList(null, profile) }
                .getOrDefault(emptyList())

            for (info in activities) {
                val component = info.componentName ?: continue
                val pkg = component.packageName
                if (pkg == selfPackage) continue
                val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                val enabled = info.applicationInfo?.enabled ?: true
                discovered.add(
                    AppEntry(
                        packageName = pkg,
                        activityName = component.className,
                        label = label,
                        lastUsedMs = lastUsedTimestamps[pkg] ?: 0L,
                        launchCount = launchCounts[pkg] ?: 0,
                        enabled = enabled,
                        userSerial = serial,
                    ),
                )
            }
        }

        val unique = discovered.distinctBy { it.instanceKey }
        _apps.value = unique
        unique
    }

    /**
     * Launches an activity in its owning [UserHandle] (supporting Work/Dual Messenger profiles),
     * falling back to standard package launch intent if unavailable.
     */
    fun launchApp(entry: AppEntry): Boolean {
        if (entry.activityName.isNotEmpty()) {
            val started = runCatching {
                launcherApps.startMainActivity(
                    ComponentName(entry.packageName, entry.activityName),
                    userHandleFor(entry.userSerial),
                    null,
                    null,
                )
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

    fun getIconBitmap(
        entry: AppEntry,
        iconPackPackage: String,
        shape: IconShape,
        sizePx: Int = 96,
    ): ImageBitmap? {
        val styleKey = "$iconPackPackage|${shape.name}"
        if (styleKey != lastIconStyleKey) {
            iconCache.evictAll()
            lastIconStyleKey = styleKey
        }

        iconCache.get(entry.instanceKey)?.let { return it }

        val bitmap = runCatching {
            val component = ComponentName(entry.packageName, entry.activityName)
            val user = userHandleFor(entry.userSerial)
            val activityInfo = launcherApps.getActivityList(entry.packageName, user)
                .firstOrNull { it.componentName.className == entry.activityName }
            val drawable = activityInfo?.getBadgedIcon(DisplayMetrics.DENSITY_XXXHIGH)
                ?: packageManager.getApplicationIcon(entry.packageName)

            iconPackManager.renderIconBitmap(
                originalDrawable = drawable,
                component = component,
                iconPackPackage = iconPackPackage,
                shape = shape,
                sizePx = sizePx,
            ).asImageBitmap()
        }.getOrNull() ?: return null

        iconCache.put(entry.instanceKey, bitmap)
        return bitmap
    }

    fun getAppShortcuts(entry: AppEntry): List<ShortcutInfo> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(entry.packageName)
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
        }
        return runCatching {
            launcherApps.getShortcuts(query, userHandleFor(entry.userSerial)).orEmpty()
                .sortedBy { it.rank }
                .take(5)
        }.getOrDefault(emptyList())
    }

    fun launchShortcut(entry: AppEntry, shortcut: ShortcutInfo): Boolean {
        return runCatching {
            launcherApps.startShortcut(
                shortcut.`package`,
                shortcut.id,
                null,
                null,
                userHandleFor(entry.userSerial),
            )
            true
        }.getOrDefault(false)
    }

    fun discoverIconPacks(): List<IconPackInfo> = iconPackManager.discoverIconPacks()

    fun searchWeb(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return false
        val webIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(android.app.SearchManager.QUERY, trimmed)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(webIntent); true }.getOrDefault(false)) {
            return true
        }
        val browserFallback = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://duckduckgo.com/?q=${Uri.encode(trimmed)}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(browserFallback); true }.getOrDefault(false)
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
