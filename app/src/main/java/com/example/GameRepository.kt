package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

val Context.gameBoosterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vortex_game_booster_prefs"
)

data class GameProfile(
    val packageName: String,
    val pointerSpeed: Int = 4,
    val refreshRateHz: Int = 60,
    val boostEnabled: Boolean = true,
    val enableDnd: Boolean = true,
    val disableAnimations: Boolean = true,
    val forceStopBackground: Boolean = true
)

data class GameAppInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isAutoDetectedGame: Boolean,
    val isManuallyAdded: Boolean,
    val lastPlayedTimeMillis: Long,
    val profile: GameProfile
)

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isGameCategory: Boolean
)

data class BoostBackupState(
    val isBoostActive: Boolean = false,
    val activeGamePackage: String? = null,
    val oldAnimatorDurationScale: String? = null,
    val oldZenMode: String? = null,
    val oldInterruptionFilter: Int = -1
)

data class TouchBackupState(
    val hasBackup: Boolean = false,
    val oldPointerSpeed: String? = null,
    val oldPeakRefreshRate: String? = null,
    val oldMinRefreshRate: String? = null
)

class GameRepository(private val context: Context) {

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val NULL_SENTINEL = "__NULL__"

        private val KEY_MANUAL_GAMES = stringSetPreferencesKey("manual_game_packages")
        private val KEY_KILL_PACKAGES = stringSetPreferencesKey("boost_kill_packages")

        private val KEY_BOOST_ACTIVE = booleanPreferencesKey("boost_backup_active")
        private val KEY_BOOST_GAME_PKG = stringPreferencesKey("boost_backup_game_pkg")
        private val KEY_BOOST_ANIM_SCALE = stringPreferencesKey("boost_backup_anim_scale")
        private val KEY_BOOST_ZEN_MODE = stringPreferencesKey("boost_backup_zen_mode")
        private val KEY_BOOST_INTERRUPTION = intPreferencesKey("boost_backup_interruption")

        private val KEY_TOUCH_HAS_BACKUP = booleanPreferencesKey("touch_backup_has")
        private val KEY_TOUCH_POINTER = stringPreferencesKey("touch_backup_pointer")
        private val KEY_TOUCH_PEAK_HZ = stringPreferencesKey("touch_backup_peak_hz")
        private val KEY_TOUCH_MIN_HZ = stringPreferencesKey("touch_backup_min_hz")

        private val KEY_CURRENT_POINTER_SPEED = intPreferencesKey("touch_current_pointer")
        private val KEY_CURRENT_REFRESH_RATE = intPreferencesKey("touch_current_hz")

