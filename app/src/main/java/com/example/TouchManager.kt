package com.example

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class TouchPreset(
    val title: String,
    val subtitle: String,
    val pointerSpeed: Int,
    val refreshRateHz: Int
) {
    BALANCED(
        title = "Balanced",
        subtitle = "Standard precision & battery",
        pointerSpeed = 4,
        refreshRateHz = 60
    ),
    FAST(
        title = "Fast",
        subtitle = "Responsive aim & smooth 120Hz",
        pointerSpeed = 6,
        refreshRateHz = 120
    ),
    ULTRA_SENSITIVE(
        title = "Ultra Sensitive",
        subtitle = "Max flick speed & 120Hz lock",
        pointerSpeed = 7,
        refreshRateHz = 120
    )
}

data class TouchExecutionResult(
    val success: Boolean,
    val message: String,
    val pointerSpeed: Int,
    val refreshRateHz: Int
)

class TouchManager(
    private val shizukuHelper: ShizukuHelper,
    private val gameRepository: GameRepository
) {

    suspend fun applyTouchSettings(
        pointerSpeed: Int,
        refreshRateHz: Int
    ): TouchExecutionResult = withContext(Dispatchers.IO) {
        val clampedSpeed = pointerSpeed.coerceIn(1, 7)
        val validHz = when (refreshRateHz) {
            60, 90, 120 -> refreshRateHz
            else -> 60
        }

        if (!shizukuHelper.isReady()) {
            return@withContext TouchExecutionResult(
                success = false,
                message = "Shizuku is not active. Start Shizuku to apply touch & refresh rate.",
                pointerSpeed = clampedSpeed,
                refreshRateHz = validHz
            )
        }

        ensureBackupSaved()

        val pointerRes = shizukuHelper.putSetting("system", "pointer_speed", clampedSpeed.toString())
        val peakRes = shizukuHelper.putSetting("system", "peak_refresh_rate", validHz.toString())
        val minRes = shizukuHelper.putSetting("system", "min_refresh_rate", validHz.toString())

        gameRepository.saveCurrentTouchValues(clampedSpeed, validHz)

        val allOk = pointerRes.success && peakRes.success && minRes.success
        val msg = if (allOk) {
            "Applied Pointer Speed $clampedSpeed & ${validHz}Hz refresh rate"
        } else {
            val failures = listOfNotNull(
                pointerRes.error.takeIf { !pointerRes.success && it.isNotBlank() },
                peakRes.error.takeIf { !peakRes.success && it.isNotBlank() },
                minRes.error.takeIf { !minRes.success && it.isNotBlank() }
            ).joinToString(" | ")
            "Partial apply ($clampedSpeed / ${validHz}Hz): $failures"
        }

        TouchExecutionResult(
            success = allOk,
            message = msg,
            pointerSpeed = clampedSpeed,
            refreshRateHz = validHz
        )
    }

    suspend fun applyPreset(preset: TouchPreset): TouchExecutionResult {
        return applyTouchSettings(
            pointerSpeed = preset.pointerSpeed,
            refreshRateHz = preset.refreshRateHz
        )
    }

    suspend fun resetToDefault(): TouchExecutionResult {
        return applyTouchSettings(
            pointerSpeed = TouchPreset.BALANCED.pointerSpeed,
            refreshRateHz = TouchPreset.BALANCED.refreshRateHz
        )
    }

    suspend fun restoreSavedSettings(): TouchExecutionResult = withContext(Dispatchers.IO) {
        val backup = gameRepository.getTouchBackup()
        if (!backup.hasBackup) {
            return@withContext TouchExecutionResult(
                success = true,
                message = "No backed-up touch settings to restore.",
                pointerSpeed = 4,
                refreshRateHz = 60
            )
        }

        if (!shizukuHelper.isReady()) {
            return@withContext TouchExecutionResult(
                success = false,
                message = "Shizuku is not active. Cannot restore original touch settings.",
                pointerSpeed = 4,
                refreshRateHz = 60
            )
        }

        if (backup.oldPointerSpeed != null) {
            shizukuHelper.putSetting("system", "pointer_speed", backup.oldPointerSpeed)
        } else {
            shizukuHelper.deleteSetting("system", "pointer_speed")
        }

        if (backup.oldPeakRefreshRate != null) {
            shizukuHelper.putSetting("system", "peak_refresh_rate", backup.oldPeakRefreshRate)
        } else {
            shizukuHelper.deleteSetting("system", "peak_refresh_rate")
        }

        if (backup.oldMinRefreshRate != null) {
            shizukuHelper.putSetting("system", "min_refresh_rate", backup.oldMinRefreshRate)
        } else {
            shizukuHelper.deleteSetting("system", "min_refresh_rate")
        }

        val restoredSpeed = backup.oldPointerSpeed?.toIntOrNull()?.coerceIn(1, 7) ?: 4
        val restoredHz = backup.oldPeakRefreshRate?.toFloatOrNull()?.toInt()
            ?.takeIf { it in listOf(60, 90, 120) } ?: 60

        gameRepository.saveCurrentTouchValues(restoredSpeed, restoredHz)
        gameRepository.clearTouchBackup()

        TouchExecutionResult(
            success = true,
            message = "Original touch & refresh rate settings restored",
            pointerSpeed = restoredSpeed,
            refreshRateHz = restoredHz
        )
    }

    private suspend fun ensureBackupSaved() {
        val existing = gameRepository.getTouchBackup()
        if (existing.hasBackup) return

        val oldPointer = shizukuHelper.getSetting("system", "pointer_speed")
        val oldPeakHz = shizukuHelper.getSetting("system", "peak_refresh_rate")
        val oldMinHz = shizukuHelper.getSetting("system", "min_refresh_rate")

        gameRepository.saveTouchBackup(
            TouchBackupState(
                hasBackup = true,
                oldPointerSpeed = oldPointer,
                oldPeakRefreshRate = oldPeakHz,
                oldMinRefreshRate = oldMinHz
            )
        )
    }
}
