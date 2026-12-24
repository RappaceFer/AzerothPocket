package com.droiddeck.launcher.stores

import android.content.Context
import android.os.FileObserver
import android.util.Log
import com.droiddeck.launcher.runtime.LinuxRuntime
import java.io.File
import org.json.JSONObject

object StoreLaunchRequests {
    private const val TAG = "StoreLaunchRequests"
    private val lock = Any()
    private var observer: FileObserver? = null

    @Volatile var lastLaunched: Pair<Store, String>? = null

    fun dir(context: Context) = File(LinuxRuntime.sessionRoot(context), "stores")

    fun start(context: Context) {
        val app = context.applicationContext
        synchronized(lock) {
            observer?.stopWatching()
            val root = dir(app)
            root.deleteRecursively()
            lastLaunched = null
            val req = File(root, "req").apply { mkdirs() }
            File(root, "resp").mkdirs()
            @Suppress("DEPRECATION")
            observer = object : FileObserver(req.path, MOVED_TO or CLOSE_WRITE) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == null || !path.endsWith(".json")) return
                    val file = File(req, path)
                    Thread({ answer(app, file) }, "store-launch-request").start()
                }
            }.also { it.startWatching() }
        }
    }

    fun stop() {
        synchronized(lock) {
            observer?.stopWatching()
            observer = null
        }
    }

    private fun answer(app: Context, file: File) {
        val resp = File(dir(app), "resp").apply { mkdirs() }
        val rid = file.name.removeSuffix(".json")
        val taken = File(resp, "$rid.taken")
        val writing = File(resp, "$rid.writing")
        if (!file.renameTo(taken)) return
        val request = try {
            JSONObject(taken.readText())
        } catch (e: Exception) {
            taken.delete()
            return
        }
        val claim = { taken.renameTo(writing) }
        val reply = when (request.optString("op")) {
            "store-service" -> runCatching {
                val root = com.droiddeck.launcher.runtime.LinuxRuntime.rootDir(app)
                if (com.droiddeck.launcher.session.SessionFiles.awaitStoreService(app, request.optString("store"), root)) JSONObject().put("ok", true)
                else JSONObject().put("ok", false).put("reason", "service-unavailable")
            }.getOrElse { JSONObject().put("ok", false).put("reason", "error-" + it.javaClass.simpleName) }
            "open-url" -> {
                val url = request.optString("url")
                if (!(url.startsWith("https://") || url.startsWith("http://"))) JSONObject().put("ok", false).put("reason", "not-http")
                else try {
                    app.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    com.droiddeck.launcher.session.SessionService.holdForBrowserHandoff(app)
                    Log.i(TAG, "open-url: " + StoreLog.redactUrl(url))
                    JSONObject().put("ok", true)
                } catch (e: Exception) {
                    JSONObject().put("ok", false).put("reason", e.javaClass.simpleName)
                }
            }
            else -> JSONObject().put("ok", false).put("reason", "unknown-op")
        }
        try {
            val tmp = File(resp, file.name + ".tmp")
            tmp.writeText(reply.toString())
            tmp.renameTo(File(resp, file.name))
        } catch (e: Exception) {
            Log.w(TAG, "could not answer ${file.name}: ${e.message}")
        } finally {
            taken.delete()
            writing.delete()
        }
    }

    /// What the guest prints when a launch is refused.
    ///
    /// The message is the only thing that separates a stale sign-in from a title
    /// that is not installed, so it is kept, minus anything that could carry a
    /// device path or a token: segments looking like a path are dropped and the
    /// rest is folded to plain text.
    internal fun reasonFor(error: Throwable): String {
        val text = error.message.orEmpty()
            .split(' ')
            .filterNot { it.contains('/') || it.startsWith("http") }
            .joinToString(" ")
            .filter { it.isLetterOrDigit() || it in " .,:;_-()'" }
            .trim()
            .take(160)
        return if (text.isEmpty()) "Xbox account service is unavailable. Sign in again and retry." else text
    }
}
