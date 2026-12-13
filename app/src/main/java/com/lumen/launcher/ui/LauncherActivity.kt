package com.lumen.launcher.ui

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.lumen.launcher.LumenApplication
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.DrawerSortMode
import com.lumen.launcher.settings.SettingsScreen
import com.lumen.launcher.system.DefaultLauncherHelper
import com.lumen.launcher.system.LumenAccessibilityService
import com.lumen.launcher.system.LumenNotificationListenerService
import com.lumen.launcher.ui.drawer.AppDrawerSheet
import com.lumen.launcher.ui.folder.FolderOverlay
import com.lumen.launcher.ui.home.HomeWorkspace
import com.lumen.launcher.ui.onboarding.OnboardingFlow
import com.lumen.launcher.ui.search.UniversalSearchOverlay
import com.lumen.launcher.ui.shortcuts.ShortcutPopupOverlay
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.ui.wallpaper.WallpaperPickerSheet
import com.lumen.launcher.widgets.AppWidgetPickerSheet
import com.lumen.launcher.widgets.WidgetProviderDescriptor
import kotlinx.coroutines.launch

class LauncherActivity : FragmentActivity() {

    companion object {
        private const val REQUEST_CONFIGURE_WIDGET = 1001
    }

    private lateinit var viewModel: LauncherViewModel
    private var showSettings by mutableStateOf(false)
    private var showWallpaperPicker by mutableStateOf(false)
    private var isDefaultLauncherState by mutableStateOf(false)
    private var hasNotificationListenerState by mutableStateOf(false)
    private var hasAccessibilityEnabledState by mutableStateOf(false)
    private var hasCalendarPermissionState by mutableStateOf(false)
    private var currentHomePageIndex: Int = 0
    private var pendingCustomIconApp: AppEntry? = null
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetDescriptor: WidgetProviderDescriptor? = null

