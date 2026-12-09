package com.freestream.app

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.repository.AnimeRepository
import com.freestream.app.ui.components.IosAlertDialog
import com.freestream.app.ui.components.IosGlassTabBar
import com.freestream.app.ui.components.IosTabItem
import com.freestream.app.ui.screens.detail.AnimeDetailScreen
import com.freestream.app.ui.screens.detail.AnimeDetailViewModel
import com.freestream.app.ui.screens.explore.ExploreScreen
import com.freestream.app.ui.screens.explore.ExploreViewModel
import com.freestream.app.ui.screens.home.HomeScreen
import com.freestream.app.ui.screens.home.HomeViewModel
import com.freestream.app.ui.screens.library.LibraryScreen
import com.freestream.app.ui.screens.library.LibraryViewModel
import com.freestream.app.ui.screens.player.PlayerScreen
import com.freestream.app.ui.screens.player.PlayerViewModel
import com.freestream.app.ui.screens.settings.AboutScreen
import com.freestream.app.ui.screens.settings.SettingsScreen
import com.freestream.app.ui.theme.ExpressiveMotion
import com.freestream.app.ui.theme.FreeStreamTheme
import com.freestream.app.ui.theme.LocalIsDarkTheme
import com.freestream.app.updater.UpdateManager
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

class MainActivity : ComponentActivity() {

    private lateinit var updateManager: UpdateManager
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private var hasCheckedForUpdates = false
    private var lastAutoUpdateEnabled = false
    private var isAutoUpdateEnabled by mutableStateOf(false)
    private var availableUpdate: UpdateManager.UpdateInfo? by mutableStateOf(null)
    private var pendingUpdateDialog: UpdateManager.UpdateInfo? by mutableStateOf(null)

    private var isInPipMode by mutableStateOf(false)
    private var isPipEligible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateManager = UpdateManager(applicationContext)
        isAutoUpdateEnabled = UpdateManager.isAutoUpdateEnabled(this)
        lastAutoUpdateEnabled = isAutoUpdateEnabled
        UpdateManager.syncState(this)
        UpdateManager.cleanupOldUpdateApks(applicationContext)

