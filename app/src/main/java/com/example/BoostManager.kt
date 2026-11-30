package com.example

import android.app.NotificationManager
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BoostExecutionResult(
    val success: Boolean,
    val message: String,
    val killedAppsCount: Int = 0
)

class BoostManager(
    private val context: Context,
    private val shizukuHelper: ShizukuHelper,
    private val gameRepository: GameRepository
) {

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }

    suspend fun applyBoost(gamePackage: String): BoostExecutionResult = withContext(Dispatchers.IO) {
        if (!shizukuHelper.isReady()) {
            return@withContext BoostExecutionResult(
                success = false,
                message = "Shizuku is not active. Connect Shizuku to apply system boost."
            )
        }

        val profile = gameRepository.getGameProfile(gamePackage)
        val existingBackup = gameRepository.getBoostBackup()

        if (!existingBackup.isBoostActive) {
            val oldAnimScale = shizukuHelper.getSetting("global", "animator_duration_scale") ?: "1.0"
            val oldZenMode = shizukuHelper.getSetting("global", "zen_mode") ?: "0"
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val oldFilter = if (notificationManager?.isNotificationPolicyAccessGranted == true) {
                notificationManager.currentInterruptionFilter
            } else {
                -1
            }

            gameRepository.saveBoostBackup(
                BoostBackupState(
                    isBoostActive = true,
                    activeGamePackage = gamePackage,
                    oldAnimatorDurationScale = oldAnimScale,
                    oldZenMode = oldZenMode,
                    oldInterruptionFilter = oldFilter
                )
            )
        }

        var killedCount = 0
        val errors = mutableListOf<String>()

        if (profile.forceStopBackground) {
            val selectedToKill = gameRepository.getKillPackages()
            for (pkg in selectedToKill) {
                if (pkg == gamePackage || pkg == context.packageName || pkg == SHIZUKU_PACKAGE) {
                    continue
                }
                val result = shizukuHelper.runShellCommand("am force-stop $pkg")
                if (result.success) {
                    killedCount++
                } else if (result.error.isNotBlank()) {
                    errors.add("force-stop $pkg: ${result.error}")
                }
            }
        }

        if (profile.disableAnimations) {
            val animResult = shizukuHelper.putSetting("global", "animator_duration_scale", "0")
            if (!animResult.success) {
                errors.add("animator_duration_scale: ${animResult.error}")
            }
        }

        if (profile.enableDnd) {
            val dndResult = shizukuHelper.runShellCommand("cmd notification set_dnd priority")
            val zenResult = shizukuHelper.putSetting("global", "zen_mode", "1")
            if (!dndResult.success && !zenResult.success) {
                errors.add("DND: ${dndResult.error}")
            }
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (notificationManager?.isNotificationPolicyAccessGranted == true) {
                runCatching {
                    notificationManager.setInterruptionFilter(
                        NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    )
                }
            }
        }

        val statusMessage = buildString {
            append("Boost active")
            if (killedCount > 0) append(" • $killedCount apps stopped")
            if (profile.disableAnimations) append(" • Animations 0x")
            if (profile.enableDnd) append(" • DND On")
            if (errors.isNotEmpty()) append(" (${errors.size} warnings)")
        }

        BoostExecutionResult(
            success = errors.isEmpty() || killedCount > 0 || profile.disableAnimations || profile.enableDnd,
            message = statusMessage,
            killedAppsCount = killedCount
        )
    }

    suspend fun restoreBoost(): BoostExecutionResult = withContext(Dispatchers.IO) {
        val backup = gameRepository.getBoostBackup()
        if (!backup.isBoostActive) {
            return@withContext BoostExecutionResult(
                success = true,
                message = "No active boost session to restore."
            )
        }

        if (!shizukuHelper.isReady()) {
            return@withContext BoostExecutionResult(
                success = false,
                message = "Shizuku is unavailable; unable to restore system boost settings."
            )
        }

        val errors = mutableListOf<String>()
        val targetAnimScale = backup.oldAnimatorDurationScale?.takeIf { it.isNotBlank() } ?: "1.0"
        val animRestore = shizukuHelper.putSetting("global", "animator_duration_scale", targetAnimScale)
        if (!animRestore.success) {
            errors.add("animator_duration_scale: ${animRestore.error}")
        }

        val targetZen = backup.oldZenMode?.takeIf { it.isNotBlank() } ?: "0"
        val dndCmd = when (targetZen) {
            "0" -> "cmd notification set_dnd off"
            "1" -> "cmd notification set_dnd priority"
            "2" -> "cmd notification set_dnd none"
            "3" -> "cmd notification set_dnd alarms"
            else -> "cmd notification set_dnd off"
        }
        val dndRestore = shizukuHelper.runShellCommand(dndCmd)
        val zenRestore = shizukuHelper.putSetting("global", "zen_mode", targetZen)
        if (!dndRestore.success && !zenRestore.success) {
            errors.add("DND restore: ${dndRestore.error}")
        }

        if (backup.oldInterruptionFilter >= 0) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (notificationManager?.isNotificationPolicyAccessGranted == true) {
                runCatching {
                    notificationManager.setInterruptionFilter(backup.oldInterruptionFilter)
                }
            }
        }

        gameRepository.clearBoostBackup()

        BoostExecutionResult(
            success = errors.isEmpty(),
            message = if (errors.isEmpty()) {
                "Animations ($targetAnimScale) and DND restored"
            } else {
                "Restored with warnings: ${errors.joinToString("; ")}"
            }
        )
    }
}
