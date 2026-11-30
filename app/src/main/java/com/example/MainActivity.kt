package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.CyberLime
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VortexBoostTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    LAUNCHER("Launcher"),
    TOUCH("Touch & Hz")
}

class VortexViewModel(application: Application) : AndroidViewModel(application) {
    val shizukuHelper = ShizukuHelper(application)
    val gameRepository = GameRepository(application)
    val boostManager = BoostManager(application, shizukuHelper, gameRepository)
    val touchManager = TouchManager(shizukuHelper, gameRepository)

    val shizukuStatus: StateFlow<ShizukuStatus> = shizukuHelper.status

    private val _games = MutableStateFlow<List<GameAppInfo>>(emptyList())
    val games: StateFlow<List<GameAppInfo>> = _games.asStateFlow()

    private val _isLoadingGames = MutableStateFlow(true)
    val isLoadingGames: StateFlow<Boolean> = _isLoadingGames.asStateFlow()

    private val _allLaunchableApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val allLaunchableApps: StateFlow<List<InstalledAppItem>> = _allLaunchableApps.asStateFlow()

    private val _backgroundCandidates = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val backgroundCandidates: StateFlow<List<InstalledAppItem>> = _backgroundCandidates.asStateFlow()

    private val _lastTouchMessage = MutableStateFlow<String?>(null)
    val lastTouchMessage: StateFlow<String?> = _lastTouchMessage.asStateFlow()

    val killPackages: StateFlow<Set<String>> = gameRepository.killPackagesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val boostBackup: StateFlow<BoostBackupState> = gameRepository.boostBackupFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BoostBackupState()
    )

    val touchBackup: StateFlow<TouchBackupState> = gameRepository.touchBackupFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TouchBackupState()
    )

    val currentPointerSpeed: StateFlow<Int> = gameRepository.currentPointerSpeedFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 4
    )

    val currentRefreshRate: StateFlow<Int> = gameRepository.currentRefreshRateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 60
    )

    init {
        shizukuHelper.registerListeners()
        refreshInstalledApps()
    }

    override fun onCleared() {
        shizukuHelper.unregisterListeners()
        super.onCleared()
    }

    fun refreshShizuku() {
        shizukuHelper.refreshStatus()
    }

    fun requestShizukuPermission() {
        shizukuHelper.requestPermission()
    }

    fun openShizukuApp() {
        shizukuHelper.openShizukuApp()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _isLoadingGames.value = true
            _games.value = gameRepository.loadGames()
            _allLaunchableApps.value = gameRepository.loadAllLaunchableApps()
            _backgroundCandidates.value = gameRepository.loadBackgroundAppCandidates()
            _isLoadingGames.value = false
        }
    }

    fun saveGameProfile(profile: GameProfile, onDone: (String) -> Unit) {
        viewModelScope.launch {
            gameRepository.saveGameProfile(profile)
            _games.value = gameRepository.loadGames()
            onDone("Saved profile for ${gameRepository.getAppLabel(profile.packageName)}")
        }
    }

    fun addManualGame(packageName: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            gameRepository.addManualGame(packageName)
            _games.value = gameRepository.loadGames()
            onDone("Added ${gameRepository.getAppLabel(packageName)} to launcher")
        }
    }

    fun removeManualGame(packageName: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            gameRepository.removeManualGame(packageName)
            _games.value = gameRepository.loadGames()
            onDone("Removed ${gameRepository.getAppLabel(packageName)}")
        }
    }

    fun updateKillPackages(packages: Set<String>, onDone: (String) -> Unit) {
        viewModelScope.launch {
            gameRepository.setKillPackages(packages)
            onDone("Updated kill list (${packages.size} background apps)")
        }
    }

    fun launchGameWithProfile(
        game: GameAppInfo,
        hasOverlayPermission: Boolean,
        onStatus: (String) -> Unit,
        onStartLaunchIntent: (String) -> Boolean
    ) {
        viewModelScope.launch {
            val profile = game.profile
            val touchRes = touchManager.applyTouchSettings(
                pointerSpeed = profile.pointerSpeed,
                refreshRateHz = profile.refreshRateHz
            )

            val boostMessage = if (profile.boostEnabled) {
                boostManager.applyBoost(game.packageName).message
            } else {
                "Boost skipped (disabled in profile)"
            }

            gameRepository.updateLastPlayed(game.packageName)
            _games.value = gameRepository.loadGames()

            if (hasOverlayPermission) {
                OverlayService.start(
                    context = getApplication(),
                    gamePackage = game.packageName,
                    gameName = game.appName
                )
            }

            val launched = onStartLaunchIntent(game.packageName)
            if (!launched) {
                onStatus("Unable to launch ${game.appName}")
            } else {
                val overlayNote = if (hasOverlayPermission) "Overlay active" else "Grant overlay for floating HUD"
                onStatus("$boostMessage • ${touchRes.pointerSpeed}/${touchRes.refreshRateHz}Hz • $overlayNote")
            }
        }
    }

    fun restoreBoost(onStatus: (String) -> Unit) {
        viewModelScope.launch {
            val boostResult = boostManager.restoreBoost()
            val touchResult = touchManager.restoreSavedSettings()
            OverlayService.stop(getApplication())
            onStatus("${boostResult.message} • ${touchResult.message}")
        }
    }

    fun applyTouchSettings(pointerSpeed: Int, refreshRateHz: Int, onStatus: (String) -> Unit) {
        viewModelScope.launch {
            val result = touchManager.applyTouchSettings(pointerSpeed, refreshRateHz)
            _lastTouchMessage.value = result.message
            onStatus(result.message)
        }
    }

    fun applyTouchPreset(preset: TouchPreset, onStatus: (String) -> Unit) {
        viewModelScope.launch {
            val result = touchManager.applyPreset(preset)
            _lastTouchMessage.value = "${preset.title}: ${result.message}"
            onStatus("${preset.title}: ${result.message}")
        }
    }

    fun resetTouchDefault(onStatus: (String) -> Unit) {
        viewModelScope.launch {
            val result = touchManager.resetToDefault()
            _lastTouchMessage.value = result.message
            onStatus(result.message)
        }
    }

    fun restoreTouchSettings(onStatus: (String) -> Unit) {
        viewModelScope.launch {
            val result = touchManager.restoreSavedSettings()
            _lastTouchMessage.value = result.message
            onStatus(result.message)
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VortexBoostTheme {
                VortexBoostRoot()
            }
        }
    }
}

