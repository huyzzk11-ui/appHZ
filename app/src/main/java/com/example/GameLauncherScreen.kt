package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyberLime
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TacticalAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameLauncherScreen(
    games: List<GameAppInfo>,
    isLoading: Boolean,
    shizukuStatus: ShizukuStatus,
    hasOverlayPermission: Boolean,
    boostBackup: BoostBackupState,
    killPackages: Set<String>,
    allLaunchableApps: List<InstalledAppItem>,
    backgroundCandidates: List<InstalledAppItem>,
    onLaunchGame: (GameAppInfo) -> Unit,
    onSaveProfile: (GameProfile) -> Unit,
    onAddManualGame: (String) -> Unit,
    onRemoveManualGame: (String) -> Unit,
    onUpdateKillPackages: (Set<String>) -> Unit,
    onRestoreBoost: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenPairingGuide: () -> Unit,
    onRefreshGames: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingProfileGame by remember { mutableStateOf<GameAppInfo?>(null) }
    var showAddAppSheet by remember { mutableStateOf(false) }
    var showKillListSheet by remember { mutableStateOf(false) }

    val filteredGames = remember(games, searchQuery) {
        if (searchQuery.isBlank()) {
            games
        } else {
            val q = searchQuery.trim().lowercase()
            games.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val columns = if (maxWidth >= 680.dp) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 960.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
        ) {
            // Hero HUD Banner
            item(span = { GridItemSpan(maxLineSpan) }) {
                LauncherHeroBanner(
                    gameCount = games.size,
                    killCount = killPackages.size,
                    shizukuStatus = shizukuStatus,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onOpenPairingGuide = onOpenPairingGuide,
                    onRefreshGames = onRefreshGames
                )
            }

            // Active Boost Restoration Banner
            if (boostBackup.isBoostActive) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ActiveBoostBanner(
                        activePackage = boostBackup.activeGamePackage,
                        onRestoreBoost = onRestoreBoost
                    )
                }
            }

            // Action & Search Toolbar
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { showAddAppSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_app_button"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = ElectricCyan
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add App",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showKillListSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("kill_list_button"),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianOutline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = CyberLime,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Kill List (${killPackages.size})",
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search installed games or packages...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search games"
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = ObsidianOutline,
                            focusedContainerColor = ObsidianSurface,
                            unfocusedContainerColor = ObsidianSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_search_input")
                    )
                }
            }

            // Loading / Empty / Game Cards
            if (isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ElectricCyan)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Scanning installed games...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (filteredGames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyGamesCard(
                        hasSearchQuery = searchQuery.isNotBlank(),
                        onAddAppClick = { showAddAppSheet = true }
                    )
                }
            } else {
                items(
                    items = filteredGames,
                    key = { it.packageName }
                ) { game ->
                    GameCardItem(
                        game = game,
                        onLaunch = { onLaunchGame(game) },
                        onEditProfile = { editingProfileGame = game },
                        onRemoveManual = { onRemoveManualGame(game.packageName) }
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Per-game Profile Editor Dialog
    editingProfileGame?.let { game ->
        BackHandler { editingProfileGame = null }
        GameProfileEditorDialog(
            game = game,
            onDismiss = { editingProfileGame = null },
            onSave = { updated ->
                onSaveProfile(updated)
                editingProfileGame = null
            }
        )
    }

    // Add App Bottom Sheet
    if (showAddAppSheet) {
        BackHandler { showAddAppSheet = false }
        val existingPkgs = remember(games) { games.map { it.packageName }.toSet() }
        AddManualAppSheet(
            apps = allLaunchableApps,
            alreadyAddedPackages = existingPkgs,
            onAddApp = { pkg ->
                onAddManualGame(pkg)
                showAddAppSheet = false
            },
            onDismiss = { showAddAppSheet = false }
        )
    }

    // Background Force-Stop Kill List Bottom Sheet
    if (showKillListSheet) {
        BackHandler { showKillListSheet = false }
        KillListSheet(
            candidates = backgroundCandidates,
            selectedPackages = killPackages,
            onSave = { selected ->
                onUpdateKillPackages(selected)
                showKillListSheet = false
            },
            onDismiss = { showKillListSheet = false }
        )
    }
}

@Composable
private fun LauncherHeroBanner(
    gameCount: Int,
    killCount: Int,
    shizukuStatus: ShizukuStatus,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onOpenPairingGuide: () -> Unit,
    onRefreshGames: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_gaming_hud_banner),
                contentDescription = "Tactical gaming cockpit banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianVoid.copy(alpha = 0.94f),
                                ObsidianVoid.copy(alpha = 0.78f),
                                ObsidianVoid.copy(alpha = 0.55f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VORTEX LAUNCHER",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$gameCount titles • $killCount background targets",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onRefreshGames,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(ObsidianSurfaceHigh.copy(alpha = 0.85f), CircleShape)
                            .testTag("refresh_games_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan installed games",
                            tint = ElectricCyan
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shizukuReady = shizukuStatus == ShizukuStatus.READY
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (shizukuReady) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        modifier = Modifier
                            .clickable(onClick = onOpenPairingGuide)
                            .testTag("shizuku_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (shizukuReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (shizukuReady) CyberLime else TacticalAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (shizukuReady) "SHIZUKU ACTIVE" else "CONNECT SHIZUKU",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (shizukuReady) CyberLime else TacticalAmber
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasOverlayPermission) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier
                            .clickable(onClick = onRequestOverlayPermission)
                            .testTag("overlay_permission_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = if (hasOverlayPermission) ElectricCyan else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (hasOverlayPermission) "BUBBLE READY" else "GRANT OVERLAY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasOverlayPermission) ElectricCyan else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveBoostBanner(
    activePackage: String?,
    onRestoreBoost: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CyberLime.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = CyberLime
                )
                Column {
                    Text(
                        text = "Boost Session Active",
                        style = MaterialTheme.typography.titleSmall,
                        color = CyberLime
                    )
                    if (!activePackage.isNullOrBlank()) {
                        Text(
                            text = activePackage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Button(
                onClick = onRestoreBoost,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyberLime,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("restore_boost_banner_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Restore")
            }
        }
    }
}

@Composable
private fun GameCardItem(
    game: GameAppInfo,
    onLaunch: () -> Unit,
    onEditProfile: () -> Unit,
    onRemoveManual: () -> Unit
) {
    val iconBitmap = rememberDrawableBitmap(game.packageName, game.icon)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            .clickable(onClick = onLaunch)
            .testTag("game_card_${game.packageName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianSurfaceHigh)
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = "${game.appName} icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = "${game.appName} icon",
                            tint = ElectricCyan,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Last played: ${formatLastPlayed(game.lastPlayedTimeMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (game.isManuallyAdded && !game.isAutoDetectedGame) {
                    IconButton(
                        onClick = onRemoveManual,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("remove_manual_${game.packageName}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${game.appName} from launcher",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                IconButton(
                    onClick = onEditProfile,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_profile_${game.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Configure ${game.appName} boost profile",
                        tint = ElectricCyan
                    )
                }
            }

            // Profile badges + Launch action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileBadge(
                        text = "${game.profile.refreshRateHz}Hz",
                        accentColor = ElectricCyan
                    )
                    ProfileBadge(
                        text = "PTR ${game.profile.pointerSpeed}",
                        accentColor = MaterialTheme.colorScheme.onSurface
                    )
                    ProfileBadge(
                        text = if (game.profile.boostEnabled) "BOOST ON" else "BOOST OFF",
                        accentColor = if (game.profile.boostEnabled) CyberLime else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onLaunch,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianVoid
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("launch_game_${game.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "BOOST & PLAY",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileBadge(
    text: String,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ObsidianSurfaceHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EmptyGamesCard(
    hasSearchQuery: Boolean,
    onAddAppClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = if (hasSearchQuery) "No Matching Games" else "No Games Auto-Detected",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasSearchQuery) {
                    "Try a different search term or add an app manually."
                } else {
                    "Installed apps tagged with Android's GAME category appear here automatically. You can also add any app manually."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAddAppClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.testTag("empty_add_app_button")
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add App Manually")
            }
        }
    }
}

@Composable
private fun GameProfileEditorDialog(
    game: GameAppInfo,
    onDismiss: () -> Unit,
    onSave: (GameProfile) -> Unit
) {
    var pointerSpeed by remember(game) { mutableFloatStateOf(game.profile.pointerSpeed.toFloat()) }
    var refreshRateHz by remember(game) { mutableIntStateOf(game.profile.refreshRateHz) }
    var boostEnabled by remember(game) { mutableStateOf(game.profile.boostEnabled) }
    var enableDnd by remember(game) { mutableStateOf(game.profile.enableDnd) }
    var disableAnimations by remember(game) { mutableStateOf(game.profile.disableAnimations) }
    var forceStopBg by remember(game) { mutableStateOf(game.profile.forceStopBackground) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Column {
                Text(
                    text = game.appName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Per-Game DataStore Profile",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Boost on Launch", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = boostEnabled,
                        onCheckedChange = { boostEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = CyberLime
                        )
                    )
                }

                AnimatedVisibility(visible = boostEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileToggleRow("Force-stop kill list apps", forceStopBg) { forceStopBg = it }
                        ProfileToggleRow("Disable animations (scale 0)", disableAnimations) { disableAnimations = it }
                        ProfileToggleRow("Enable Do Not Disturb", enableDnd) { enableDnd = it }
                    }
                }

                HorizontalDivider(color = ObsidianOutline)

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pointer Speed", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${pointerSpeed.roundToInt()} / 7",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    Slider(
                        value = pointerSpeed,
                        onValueChange = { pointerSpeed = it.roundToInt().toFloat() },
                        valueRange = 1f..7f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Target Refresh Rate", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60, 90, 120).forEach { hz ->
                            FilterChip(
                                selected = refreshRateHz == hz,
                                onClick = { refreshRateHz = hz },
                                label = { Text("${hz}Hz") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        GameProfile(
                            packageName = game.packageName,
                            pointerSpeed = pointerSpeed.roundToInt().coerceIn(1, 7),
                            refreshRateHz = refreshRateHz,
                            boostEnabled = boostEnabled,
                            enableDnd = enableDnd,
                            disableAnimations = disableAnimations,
                            forceStopBackground = forceStopBg
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.testTag("save_profile_button")
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun ProfileToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = ElectricCyan
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddManualAppSheet(
    apps: List<InstalledAppItem>,
    alreadyAddedPackages: Set<String>,
    onAddApp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val available = remember(apps, alreadyAddedPackages, query) {
        val base = apps.filter { it.packageName !in alreadyAddedPackages }
        if (query.isBlank()) base
        else {
            val q = query.trim().lowercase()
            base.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add App to Game Launcher",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter installed apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(available, key = { it.packageName }) { item ->
                    val iconBitmap = rememberDrawableBitmap(item.packageName, item.icon)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianSurfaceHigh)
                            .clickable { onAddApp(item.packageName) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.appName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add ${item.appName}",
                            tint = ElectricCyan
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KillListSheet(
    candidates: List<InstalledAppItem>,
    selectedPackages: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentSelection by remember(selectedPackages) { mutableStateOf(selectedPackages) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(candidates, query) {
        if (query.isBlank()) candidates
        else {
            val q = query.trim().lowercase()
            candidates.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Background Kill List",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Stopped via `am force-stop` before launching games",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { onSave(currentSelection) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberLime,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier.testTag("save_kill_list_button")
                ) {
                    Text("Save (${currentSelection.size})")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search background apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.packageName }) { item ->
                    val checked = item.packageName in currentSelection
                    val iconBitmap = rememberDrawableBitmap(item.packageName, item.icon)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianSurfaceHigh)
                            .clickable {
                                currentSelection = if (checked) {
                                    currentSelection - item.packageName
                                } else {
                                    currentSelection + item.packageName
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = CyberLime,
                                checkmarkColor = ObsidianVoid
                            )
                        )
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.appName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDrawableBitmap(key: String, drawable: Drawable?): ImageBitmap? {
    return remember(key, drawable) {
        drawable?.let { d ->
            runCatching {
                val bitmap = if (d is BitmapDrawable && d.bitmap != null) {
                    d.bitmap
                } else {
                    val width = d.intrinsicWidth.takeIf { it > 0 } ?: 96
                    val height = d.intrinsicHeight.takeIf { it > 0 } ?: 96
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                        val canvas = Canvas(bmp)
                        d.setBounds(0, 0, canvas.width, canvas.height)
                        d.draw(canvas)
                    }
                }
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }
}

private fun formatLastPlayed(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Never played"
    val diff = System.currentTimeMillis() - timestampMillis
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        diff < 172_800_000L -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMillis))
    }
}