        private fun profileKey(pkg: String) = stringPreferencesKey("profile_$pkg")
        private fun lastPlayedKey(pkg: String) = longPreferencesKey("last_played_$pkg")
    }

    private val dataStore = context.gameBoosterDataStore

    val manualPackagesFlow: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_MANUAL_GAMES] ?: emptySet()
    }

    val killPackagesFlow: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_KILL_PACKAGES] ?: emptySet()
    }

    val boostBackupFlow: Flow<BoostBackupState> = dataStore.data.map { prefs ->
        BoostBackupState(
            isBoostActive = prefs[KEY_BOOST_ACTIVE] ?: false,
            activeGamePackage = prefs[KEY_BOOST_GAME_PKG],
            oldAnimatorDurationScale = prefs[KEY_BOOST_ANIM_SCALE]?.takeIf { it != NULL_SENTINEL },
            oldZenMode = prefs[KEY_BOOST_ZEN_MODE]?.takeIf { it != NULL_SENTINEL },
            oldInterruptionFilter = prefs[KEY_BOOST_INTERRUPTION] ?: -1
        )
    }

    val touchBackupFlow: Flow<TouchBackupState> = dataStore.data.map { prefs ->
        TouchBackupState(
            hasBackup = prefs[KEY_TOUCH_HAS_BACKUP] ?: false,
            oldPointerSpeed = prefs[KEY_TOUCH_POINTER]?.takeIf { it != NULL_SENTINEL },
            oldPeakRefreshRate = prefs[KEY_TOUCH_PEAK_HZ]?.takeIf { it != NULL_SENTINEL },
            oldMinRefreshRate = prefs[KEY_TOUCH_MIN_HZ]?.takeIf { it != NULL_SENTINEL }
        )
    }

    val currentPointerSpeedFlow: Flow<Int> = dataStore.data.map { prefs ->
        prefs[KEY_CURRENT_POINTER_SPEED] ?: 4
    }

    val currentRefreshRateFlow: Flow<Int> = dataStore.data.map { prefs ->
        prefs[KEY_CURRENT_REFRESH_RATE] ?: 60
    }

    suspend fun loadGames(): List<GameAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val prefs = dataStore.data.first()
        val manualPackages = prefs[KEY_MANUAL_GAMES] ?: emptySet()
        val selfPkg = context.packageName

        val installedApps = runCatching {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        }.getOrDefault(emptyList())

        val result = mutableListOf<GameAppInfo>()
        for (appInfo in installedApps) {
            val pkg = appInfo.packageName
            if (pkg == selfPkg || pkg == SHIZUKU_PACKAGE) continue
            if (pm.getLaunchIntentForPackage(pkg) == null) continue

            val isGameCategory = isGameApplication(appInfo)
            val isManual = pkg in manualPackages
            if (!isGameCategory && !isManual) continue

            val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { appInfo.loadIcon(pm) }.getOrNull()
            val lastPlayed = prefs[lastPlayedKey(pkg)] ?: 0L
            val profile = decodeProfile(pkg, prefs[profileKey(pkg)])

            result.add(
                GameAppInfo(
                    packageName = pkg,
                    appName = label,
                    icon = icon,
                    isAutoDetectedGame = isGameCategory,
                    isManuallyAdded = isManual,
                    lastPlayedTimeMillis = lastPlayed,
                    profile = profile
                )
            )
        }

        result.sortedWith(
            compareByDescending<GameAppInfo> { it.lastPlayedTimeMillis }
                .thenBy { it.appName.lowercase() }
        )
    }

    suspend fun loadAllLaunchableApps(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val installedApps = runCatching {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        }.getOrDefault(emptyList())

        installedApps.mapNotNull { appInfo ->
            val pkg = appInfo.packageName
            if (pkg == selfPkg || pkg == SHIZUKU_PACKAGE) return@mapNotNull null
            if (pm.getLaunchIntentForPackage(pkg) == null) return@mapNotNull null

            val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { appInfo.loadIcon(pm) }.getOrNull()
            InstalledAppItem(
                packageName = pkg,
                appName = label,
                icon = icon,
                isGameCategory = isGameApplication(appInfo)
            )
        }.sortedBy { it.appName.lowercase() }
    }

    suspend fun loadBackgroundAppCandidates(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val installedApps = runCatching {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        }.getOrDefault(emptyList())

        installedApps.mapNotNull { appInfo ->
            val pkg = appInfo.packageName
            if (pkg == selfPkg || pkg == SHIZUKU_PACKAGE) return@mapNotNull null
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val hasLaunch = pm.getLaunchIntentForPackage(pkg) != null
            if (isSystemApp && !hasLaunch) return@mapNotNull null
            if (!hasLaunch) return@mapNotNull null

            val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { appInfo.loadIcon(pm) }.getOrNull()
            InstalledAppItem(
                packageName = pkg,
                appName = label,
                icon = icon,
                isGameCategory = isGameApplication(appInfo)
            )
        }.sortedBy { it.appName.lowercase() }
    }

    private fun isGameApplication(appInfo: ApplicationInfo): Boolean {
        @Suppress("DEPRECATION")
        val legacyGameFlag = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        return appInfo.category == ApplicationInfo.CATEGORY_GAME || legacyGameFlag
    }

    suspend fun addManualGame(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_MANUAL_GAMES]?.toMutableSet() ?: mutableSetOf()
            current.add(packageName)
            prefs[KEY_MANUAL_GAMES] = current
        }
    }

    suspend fun removeManualGame(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_MANUAL_GAMES]?.toMutableSet() ?: mutableSetOf()
            current.remove(packageName)
            prefs[KEY_MANUAL_GAMES] = current
        }
    }

    suspend fun getGameProfile(packageName: String): GameProfile {
        val prefs = dataStore.data.first()
        return decodeProfile(packageName, prefs[profileKey(packageName)])
    }

    suspend fun saveGameProfile(profile: GameProfile) {
        dataStore.edit { prefs ->
            prefs[profileKey(profile.packageName)] = encodeProfile(profile)
        }
    }

    suspend fun updateLastPlayed(packageName: String, timestampMillis: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[lastPlayedKey(packageName)] = timestampMillis
        }
    }

    suspend fun setKillPackages(packages: Set<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_KILL_PACKAGES] = packages
        }
    }

    suspend fun getKillPackages(): Set<String> {
        return dataStore.data.first()[KEY_KILL_PACKAGES] ?: emptySet()
    }

    suspend fun saveBoostBackup(state: BoostBackupState) {
        dataStore.edit { prefs ->
            prefs[KEY_BOOST_ACTIVE] = state.isBoostActive
            if (state.activeGamePackage != null) {
                prefs[KEY_BOOST_GAME_PKG] = state.activeGamePackage
            } else {
                prefs.remove(KEY_BOOST_GAME_PKG)
            }
            prefs[KEY_BOOST_ANIM_SCALE] = state.oldAnimatorDurationScale ?: NULL_SENTINEL
            prefs[KEY_BOOST_ZEN_MODE] = state.oldZenMode ?: NULL_SENTINEL
            prefs[KEY_BOOST_INTERRUPTION] = state.oldInterruptionFilter
        }
    }

    suspend fun getBoostBackup(): BoostBackupState {
        return boostBackupFlow.first()
    }

    suspend fun clearBoostBackup() {
        dataStore.edit { prefs ->
            prefs[KEY_BOOST_ACTIVE] = false
            prefs.remove(KEY_BOOST_GAME_PKG)
            prefs.remove(KEY_BOOST_ANIM_SCALE)
            prefs.remove(KEY_BOOST_ZEN_MODE)
            prefs.remove(KEY_BOOST_INTERRUPTION)
        }
    }

    suspend fun saveTouchBackup(state: TouchBackupState) {
        dataStore.edit { prefs ->
            prefs[KEY_TOUCH_HAS_BACKUP] = state.hasBackup
            prefs[KEY_TOUCH_POINTER] = state.oldPointerSpeed ?: NULL_SENTINEL
            prefs[KEY_TOUCH_PEAK_HZ] = state.oldPeakRefreshRate ?: NULL_SENTINEL
            prefs[KEY_TOUCH_MIN_HZ] = state.oldMinRefreshRate ?: NULL_SENTINEL
        }
    }

    suspend fun getTouchBackup(): TouchBackupState {
        return touchBackupFlow.first()
    }

    suspend fun clearTouchBackup() {
        dataStore.edit { prefs ->
            prefs[KEY_TOUCH_HAS_BACKUP] = false
            prefs.remove(KEY_TOUCH_POINTER)
            prefs.remove(KEY_TOUCH_PEAK_HZ)
            prefs.remove(KEY_TOUCH_MIN_HZ)
        }
    }

    suspend fun saveCurrentTouchValues(pointerSpeed: Int, refreshRateHz: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_CURRENT_POINTER_SPEED] = pointerSpeed
            prefs[KEY_CURRENT_REFRESH_RATE] = refreshRateHz
        }
    }

    fun getAppLabel(packageName: String): String {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            info.loadLabel(context.packageManager).toString()
        }.getOrDefault(packageName)
    }

    private fun encodeProfile(profile: GameProfile): String {
        return listOf(
            profile.pointerSpeed.coerceIn(1, 7),
            profile.refreshRateHz,
            profile.boostEnabled,
            profile.enableDnd,
            profile.disableAnimations,
            profile.forceStopBackground
        ).joinToString("|")
    }

    private fun decodeProfile(packageName: String, raw: String?): GameProfile {
        if (raw.isNullOrBlank()) return GameProfile(packageName = packageName)
        val parts = raw.split("|")
        return GameProfile(
            packageName = packageName,
            pointerSpeed = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, 7) ?: 4,
            refreshRateHz = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in listOf(60, 90, 120) } ?: 60,
            boostEnabled = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: true,
            enableDnd = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: true,
            disableAnimations = parts.getOrNull(4)?.toBooleanStrictOrNull() ?: true,
            forceStopBackground = parts.getOrNull(5)?.toBooleanStrictOrNull() ?: true
        )
    }
}