@Composable
private fun VortexBoostRoot(
    viewModel: VortexViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()
    val isLoadingGames by viewModel.isLoadingGames.collectAsStateWithLifecycle()
    val allLaunchableApps by viewModel.allLaunchableApps.collectAsStateWithLifecycle()
    val backgroundCandidates by viewModel.backgroundCandidates.collectAsStateWithLifecycle()
    val killPackages by viewModel.killPackages.collectAsStateWithLifecycle()
    val boostBackup by viewModel.boostBackup.collectAsStateWithLifecycle()
    val touchBackup by viewModel.touchBackup.collectAsStateWithLifecycle()
    val currentPointerSpeed by viewModel.currentPointerSpeed.collectAsStateWithLifecycle()
    val currentRefreshRate by viewModel.currentRefreshRate.collectAsStateWithLifecycle()
    val lastTouchMessage by viewModel.lastTouchMessage.collectAsStateWithLifecycle()

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.LAUNCHER) }
    var bypassPairingToPreview by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                viewModel.refreshShizuku()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openOverlaySettings = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
        Unit
    }

    val showMessage: (String) -> Unit = { msg ->
        coroutineScope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val showPairingScreen = shizukuStatus != ShizukuStatus.READY && !bypassPairingToPreview

    if (showPairingScreen) {
        ShizukuPairingGuideScreen(
            status = shizukuStatus,
            hasOverlayPermission = hasOverlayPermission,
            onOpenShizuku = { viewModel.openShizukuApp() },
            onRequestPermission = { viewModel.requestShizukuPermission() },
            onRecheck = {
                viewModel.refreshShizuku()
                if (viewModel.shizukuStatus.value != ShizukuStatus.READY) {
                    showMessage("Shizuku is still not ready (${viewModel.shizukuStatus.value.name})")
                }
            },
            onRequestOverlay = openOverlaySettings,
            onContinuePreview = { bypassPairingToPreview = true }
        )
        return
    }

    if (bypassPairingToPreview && shizukuStatus != ShizukuStatus.READY) {
        BackHandler {
            bypassPairingToPreview = false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (tab == MainTab.LAUNCHER) {
                                            Icons.Rounded.SportsEsports
                                        } else {
                                            Icons.Rounded.TouchApp
                                        },
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (tab == MainTab.LAUNCHER) {
                                            Icons.Rounded.SportsEsports
                                        } else {
                                            Icons.Rounded.TouchApp
                                        },
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 36.dp)
                ) {
                    when (selectedTab) {
                        MainTab.LAUNCHER -> GameLauncherScreen(
                            games = games,
                            isLoading = isLoadingGames,
                            shizukuStatus = shizukuStatus,
                            hasOverlayPermission = hasOverlayPermission,
                            boostBackup = boostBackup,
                            killPackages = killPackages,
                            allLaunchableApps = allLaunchableApps,
                            backgroundCandidates = backgroundCandidates,
                            onLaunchGame = { game ->
                                if (!hasOverlayPermission) {
                                    openOverlaySettings()
                                }
                                viewModel.launchGameWithProfile(
                                    game = game,
                                    hasOverlayPermission = Settings.canDrawOverlays(context),
                                    onStatus = showMessage,
                                    onStartLaunchIntent = { pkg ->
                                        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                                        if (launchIntent != null) {
                                            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            runCatching { context.startActivity(launchIntent) }.isSuccess
                                        } else {
                                            false
                                        }
                                    }
                                )
                            },
                            onSaveProfile = { profile ->
                                viewModel.saveGameProfile(profile, showMessage)
                            },
                            onAddManualGame = { pkg ->
                                viewModel.addManualGame(pkg, showMessage)
                            },
                            onRemoveManualGame = { pkg ->
                                viewModel.removeManualGame(pkg, showMessage)
                            },
                            onUpdateKillPackages = { pkgs ->
                                viewModel.updateKillPackages(pkgs, showMessage)
                            },
                            onRestoreBoost = {
                                viewModel.restoreBoost(showMessage)
                            },
                            onRequestOverlayPermission = openOverlaySettings,
                            onOpenPairingGuide = { bypassPairingToPreview = false },
                            onRefreshGames = { viewModel.refreshInstalledApps() }
                        )

                        MainTab.TOUCH -> TouchSettingsScreen(
                            currentPointerSpeed = currentPointerSpeed,
                            currentRefreshRateHz = currentRefreshRate,
                            touchBackup = touchBackup,
                            shizukuStatus = shizukuStatus,
                            lastStatusMessage = lastTouchMessage,
                            onApplyTouchSettings = { speed, hz ->
                                viewModel.applyTouchSettings(speed, hz, showMessage)
                            },
                            onApplyPreset = { preset ->
                                viewModel.applyTouchPreset(preset, showMessage)
                            },
                            onResetDefault = {
                                viewModel.resetTouchDefault(showMessage)
                            },
                            onRestoreOldSettings = {
                                viewModel.restoreTouchSettings(showMessage)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShizukuPairingGuideScreen(
    status: ShizukuStatus,
    hasOverlayPermission: Boolean,
    onOpenShizuku: () -> Unit,
    onRequestPermission: () -> Unit,
    onRecheck: () -> Unit,
    onRequestOverlay: () -> Unit,
    onContinuePreview: () -> Unit
) {
    Surface(
        color = ObsidianVoid,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 44.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            .border(1.dp, ElectricCyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "SHIZUKU PAIRING GUIDE",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No root required • ADB Shell Bridge",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                }

                // Current status card
                val (statusTitle, statusDesc) = when (status) {
                    ShizukuStatus.NOT_INSTALLED ->
                        "Shizuku App Not Installed" to "Install the official Shizuku app to execute game boost, force-stop, DND, and touch sensitivity commands without root."
                    ShizukuStatus.NOT_RUNNING ->
                        "Shizuku Service Not Running" to "Shizuku is installed, but its background binder is not active yet. Start Shizuku via Wireless Debugging or ADB."
                    ShizukuStatus.PERMISSION_REQUIRED ->
                        "Authorization Required" to "Shizuku is running! Grant Vortex Boost permission to send shell commands."
                    ShizukuStatus.READY ->
                        "Shizuku Active" to "Connected and ready."
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalAmber
                        )
                        Text(
                            text = statusDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Step-by-step instructions
                PairingStepCard(
                    stepNumber = "01",
                    title = "Install & Open Shizuku",
                    description = "Get Shizuku from Google Play or GitHub releases (moe.shizuku.privileged.api).",
                    icon = Icons.Rounded.OpenInNew
                )
                PairingStepCard(
                    stepNumber = "02",
                    title = "Enable Wireless Debugging",
                    description = "Open Android Settings -> Developer Options -> Wireless Debugging, then tap 'Pair' inside Shizuku.",
                    icon = Icons.Rounded.DeveloperMode
                )
                PairingStepCard(
                    stepNumber = "03",
                    title = "Start Shizuku & Authorize",
                    description = "Tap 'Start' in Shizuku, return here, and tap 'Grant Shizuku Permission'.",
                    icon = Icons.Rounded.VerifiedUser
                )
                PairingStepCard(
                    stepNumber = "04",
                    title = "Allow Floating Bubble Overlay",
                    description = if (hasOverlayPermission) {
                        "SYSTEM_ALERT_WINDOW permission is already granted."
                    } else {
                        "Grant 'Display over other apps' so the draggable FPS & Re-Boost bubble appears while gaming."
                    },
                    icon = Icons.Rounded.Security
                )

                // Primary Action Buttons
                if (status == ShizukuStatus.PERMISSION_REQUIRED) {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyberLime,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("grant_shizuku_permission_button")
                    ) {
                        Text(
                            text = "GRANT SHIZUKU PERMISSION",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Button(
                        onClick = onOpenShizuku,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("open_shizuku_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.OpenInNew, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (status == ShizukuStatus.NOT_INSTALLED) "GET SHIZUKU APP" else "OPEN SHIZUKU APP",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRecheck,
                        border = BorderStroke(1.dp, ObsidianOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("recheck_shizuku_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Re-check")
                    }

                    if (!hasOverlayPermission) {
                        OutlinedButton(
                            onClick = onRequestOverlay,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pairing_grant_overlay_button")
                        ) {
                            Text("Grant Overlay", color = ElectricCyan)
                        }
                    }
                }

                TextButton(
                    onClick = onContinuePreview,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("continue_preview_button")
                ) {
                    Text(
                        text = "Continue to Launcher & Touch UI (Preview Mode)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PairingStepCard(
    stepNumber: String,
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSurface, RoundedCornerShape(16.dp))
            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(ObsidianSurfaceHigh, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CyberLime,
            modifier = Modifier.size(20.dp)
        )
    }
}