    private val calendarPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasCalendarPermissionState = granted
            if (granted) viewModel.refreshSmartFeed()
        }

    private val customIconPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val targetApp = pendingCustomIconApp
            pendingCustomIconApp = null
            if (uri != null && targetApp != null) {
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                viewModel.setCustomAppIcon(targetApp, uri.toString())
                Toast.makeText(this, "Updated icon for ${targetApp.displayLabel}", Toast.LENGTH_SHORT).show()
            }
        }

    private val widgetBindLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val desc = pendingWidgetDescriptor
            if (res.resultCode == Activity.RESULT_OK && desc != null && pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                launchWidgetConfigureOrPlace(pendingWidgetId, desc)
            } else if (pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                (application as LumenApplication).container.appWidgetHost.deleteAppWidgetId(pendingWidgetId)
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                pendingWidgetDescriptor = null
            }
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                val payload = viewModel.exportBackupJson()
                contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                Toast.makeText(this@LauncherActivity, "Layout exported", Toast.LENGTH_SHORT).show()
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val ok = viewModel.restoreBackupJson(raw)
                Toast.makeText(
                    this@LauncherActivity,
                    if (ok) "Layout restored" else "Invalid backup file",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val container = (application as LumenApplication).container
        viewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LauncherViewModel(application, container) as T
                }
            }
        )[LauncherViewModel::class.java]

        refreshSystemPermissionStates()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val pagerState = rememberPagerState(initialPage = 1, pageCount = { state.pageCount + 1 })
            val drawerProgress = remember { Animatable(0f) }

            LaunchedEffect(pagerState.currentPage) {
                currentHomePageIndex = (pagerState.currentPage - 1).coerceAtLeast(0)
            }

            val appsByKey = remember(state.apps) { state.apps.associateBy { it.componentKey } }
            val openFolder = remember(state.openFolderId, state.homeItems) {
                state.homeItems.filterIsInstance<com.lumen.launcher.domain.model.HomeItem.Folder>()
                    .find { it.id == state.openFolderId }
            }
            val iconPacks = remember { container.launcherAppsMonitor.resolveIconPackApps() }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        LauncherUiEvent.HomePressed -> {
                            showSettings = false
                            showWallpaperPicker = false
                            scope.launch { drawerProgress.animateTo(0f, LumenMotion.fluid(state.preferences.animationSpeed, state.reducedMotion)) }
                            scope.launch { pagerState.animateScrollToPage(1) }
                        }
                        LauncherUiEvent.OpenSettings -> showSettings = true
                        is LauncherUiEvent.OpenApp -> Unit
                        is LauncherUiEvent.ShowMessage -> Toast.makeText(this@LauncherActivity, event.message, Toast.LENGTH_SHORT).show()
                        is LauncherUiEvent.RequestBiometricForApp -> authenticateAndLaunch(event.app, event.bounds)
                        LauncherUiEvent.OpenWallpaperPicker -> showWallpaperPicker = true
                    }
                }
            }

            BackHandler(
                enabled = showSettings ||
                    showWallpaperPicker ||
                    state.showSearchOverlay ||
                    state.showWidgetPicker ||
                    drawerProgress.value > 0.1f ||
                    state.openFolderId != null ||
                    state.shortcutPopupApp != null ||
                    state.isEditMode
            ) {
                when {
                    showWallpaperPicker -> showWallpaperPicker = false
                    showSettings -> showSettings = false
                    state.showSearchOverlay -> viewModel.setShowSearchOverlay(false)
                    state.shortcutPopupApp != null -> viewModel.dismissShortcutPopup()
                    state.openFolderId != null -> viewModel.openFolder(null)
                    state.showWidgetPicker -> viewModel.setShowWidgetPicker(false)
                    state.isEditMode -> viewModel.setEditMode(false)
                    drawerProgress.value > 0.1f -> scope.launch {
                        drawerProgress.animateTo(0f, LumenMotion.fluid(state.preferences.animationSpeed, state.reducedMotion))
                    }
                }
            }

            LumenTheme(
                palette = state.palette,
                preferences = state.preferences,
                blurredWallpaper = state.blurredWallpaper,
                grainTile = container.wallpaperThemeEngine.grainTile,
                reducedMotion = state.reducedMotion
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeWorkspace(
                        state = state,
                        pagerState = pagerState,
                        widgetHost = container.appWidgetHost,
                        iconLoader = container.iconLoaderPipeline,
                        hasCalendarPermission = hasCalendarPermissionState,
                        onRequestCalendarPermission = { calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR) },
                        onLaunchApp = { app, view, bounds -> viewModel.launchApp(app, view, bounds) },
                        onLaunchShortcut = { pkg, id, user, v, b -> viewModel.launchShortcut(pkg, id, user, v, b) },
                        onOpenFolder = { viewModel.openFolder(it) },
                        onOpenShortcutPopup = { app, homeId -> viewModel.openShortcutPopup(app, homeId) },
                        onDropOnGrid = { id, page, x, y -> viewModel.dropItemOnGrid(id, page, x, y) },
                        onDropInDock = { id, slot -> viewModel.dropItemInDock(id, slot) },
                        onRemoveHomeItem = { viewModel.removeHomeItem(it) },
                        onUninstallApp = { container.launcherAppsMonitor.uninstallPackage(it.packageName, it.userSerial) },
                        onResizeWidget = { id, sx, sy -> viewModel.resizeWidget(id, sx, sy) },
                        onToggleEditMode = { viewModel.setEditMode(it) },
                        onAddHomePage = { viewModel.addHomePage() },
                        onReorderHomePage = { from, to -> viewModel.reorderHomePage(from, to) },
                        onDeleteHomePage = { page -> viewModel.deleteHomePage(page) },
                        onToggleSelectItem = { id -> viewModel.toggleSelectItem(id) },
                        onClearSelection = { viewModel.clearSelection() },
                        onGroupSelectedIntoFolder = { viewModel.groupSelectedIntoFolder() },
                        onRemoveSelectedItems = { viewModel.removeSelectedItems() },
                        onLaunchGoogleSearch = {
                            val googleIntent = Intent(Intent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            val ok = runCatching { startActivity(googleIntent); true }.getOrDefault(false)
                            if (!ok) viewModel.setShowSearchOverlay(true)
                        },
                        onOpenWidgetPicker = { viewModel.setShowWidgetPicker(true) },
                        onOpenWallpaperPicker = { showWallpaperPicker = true },
                        onOpenSettings = { showSettings = true },
                        onOpenDrawer = {
                            scope.launch {
                                drawerProgress.animateTo(1f, LumenMotion.fluid(state.preferences.animationSpeed, state.reducedMotion))
                            }
                        },
                        onDrawerDragDelta = { delta ->
                            scope.launch {
                                val next = (drawerProgress.value + delta / 900f).coerceIn(0f, 1f)
                                drawerProgress.snapTo(next)
                            }
                        },
                        onDrawerDragEnd = { velocitySignal ->
                            scope.launch {
                                val open = drawerProgress.value > 0.25f || velocitySignal > 70f
                                drawerProgress.animateTo(
                                    if (open) 1f else 0f,
                                    LumenMotion.fluid(state.preferences.animationSpeed, state.reducedMotion)
                                )
                            }
                        },
                        onExecuteGesture = { action ->
                            viewModel.executeGesture(action) {
                                scope.launch {
                                    drawerProgress.animateTo(1f, LumenMotion.fluid(state.preferences.animationSpeed, state.reducedMotion))
                                }
                            }
                        },
                        onToggleFeedCollapse = { viewModel.toggleSmartFeedCardCollapse(it) },
                        onMoveFeedCard = { type, dir -> viewModel.moveSmartFeedCard(type, dir) }
                    )

                    AppDrawerSheet(
                        openFraction = drawerProgress.value,
                        apps = state.apps,
                        searchQuery = state.searchQuery,
                        selectedCategory = state.selectedCategory,
                        searchResults = state.searchResults,
                        preferences = state.preferences,
                        iconLoader = container.iconLoaderPipeline,
                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                        onSelectCategory = { viewModel.selectCategory(it) },
                        onToggleSortMode = {
                            viewModel.updatePreferences { prefs ->
                                val next = if (prefs.drawerSortMode == DrawerSortMode.ALPHABETICAL) {
                                    DrawerSortMode.MOST_USED
                                } else DrawerSortMode.ALPHABETICAL
                                prefs.copy(drawerSortMode = next)
                            }
                        },
                        onLaunchApp = { app, v, b -> viewModel.launchApp(app, v, b) },
                        onLongPressApp = { app -> viewModel.openShortcutPopup(app, null) },
                        onAddAppToHome = { app ->
                            viewModel.addAppToHome(app, (pagerState.currentPage - 1).coerceAtLeast(0))
                            scope.launch { drawerProgress.animateTo(0f) }
                        },
                        onLaunchShortcut = { sc, v, b -> viewModel.launchShortcut(sc.packageName, sc.id, sc.userSerial, v, b) },
                        onOpenSettingResult = {
                            scope.launch { drawerProgress.snapTo(0f) }
                            showSettings = true
                        },
                        onClose = {
                            scope.launch {
                                drawerProgress.animateTo(0f, LumenMotion.fluid(state.preferences.animationSpeed, state.reducedMotion))
                            }
                        }
                    )

                    FolderOverlay(
                        folder = openFolder,
                        appsByKey = appsByKey,
                        preferences = state.preferences,
                        iconLoader = container.iconLoaderPipeline,
                        isEditMode = state.isEditMode,
                        onRenameFolder = { id, title -> viewModel.renameFolder(id, title) },
                        onSetFolderTint = { id, tint -> viewModel.setFolderTint(id, tint) },
                        onLaunchChild = { child, v, b ->
                            val entry = appsByKey[child.componentKey]
                            if (entry != null) viewModel.launchApp(entry, v, b)
                        },
                        onRemoveChild = { fId, cId -> viewModel.removeChildFromFolder(fId, cId) },
                        onDismiss = { viewModel.openFolder(null) }
                    )

                    ShortcutPopupOverlay(
                        app = state.shortcutPopupApp,
                        shortcuts = state.shortcutPopupItems,
                        homeItemId = state.shortcutPopupHomeItemId,
                        onLaunchShortcut = { sc, v, b -> viewModel.launchShortcut(sc.packageName, sc.id, sc.userSerial, v, b) },
                        onAddToHome = { app ->
                            viewModel.addAppToHome(app, (pagerState.currentPage - 1).coerceAtLeast(0))
                            scope.launch { drawerProgress.animateTo(0f) }
                        },
                        onAppInfo = { app ->
                            container.launcherAppsMonitor.openAppInfo(
                                android.content.ComponentName(app.packageName, app.className),
                                app.userSerial
                            )
                        },
                        onUninstall = { app ->
                            container.launcherAppsMonitor.uninstallPackage(app.packageName, app.userSerial)
                        },
                        onToggleHide = { app -> viewModel.hideApp(app, !app.isHidden) },
                        onToggleLock = { app -> viewModel.lockApp(app, !app.isLocked) },
                        onRenameApp = { app, label -> viewModel.renameApp(app, label) },
                        onPickCustomIcon = { app ->
                            pendingCustomIconApp = app
                            customIconPickerLauncher.launch(arrayOf("image/*"))
                        },
                        onResetCustomIcon = { app -> viewModel.setCustomAppIcon(app, null) },
                        onRemoveFromHome = { homeId -> viewModel.removeHomeItem(homeId) },
                        onSelectItem = { homeId -> viewModel.toggleSelectItem(homeId) },
                        onDismiss = { viewModel.dismissShortcutPopup() }
                    )

                    UniversalSearchOverlay(
                        visible = state.showSearchOverlay,
                        query = state.searchQuery,
                        searchResults = state.searchResults,
                        preferences = state.preferences,
                        iconLoader = container.iconLoaderPipeline,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onLaunchApp = { app, v, b -> viewModel.launchApp(app, v, b) },
                        onLaunchShortcut = { sc, v, b -> viewModel.launchShortcut(sc.packageName, sc.id, sc.userSerial, v, b) },
                        onOpenSettingResult = { showSettings = true },
                        onDismiss = { viewModel.setShowSearchOverlay(false) }
                    )

                    if (state.showWidgetPicker) {
                        AppWidgetPickerSheet(
                            widgetHost = container.appWidgetHost,
                            gridColumns = state.preferences.gridColumns,
                            gridRows = state.preferences.gridRows,
                            onSelectWidget = { desc ->
                                viewModel.setShowWidgetPicker(false)
                                startAddWidgetFlow(desc)
                            },
                            onDismiss = { viewModel.setShowWidgetPicker(false) }
                        )
                    }

                    if (showWallpaperPicker) {
                        WallpaperPickerSheet(
                            onApplyBundled = { resId -> viewModel.applyBundledWallpaper(resId) },
                            onOpenSystemPicker = {
                                runCatching {
                                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose Wallpaper"))
                                }
                            },
                            onDismiss = { showWallpaperPicker = false }
                        )
                    }

                    AnimatedVisibility(visible = showSettings, enter = fadeIn(), exit = fadeOut()) {
                        SettingsScreen(
                            preferences = state.preferences,
                            hiddenOrLockedApps = state.apps.filter { it.isHidden || it.isLocked },
                            installedIconPacks = iconPacks,
                            isDefaultLauncher = isDefaultLauncherState,
                            onUpdatePrefs = { transform -> viewModel.updatePreferences(transform) },
                            onUnhideApp = { app -> viewModel.hideApp(app, false) },
                            onUnlockApp = { app -> viewModel.lockApp(app, false) },
                            onExportBackup = { exportBackupLauncher.launch("lumen-layout-backup.json") },
                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/json")) },
                            onResetLayout = { viewModel.resetToDefaults() },
                            onMakeDefaultLauncher = { startActivity(DefaultLauncherHelper.createDefaultLauncherIntent(this@LauncherActivity)) },
                            onOpenWallpaperPicker = { showWallpaperPicker = true },
                            onClose = { showSettings = false }
                        )
                    }

                    if (!state.preferences.onboardingCompleted) {
                        OnboardingFlow(
                            hasNotificationListener = hasNotificationListenerState,
                            hasAccessibilityEnabled = hasAccessibilityEnabledState,
                            isDefaultLauncher = isDefaultLauncherState,
                            onRequestNotificationListener = {
                                runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                            },
                            onRequestAccessibility = {
                                runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                            },
                            onRequestDefaultLauncher = {
                                startActivity(DefaultLauncherHelper.createDefaultLauncherIntent(this@LauncherActivity))
                            },
                            onComplete = {
                                viewModel.updatePreferences { it.copy(onboardingCompleted = true) }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as LumenApplication).container.appWidgetHost.safeStartListening()
    }

    override fun onResume() {
        super.onResume()
        refreshSystemPermissionStates()
        if (::viewModel.isInitialized) {
            viewModel.refreshSmartFeed()
        }
    }

    override fun onStop() {
        super.onStop()
        (application as LumenApplication).container.appWidgetHost.safeStopListening()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomeButtonPressed()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET && pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val desc = pendingWidgetDescriptor
            val widgetId = pendingWidgetId
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingWidgetDescriptor = null
            if (resultCode == Activity.RESULT_OK && desc != null) {
                viewModel.addWidgetToHome(
                    appWidgetId = widgetId,
                    providerComponent = desc.info.provider.flattenToString(),
                    spanX = desc.minSpanX,
                    spanY = desc.minSpanY,
                    pageIndex = currentHomePageIndex
                )
            } else {
                runCatching {
                    (application as LumenApplication).container.appWidgetHost.deleteAppWidgetId(widgetId)
                }
            }
        }
    }

    private fun refreshSystemPermissionStates() {
        isDefaultLauncherState = DefaultLauncherHelper.isDefaultLauncher(this)
        hasNotificationListenerState = LumenNotificationListenerService.isPermissionGranted(this)
        hasAccessibilityEnabledState = LumenAccessibilityService.isEnabled(this)
        hasCalendarPermissionState = (application as LumenApplication).container.smartFeedRepository.hasCalendarPermission()
    }

    private fun startAddWidgetFlow(desc: WidgetProviderDescriptor) {
        val host = (application as LumenApplication).container.appWidgetHost
        val id = host.allocateAppWidgetId()
        pendingWidgetId = id
        pendingWidgetDescriptor = desc
        if (host.canBindOrRequest(id, desc.info)) {
            launchWidgetConfigureOrPlace(id, desc)
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, desc.info.provider)
            }
            widgetBindLauncher.launch(intent)
        }
    }

    private fun launchWidgetConfigureOrPlace(widgetId: Int, desc: WidgetProviderDescriptor) {
        if (desc.info.configure != null) {
            val launched = runCatching {
                (application as LumenApplication).container.appWidgetHost
                    .startAppWidgetConfigureActivityForResult(this, widgetId, 0, REQUEST_CONFIGURE_WIDGET, null)
                true
            }.getOrDefault(false)
            if (!launched) {
                viewModel.addWidgetToHome(
                    appWidgetId = widgetId,
                    providerComponent = desc.info.provider.flattenToString(),
                    spanX = desc.minSpanX,
                    spanY = desc.minSpanY,
                    pageIndex = currentHomePageIndex
                )
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                pendingWidgetDescriptor = null
            }
        } else {
            viewModel.addWidgetToHome(
                appWidgetId = widgetId,
                providerComponent = desc.info.provider.flattenToString(),
                spanX = desc.minSpanX,
                spanY = desc.minSpanY,
                pageIndex = currentHomePageIndex
            )
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingWidgetDescriptor = null
        }
    }

    private fun authenticateAndLaunch(app: AppEntry, bounds: android.graphics.Rect?) {
        val mgr = BiometricManager.from(this)
        val canAuth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mgr.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            val biometricAvailable = mgr.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            val deviceSecure = (getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure
            if (biometricAvailable || deviceSecure) {
                BiometricManager.BIOMETRIC_SUCCESS
            } else {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
            }
        }
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            Toast.makeText(
                this,
                "Authentication unavailable. The app remains locked.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.performAppLaunch(app, null, bounds)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ${app.displayLabel}")
            .setSubtitle("Verify to open locked app")
            .setDeviceCredentialAllowed(true)
            .build()
        prompt.authenticate(info)
    }
}
