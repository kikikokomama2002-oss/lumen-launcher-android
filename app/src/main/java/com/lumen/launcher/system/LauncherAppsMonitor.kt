package com.lumen.launcher.system

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.view.View
import com.lumen.launcher.domain.model.AppCategory
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.AppShortcutItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LauncherAppsMonitor(private val context: Context) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val myUser = Process.myUserHandle()

    private val callbackThread = HandlerThread("LumenLauncherApps").apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)

    private val _rawApps = MutableStateFlow<List<AppEntry>>(emptyList())
    val rawApps: StateFlow<List<AppEntry>> = _rawApps.asStateFlow()

    private val _shortcutsByPackage = MutableStateFlow<Map<String, List<AppShortcutItem>>>(emptyMap())
    val shortcutsByPackage: StateFlow<Map<String, List<AppShortcutItem>>> = _shortcutsByPackage.asStateFlow()

    private val _packageChangeTick = MutableStateFlow(0L)
    val packageChangeTick: StateFlow<Long> = _packageChangeTick.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            reloadAllApps()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            reloadAllApps()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            reloadAllApps()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            reloadAllApps()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            reloadAllApps()
        }

        override fun onPackagesSuspended(packageNames: Array<out String>, user: UserHandle) {
            reloadAllApps()
        }

        override fun onPackagesUnsuspended(packageNames: Array<out String>, user: UserHandle) {
            reloadAllApps()
        }

        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
            refreshShortcutsFor(packageName, user)
        }
    }

    fun start() {
        launcherApps.registerCallback(callback, callbackHandler)
        reloadAllApps()
    }

    fun stop() {
        runCatching { launcherApps.unregisterCallback(callback) }
        callbackThread.quitSafely()
    }

    fun getUserForSerial(serial: Long): UserHandle {
        return userManager.getUserForSerialNumber(serial) ?: myUser
    }

    fun getSerialForUser(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    fun reloadAllApps() {
        val profiles = runCatching { userManager.userProfiles }.getOrElse { listOf(myUser) }
        val collected = mutableListOf<AppEntry>()
        for (profile in profiles) {
            val serial = userManager.getSerialNumberForUser(profile)
            val isWork = profile != myUser
            val activities: List<LauncherActivityInfo> = runCatching {
                launcherApps.getActivityList(null, profile)
            }.getOrDefault(emptyList())

            for (info in activities) {
                if (info.componentName.packageName == context.packageName) continue
                val appInfo = info.applicationInfo
                val isSuspended = (appInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
                val isDisabled = !appInfo.enabled
                val key = "${info.componentName.flattenToString()}#$serial"
                val label = info.label?.toString() ?: info.componentName.shortClassName
                collected += AppEntry(
                    componentKey = key,
                    packageName = info.componentName.packageName,
                    className = info.componentName.className,
                    userSerial = serial,
                    label = label,
                    category = mapCategory(appInfo, info.componentName.packageName, label, isWork),
                    isWorkProfile = isWork,
                    isSuspended = isSuspended,
                    isDisabled = isDisabled
                )
            }
        }
        _rawApps.value = collected.sortedBy { it.label.lowercase() }
        _packageChangeTick.value = System.currentTimeMillis()
    }

    fun queryShortcutsForApp(packageName: String, userSerial: Long): List<AppShortcutItem> {
        if (!launcherApps.hasShortcutHostPermission()) {
            return _shortcutsByPackage.value[packageName].orEmpty()
        }
        val user = getUserForSerial(userSerial)
        val query = LauncherApps.ShortcutQuery().apply {
            setPackage(packageName)
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
        }
        val list = runCatching { launcherApps.getShortcuts(query, user) }.getOrNull().orEmpty()
        val mapped = list
            .filter { it.isEnabled }
            .sortedBy { it.rank }
            .take(5)
            .map { sc ->
                AppShortcutItem(
                    id = sc.id,
                    packageName = sc.`package`,
                    userSerial = userSerial,
                    shortLabel = sc.shortLabel?.toString() ?: sc.id,
                    longLabel = sc.longLabel?.toString() ?: sc.shortLabel?.toString() ?: sc.id,
                    rank = sc.rank
                )
            }
        _shortcutsByPackage.value = _shortcutsByPackage.value + (packageName to mapped)
        return mapped
    }

    private fun refreshShortcutsFor(packageName: String, user: UserHandle) {
        val serial = userManager.getSerialNumberForUser(user)
        queryShortcutsForApp(packageName, serial)
    }

    fun launchApp(
        componentName: ComponentName,
        userSerial: Long,
        sourceView: View?,
        sourceBounds: Rect?
    ): Boolean {
        val user = getUserForSerial(userSerial)
        val options = buildLaunchOptions(sourceView, sourceBounds)
        return runCatching {
            launcherApps.startMainActivity(componentName, user, sourceBounds, options?.toBundle())
            true
        }.getOrElse {
            // Fallback for OEMs or missing component state
            runCatching {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = componentName
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }
                context.startActivity(intent, options?.toBundle())
                true
            }.getOrDefault(false)
        }
    }

    fun launchShortcut(
        packageName: String,
        shortcutId: String,
        userSerial: Long,
        sourceView: View?,
        sourceBounds: Rect?
    ): Boolean {
        if (!launcherApps.hasShortcutHostPermission()) return false
        val user = getUserForSerial(userSerial)
        val options = buildLaunchOptions(sourceView, sourceBounds)
        return runCatching {
            launcherApps.startShortcut(packageName, shortcutId, sourceBounds, options?.toBundle(), user)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(componentName: ComponentName, userSerial: Long) {
        val user = getUserForSerial(userSerial)
        runCatching {
            launcherApps.startAppDetailsActivity(componentName, user, null, null)
        }.onFailure {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", componentName.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun uninstallPackage(packageName: String, userSerial: Long) {
        val user = getUserForSerial(userSerial)
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            putExtra(Intent.EXTRA_USER, user)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun buildLaunchOptions(sourceView: View?, sourceBounds: Rect?): ActivityOptions? {
        if (sourceView != null) {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                ActivityOptions.makeClipRevealAnimation(
                    sourceView, 0, 0, sourceView.width.coerceAtLeast(1), sourceView.height.coerceAtLeast(1)
                )
            } else {
                ActivityOptions.makeScaleUpAnimation(
                    sourceView, 0, 0, sourceView.width.coerceAtLeast(1), sourceView.height.coerceAtLeast(1)
                )
            }
        }
        if (sourceBounds != null) {
            return ActivityOptions.makeBasic()
        }
        return null
    }

    private fun mapCategory(
        appInfo: ApplicationInfo,
        packageName: String,
        label: String,
        isWorkProfile: Boolean
    ): AppCategory {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_SOCIAL,
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.COMMUNICATION
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE,
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return AppCategory.UTILITIES
            }
        }
        return classifyAppByMetadata(packageName, label, isWorkProfile)
    }

    companion object {
        fun classifyAppByMetadata(packageName: String, label: String, isWorkProfile: Boolean = false): AppCategory {
            if (isWorkProfile) return AppCategory.PRODUCTIVITY
            val hay = "${packageName.lowercase()} ${label.lowercase()}"
            return when {
                hay.containsAny("dialer", "phone", "messaging", "sms", "mms", "contacts", "whatsapp", "telegram", "signal", "wechat", "tencent.mm", "discord", "slack", "messenger", "chat", "mail", "gmail", "outlook") ->
                    AppCategory.COMMUNICATION
                hay.containsAny("camera", "photo", "gallery", "music", "spotify", "audio", "podcast", "video", "youtube", "vlc", "player", "radio", "fm") ->
                    AppCategory.MEDIA
                hay.containsAny("calendar", "note", "docs", "drive", "sheets", "slides", "office", "notion", "todo", "task", "work", "keep") ->
                    AppCategory.PRODUCTIVITY
                hay.containsAny("clock", "alarm", "calculator", "files", "documentsui", "browser", "chrome", "fenix", "firefox", "maps", "weather", "settings", "compass", "terminal") ->
                    AppCategory.UTILITIES
                else -> AppCategory.OTHER
            }
        }

        private fun String.containsAny(vararg tokens: String): Boolean = tokens.any { this.contains(it) }
    }

    fun isPackageLaunchable(packageName: String, className: String, userSerial: Long): Boolean {
        val user = getUserForSerial(userSerial)
        val cn = ComponentName(packageName, className)
        return runCatching {
            launcherApps.isActivityEnabled(cn, user)
        }.getOrDefault(false)
    }

    fun resolveIconPackApps(): List<Pair<String, String>> {
        val pm = context.packageManager
        val actions = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.anddoes.launcher.THEME")
        val seen = linkedMapOf<String, String>()
        for (action in actions) {
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!seen.containsKey(pkg)) {
                    seen[pkg] = ri.loadLabel(pm).toString()
                }
            }
        }
        return seen.entries.map { it.key to it.value }
    }
}
