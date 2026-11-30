package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.lang.reflect.Method
import java.util.concurrent.TimeUnit

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

data class ShellCommandResult(
    val exitCode: Int,
    val output: String,
    val error: String,
    val success: Boolean
)

class ShizukuHelper(private val context: Context) {

    companion object {
        private const val TAG = "ShizukuHelper"
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_PERMISSION = 1001
        private const val COMMAND_TIMEOUT_SECONDS = 5L
    }

    private val _status = MutableStateFlow(evaluateStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val newProcessMethod: Method? by lazy {
        runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply {
                isAccessible = true
            }
        }.onFailure {
            Log.e(TAG, "Unable to locate Shizuku.newProcess via reflection", it)
        }.getOrNull()
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_PERMISSION) {
                Log.d(TAG, "Shizuku permission result: $grantResult")
                refreshStatus()
            }
        }

    private var listenersRegistered = false

    fun registerListeners() {
        if (listenersRegistered) return
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            listenersRegistered = true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to register Shizuku listeners", t)
        }
        refreshStatus()
    }

    fun unregisterListeners() {
        if (!listenersRegistered) return
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to unregister Shizuku listeners", t)
        } finally {
            listenersRegistered = false
        }
    }

    fun refreshStatus(): ShizukuStatus {
        val current = evaluateStatus()
        _status.value = current
        return current
    }

    fun isReady(): Boolean = refreshStatus() == ShizukuStatus.READY

    private fun evaluateStatus(): ShizukuStatus {
        val installed = isShizukuInstalled()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            return if (installed) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
    }

    fun isShizukuInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun requestPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                refreshStatus()
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshStatus()
                return
            }
            Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
        } catch (t: Throwable) {
            Log.e(TAG, "Error requesting Shizuku permission", t)
            refreshStatus()
        }
    }

    fun openShizukuApp() {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://shizuku.rikka.app/download/")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(webIntent) }
        }
    }

    /**
     * Executes a shell command through Shizuku.newProcess() without using Runtime.exec().
     */
    suspend fun runShellCommand(command: String): ShellCommandResult = withContext(Dispatchers.IO) {
        if (!isReady()) {
            return@withContext ShellCommandResult(
                exitCode = -1,
                output = "",
                error = "Shizuku service is not active or permission is not granted.",
                success = false
            )
        }

        val method = newProcessMethod ?: return@withContext ShellCommandResult(
            exitCode = -1,
            output = "",
            error = "Shizuku.newProcess method unavailable.",
            success = false
        )

        var process: Process? = null
        try {
            val invoked = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            )
            process = invoked as? Process
                ?: return@withContext ShellCommandResult(
                    exitCode = -1,
                    output = "",
                    error = "Shizuku.newProcess returned null.",
                    success = false
                )

            val finished = process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            val stdout = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val stderr = process.errorStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = if (finished) process.exitValue() else -1

            if (!finished) {
                process.destroyForcibly()
            }

            ShellCommandResult(
                exitCode = exitCode,
                output = stdout,
                error = if (finished) stderr else "Command timed out: $command",
                success = finished && exitCode == 0
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Shizuku command failed: $command", t)
            ShellCommandResult(
                exitCode = -1,
                output = "",
                error = t.cause?.message ?: t.message ?: "Unknown Shizuku execution error",
                success = false
            )
        } finally {
            runCatching { process?.destroy() }
        }
    }

    suspend fun getSetting(namespace: String, key: String): String? {
        val result = runShellCommand("settings get $namespace $key")
        if (!result.success) return null
        val cleaned = result.output.trim()
        return if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true)) null else cleaned
    }

    suspend fun putSetting(namespace: String, key: String, value: String): ShellCommandResult {
        return runShellCommand("settings put $namespace $key $value")
    }

    suspend fun deleteSetting(namespace: String, key: String): ShellCommandResult {
        return runShellCommand("settings delete $namespace $key")
    }
}
