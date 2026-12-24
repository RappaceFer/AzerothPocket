package com.droiddeck.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.UserHandle
import com.droiddeck.launcher.session.SessionService
import com.droiddeck.launcher.session.SessionState

/**
 * Azeroth Pocket n'est jamais l'écran d'accueil d'Android : le lanceur d'applis de DroidDeck est retiré.
 * Il ne reste que des réponses fixes pour le code qui posait la question, et le retour au menu depuis la session.
 */
object HomeApp {
    data class LaunchableApp(
        val label: String,
        val packageName: String,
        val className: String,
        val icon: Bitmap?,
        val system: Boolean = false,
        val game: Boolean = false,
        val installedAt: Long = 0L,
        val updatedAt: Long = 0L,
        val user: UserHandle? = null,
        val userSerial: Long = 0L,
    ) {
        val component get() = ComponentName(packageName, className)
        val key get() = "$packageName/$className"
        val work get() = userSerial != 0L
    }

    fun isHomeScreenEnabled(context: Context): Boolean = false
    fun setHomeScreenEnabled(context: Context, enabled: Boolean) = Unit
    fun hasGameSpace(context: Context): Boolean = false
    fun inGameSpace(context: Context): Boolean = false
    fun gameSpaceAddIntent(): Intent = Intent()
    fun releaseUnusedHomeEntry(context: Context) = Unit
    fun isDefault(context: Context): Boolean = false
    fun defaultLabel(context: Context): String? = null
    fun roleRequestIntent(context: Context): Intent? = null
    fun settingsIntent(): Intent = Intent(android.provider.Settings.ACTION_HOME_SETTINGS)
    fun launchableApps(context: Context): List<LaunchableApp> = emptyList()
    fun launch(context: Context, app: LaunchableApp, displayId: Int? = null, bounds: android.graphics.Rect? = null) = Unit
    fun openSystemHomeSettings(context: Context) = Unit

    fun isActiveSteamSession(): Boolean =
        SessionState.running && SessionState.mode == SessionService.MODE_STEAM

    fun showFrontEnd(context: Context, intent: Intent = Intent(context, FrontEndActivity::class.java)) {
        val frontEnd = FrontEndActivity::class.java.name
        val tasks = runCatching { context.getSystemService(android.app.ActivityManager::class.java)?.appTasks }.getOrNull().orEmpty()
        val own = tasks.firstOrNull { task ->
            runCatching { task.taskInfo.let { it.baseIntent.component?.className == frontEnd && it.topActivity?.className == frontEnd } }
                .getOrDefault(false)
        }
        val launch = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (own != null && runCatching { own.startActivity(context, launch, null) }.isSuccess) return
        // The session task shares the front end's affinity, so without MULTIPLE_TASK the front end lands inside the session's PiP window.
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
    }
}