        enableEdgeToEdge()
        val repository = (application as FreeStreamApp).repository
        setContent {
            val themeMode by AppPreferences.themeModeState
            val dynamicColorEnabled by AppPreferences.dynamicColorEnabledState
            FreeStreamTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColorEnabled
            ) {
                val updateStatus by UpdateManager.updateStatusState
                FreeStreamRoot(
                    repository = repository,
                    appVersion = currentAppVersion(),
                    isInPipMode = isInPipMode,
                    onPipEligibleChanged = { eligible -> isPipEligible = eligible },
                    onRequestEnterPip = { enterPipIfPossible() },
                    isAutoUpdateEnabled = isAutoUpdateEnabled,
                    updateStatus = updateStatus,
                    availableUpdate = availableUpdate,
                    pendingUpdateDialog = pendingUpdateDialog,
                    onShowUpdateDialog = { pendingUpdateDialog = availableUpdate },
                    onDismissUpdateDialog = { pendingUpdateDialog = null },
                    onConfirmUpdate = {
                        val updateToInstall = pendingUpdateDialog ?: availableUpdate ?: return@FreeStreamRoot
                        startUpdateFlow(updateToInstall)
                    },
                    onCheckUpdateManual = { checkForUpdatesManual() },
                    onAutoUpdateToggled = { enabled ->
                        isAutoUpdateEnabled = enabled
                        UpdateManager.setAutoUpdateEnabled(this, enabled)
                        if (enabled) {
                            val existingUpdate = availableUpdate
                            if (existingUpdate != null) {
                                availableUpdate = null
                                pendingUpdateDialog = existingUpdate
                            }
                            hasCheckedForUpdates = false
                            checkForUpdatesIfNeeded()
                        } else {
                            pendingUpdateDialog?.let {
                                availableUpdate = it
                                pendingUpdateDialog = null
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPipEligible && AppPreferences.pipEnabledState.value) {
            enterPipIfPossible()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onStart() {
        super.onStart()
        UpdateManager.syncState(this)
        checkForUpdatesIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        val currentAuto = UpdateManager.isAutoUpdateEnabled(this)
        isAutoUpdateEnabled = currentAuto
        if (currentAuto && !lastAutoUpdateEnabled) {
            hasCheckedForUpdates = false
        }
        lastAutoUpdateEnabled = currentAuto
        resumePendingInstallIfPossible()
    }

    override fun onStop() {
        hasCheckedForUpdates = false
        super.onStop()
    }

    private fun currentAppVersion(): String {
        return runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: BuildConfig.VERSION_NAME
        }.getOrDefault(BuildConfig.VERSION_NAME)
    }

    private fun checkForUpdatesIfNeeded() {
        if (hasCheckedForUpdates) return
        hasCheckedForUpdates = true

        updateManager.checkForUpdates(
            currentVersion = currentAppVersion(),
            onUpdateAvailable = { update ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    UpdateManager.setUpdateStatus(this, UpdateManager.STATUS_IDLE)
                    if (UpdateManager.isAutoUpdateEnabled(this)) {
                        availableUpdate = null
                        pendingUpdateDialog = update
                    } else {
                        availableUpdate = update
                    }
                }
            },
            onUpToDate = {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    availableUpdate = null
                    UpdateManager.setUpdateStatus(this, UpdateManager.STATUS_IDLE)
                }
            },
            onError = { error ->
                runOnUiThread {
                    Log.w("Update", error)
                }
            }
        )
    }

    private fun checkForUpdatesManual() {
        updateManager.checkForUpdates(
            currentVersion = currentAppVersion(),
            onUpdateAvailable = { update ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    UpdateManager.setUpdateStatus(this, UpdateManager.STATUS_IDLE)
                    availableUpdate = null
                    pendingUpdateDialog = update
                }
            },
            onUpToDate = {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    availableUpdate = null
                    UpdateManager.setUpdateStatus(this, UpdateManager.STATUS_IDLE)
                    Toast.makeText(
                        this,
                        "Aplikasi sudah versi terbaru (v${currentAppVersion()})",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onError = { error ->
                runOnUiThread {
                    Log.w("Update", error)
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    Toast.makeText(
                        this,
                        "Gagal memeriksa pembaruan. Coba lagi nanti.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    private fun startUpdateFlow(updateInfo: UpdateManager.UpdateInfo) {
        pendingUpdateDialog = null
        availableUpdate = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        updateManager.downloadUpdate(updateInfo)
        Toast.makeText(
            this,
            "Mengunduh pembaruan v${updateInfo.newVersion}...",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun resumePendingInstallIfPossible() {
        val pendingUri = updateManager.consumePendingInstallUri() ?: return
        if (updateManager.canInstallPackages()) {
            UpdateManager.setUpdateStatus(this, UpdateManager.STATUS_READY)
            updateManager.installApk(pendingUri)
        } else {
            UpdateManager.setUpdateStatus(this, UpdateManager.STATUS_WAITING_PERMISSION)
            updateManager.savePendingInstallUri(pendingUri)
        }
    }
}

@Composable
private fun FreeStreamRoot(
    repository: AnimeRepository,
    appVersion: String,
    isInPipMode: Boolean,
    onPipEligibleChanged: (Boolean) -> Unit,
    onRequestEnterPip: () -> Unit,
    isAutoUpdateEnabled: Boolean,
    updateStatus: String,
    availableUpdate: UpdateManager.UpdateInfo?,
    pendingUpdateDialog: UpdateManager.UpdateInfo?,
    onShowUpdateDialog: () -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onConfirmUpdate: () -> Unit,
    onCheckUpdateManual: () -> Unit,
    onAutoUpdateToggled: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val isOnMainTabs = backStackEntry?.destination?.route == "main_tabs"

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingExploreGenre by rememberSaveable { mutableStateOf<String?>(null) }

    // Persistent YouTube-style in-app player overlay state
    var activePlayerSlug by rememberSaveable { mutableStateOf<String?>(null) }
    var activePlayerEpisodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var isMiniPlayer by rememberSaveable { mutableStateOf(false) }

    val tabItems = listOf(
        IosTabItem(label = "Beranda", icon = Icons.Rounded.PlayCircle),
        IosTabItem(label = "Jelajah", icon = Icons.Rounded.Explore),
        IosTabItem(label = "Pustaka", icon = Icons.Rounded.Bookmark),
        IosTabItem(label = "Pengaturan", icon = Icons.Rounded.Settings)
    )

    fun navigateToDetail(slug: String) {
        navController.navigate("detail/${Uri.encode(slug)}")
    }

    fun navigateToPlayer(slug: String, episodeId: String) {
        activePlayerSlug = slug
        activePlayerEpisodeId = episodeId
        isMiniPlayer = false
    }

    fun navigateToGenreInExplore(genre: String) {
        pendingExploreGenre = genre
        selectedTab = 1
        navController.popBackStack("main_tabs", inclusive = false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "main_tabs",
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                scaleIn(
                    initialScale = 0.92f,
                    animationSpec = ExpressiveMotion.defaultSpatial()
                ) + slideInVertically(
                    animationSpec = ExpressiveMotion.defaultSpatial()
                ) { it / 16 } + fadeIn(
                    animationSpec = ExpressiveMotion.defaultEffects()
                )
            },
            exitTransition = {
                scaleOut(
                    targetScale = 0.96f,
                    animationSpec = ExpressiveMotion.defaultSpatial()
                ) + fadeOut(
                    animationSpec = ExpressiveMotion.fastEffects()
                )
            },
            popEnterTransition = {
                scaleIn(
                    initialScale = 0.96f,
                    animationSpec = ExpressiveMotion.defaultSpatial()
                ) + fadeIn(
                    animationSpec = ExpressiveMotion.defaultEffects()
                )
            },
            popExitTransition = {
                scaleOut(
                    targetScale = 0.92f,
                    animationSpec = ExpressiveMotion.defaultSpatial()
                ) + slideOutVertically(
                    animationSpec = ExpressiveMotion.defaultSpatial()
                ) { it / 16 } + fadeOut(
                    animationSpec = ExpressiveMotion.fastEffects()
                )
            }
        ) {
            composable("main_tabs") {
                val homeVm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(repository))
                val exploreVm: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory(repository))
                val libraryVm: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory(repository))
                val context = LocalContext.current
                var lastBackPressedAt by remember { mutableLongStateOf(0L) }
                val isFullPlayerOpen = activePlayerSlug != null && activePlayerEpisodeId != null && !isMiniPlayer

                BackHandler(enabled = !isFullPlayerOpen) {
                    if (selectedTab != 0) {
                        selectedTab = 0
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressedAt <= 2_000L) {
                            (context as? Activity)?.finish()
                        } else {
                            lastBackPressedAt = now
                            Toast.makeText(
                                context,
                                "Tekan sekali lagi untuk keluar",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

                LaunchedEffect(pendingExploreGenre) {
                    val genre = pendingExploreGenre ?: return@LaunchedEffect
                    exploreVm.onGenreSelected(genre)
                    pendingExploreGenre = null
                }

                val hazeState = remember { HazeState() }

                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = hazeState),
                        targetState = selectedTab,
                        transitionSpec = {
                            val direction = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(animationSpec = ExpressiveMotion.defaultSpatial()) { fullWidth ->
                                (fullWidth * 0.12f * direction).toInt()
                            } + fadeIn(animationSpec = ExpressiveMotion.fastEffects())) togetherWith
                                (slideOutHorizontally(animationSpec = ExpressiveMotion.defaultSpatial()) { fullWidth ->
                                    (-fullWidth * 0.12f * direction).toInt()
                                } + fadeOut(animationSpec = ExpressiveMotion.fastEffects()))
                        },
                        label = "mainTabSlideFade"
                    ) { currentTab ->
                        when (currentTab) {
                            0 -> HomeScreen(
                                viewModel = homeVm,
                                onAnimeClick = ::navigateToDetail,
                                onResumeEpisodeClick = ::navigateToPlayer,
                                onExploreClick = { selectedTab = 1 },
                                onLibraryClick = { selectedTab = 2 }
                            )

                            1 -> ExploreScreen(
                                viewModel = exploreVm,
                                onAnimeClick = ::navigateToDetail
                            )

                            2 -> LibraryScreen(
                                viewModel = libraryVm,
                                onAnimeClick = ::navigateToDetail,
                                onResumeEpisodeClick = ::navigateToPlayer
                            )

                            else -> SettingsScreen(
                                appVersion = appVersion,
                                isAutoUpdateEnabled = isAutoUpdateEnabled,
                                updateStatus = updateStatus,
                                availableUpdate = availableUpdate,
                                onAutoUpdateToggled = onAutoUpdateToggled,
                                onCheckUpdateManual = onCheckUpdateManual,
                                onShowUpdateDialog = onShowUpdateDialog,
                                onAboutClick = { navController.navigate("about") }
                            )
                        }
                    }

                    val navScrimBase = if (LocalIsDarkTheme.current) {
                        MaterialTheme.colorScheme.background
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }

                    // True GPU Progressive Blur behind status bar (top=100% blur -> bottom=0% blur)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .hazeEffect(state = hazeState) {
                                backgroundColor = navScrimBase
                                blurRadius = 18.dp
                                progressive = HazeProgressive.verticalGradient(
                                    startIntensity = 1f,
                                    endIntensity = 0f
                                )
                                tints = listOf(HazeTint(navScrimBase.copy(alpha = 0.28f)))
                            }
                            .statusBarsPadding()
                            .height(24.dp)
                    )

                    // True GPU Progressive Blur behind floating capsule navbar (top=0% blur -> bottom=100% blur)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(112.dp)
                            .hazeEffect(state = hazeState) {
                                backgroundColor = navScrimBase
                                blurRadius = 18.dp
                                progressive = HazeProgressive.verticalGradient(
                                    startIntensity = 0f,
                                    endIntensity = 1f
                                )
                                tints = listOf(HazeTint(navScrimBase.copy(alpha = 0.24f)))
                            }
                    )

                    IosGlassTabBar(
                        items = tabItems,
                        selectedIndex = selectedTab,
                        onItemClick = { selectedTab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                    )
                }
            }

            composable(
                route = "detail/{slug}",
                arguments = listOf(navArgument("slug") { type = NavType.StringType })
            ) { entry ->
                val slug = entry.arguments?.getString("slug").orEmpty()
                val vm: AnimeDetailViewModel = viewModel(
                    key = "detail_$slug",
                    factory = AnimeDetailViewModel.Factory(slug, repository)
                )
                AnimeDetailScreen(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onAnimeClick = ::navigateToDetail,
                    onGenreClick = ::navigateToGenreInExplore,
                    onEpisodeClick = ::navigateToPlayer
                )
            }

            composable("about") {
                AboutScreen(
                    appVersion = appVersion,
                    onBackClick = { navController.popBackStack() }
                )
            }
        }

        // Persistent In-App Player Overlay (Full Watch Screen <-> YouTube-style Mini Player)
        val playerSlug = activePlayerSlug
        val playerEpisodeId = activePlayerEpisodeId
        if (playerSlug != null && playerEpisodeId != null) {
            val appContext = LocalContext.current.applicationContext
            androidx.compose.runtime.key(playerSlug, playerEpisodeId) {
                val playerVm: PlayerViewModel = viewModel(
                    key = "player_${playerSlug}_$playerEpisodeId",
                    factory = PlayerViewModel.Factory(appContext, playerSlug, playerEpisodeId, repository)
                )
                PlayerScreen(
                    viewModel = playerVm,
                    isMiniPlayer = isMiniPlayer,
                    hasBottomTabBar = isOnMainTabs,
                    isInPipMode = isInPipMode,
                    onPipEligibleChanged = onPipEligibleChanged,
                    onRequestEnterPip = onRequestEnterPip,
                    onMinimizeClick = { isMiniPlayer = true },
                    onExpandClick = { isMiniPlayer = false },
                    onCloseClick = {
                        activePlayerSlug = null
                        activePlayerEpisodeId = null
                        isMiniPlayer = false
                        onPipEligibleChanged(false)
                    }
                )
            }
        }
    }

    if (pendingUpdateDialog != null && !isInPipMode) {
        IosAlertDialog(
            title = "Pembaruan Tersedia",
            message = "Versi baru FreeStream v${pendingUpdateDialog.newVersion} sudah tersedia. Unduh dan pasang sekarang?",
            confirmText = "Perbarui",
            dismissText = "Nanti",
            onConfirm = onConfirmUpdate,
            onDismiss = onDismissUpdateDialog
        )
    }
}
