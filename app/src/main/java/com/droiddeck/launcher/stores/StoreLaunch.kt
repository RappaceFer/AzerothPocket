package com.droiddeck.launcher.stores

import android.content.Context
import android.util.Log
import com.droiddeck.launcher.frontend.AddedGames
import com.droiddeck.launcher.frontend.Library
import java.io.File

object StoreLaunch {
    private const val TAG = "StoreLaunch"
    const val LAUNCHER = ".droiddeck-launch.bat"
    const val EPIC_CODE = ".droiddeck-epic-code"
    const val EPIC_ARGS = ".droiddeck-epic-args"
    const val UBISOFT_LAUNCH = ".droiddeck-ubisoft.json"
    /** DroidDeck-Bionic's Wine has Android's root on Z:; that tool sets this to the guest's root as its Wine names it. */
    const val GUEST_ROOT = "DROIDDECK_GUEST_ROOT"
    private const val ROOT_VAR = "DD_R"
    private const val UBISOFT_SERVICE = "%$ROOT_VAR%\\usr\\local\\lib\\droiddeck-ubisoft\\droiddeck-upc.exe"
    const val EPIC_PARENT = "%$ROOT_VAR%\\usr\\local\\lib\\droiddeck-epic\\EpicGamesLauncher.exe"
    /** Per-game environment switch: 1 starts any Epic game under [EPIC_PARENT], 0 never does. */
    const val EPIC_PARENT_SWITCH = "DD_EPIC_PARENT"
    /** Epic app names whose launchers treat the game as unowned unless a process named EpicGamesLauncher.exe started it. */
    val EPIC_PARENT_TITLES = setOf(
        "9d2d0eb64d5c44529cece33fe2a46482", "8769e24080ea413b8ebca3f1b8c50951", "Heather",
        "c180bd9859624278aa20f1333918498a", "0828ecd4297c4f89bfcc45420e695b67",
        "e5f031908d2e460b8757387d1a136e48", "afd9f29c1af44610b9e0f9b69742e257",
    )
    const val EA_ENV = ".droiddeck-ea-env"
    /** A sleeping stand-in that the launch hook installs; older EA SDKs require a running Origin process. */
    const val EA_ORIGIN = "C:\\Program Files (x86)\\Origin\\Origin.exe"

    fun writeLauncher(folder: File, sidecar: StoreGameSidecar): StoreGameSidecar {
        val needs = sidecar.args.isNotEmpty() || sidecar.env.isNotEmpty()
        val file = File(folder, LAUNCHER)
        if (!needs) { file.delete(); return sidecar.copy(launcher = null) }
        file.writeText(launcherText(sidecar))
        return sidecar.copy(launcher = LAUNCHER)
    }

    fun launcherText(sidecar: StoreGameSidecar): String {
        val exe = sidecar.exe.replace('/', '\\')
        val dir = sidecar.workdir?.let { if (it.isEmpty()) "" else it.replace('/', '\\') }
            ?: exe.substringBeforeLast('\\', "")
        val lines = ArrayList<String>()
        lines += "@echo off"
        lines += "setlocal"
        lines += "rem Written by DroidDeck for ${sidecar.store.label}: ${sidecar.title}. Steam's shortcut runs this file."
        lines += "cd /d \"%~dp0$dir\""
        for ((k, v) in sidecar.env) if (ENV_NAME.matches(k)) lines += "set \"$k=${v.replace("\"", "")}\""
        val args = sidecar.args.joinToString(" ") { quoteArg(it) }
        val run = "\"%~dp0$exe\"" + (if (args.isNotEmpty()) " $args" else "")
        lines += run
        return lines.joinToString("\r\n") + "\r\n"
    }

    private val ENV_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")

    private fun batchArg(arg: String): String {
        val quoted = StringBuilder("\"")
        var slashes = 0
        for (c in arg.filter { it >= ' ' && it != '\u007f' }) {
            if (c == '\\') { slashes++; continue }
            quoted.append("\\".repeat(if (c == '"') slashes * 2 + 1 else slashes)).append(c)
            slashes = 0
        }
        quoted.append("\\".repeat(slashes * 2)).append('"')
        return quoted.toString().map { c -> when (c) {
            '%' -> "%%"
            in "^&|<>()\"" -> "^$c"
            else -> c.toString()
        } }.joinToString("")
    }

    fun quoteArg(arg: String): String {
        val clean = arg.filter { it >= ' ' && it != '\u007f' }
        return if (' ' in clean && !clean.contains('"')) "\"$clean\"" else clean
    }

    private const val CODE_VAR = "DD_X"
    private const val CLIENT_VAR = "DD_A"
    private const val PARENT_VAR = "DD_P"

    fun installedGame(context: Context, store: Store, id: String): Library.SteamGame? {
        val folder = StoreInstallRoot.gameFolders(context).firstOrNull { folder ->
            StoreGameSidecar.read(folder)?.let { it.store == store && it.id == id && it.isInstalled } == true
        } ?: return null
        val game = AddedGames.single(context, folder.path) ?: return null
        return Library.addedGame(context, game)
    }

    fun adopt(folder: File, sidecar: StoreGameSidecar): StoreGameSidecar = sidecar

    fun refreshLauncher(folder: File, sidecar: StoreGameSidecar) {
        if (sidecar.launcher != LAUNCHER) return
        val file = File(folder, LAUNCHER)
        val text = launcherText(sidecar)
        if (runCatching { file.readText() }.getOrNull() != text) {
            file.writeText(text)
            Log.i(TAG, "launcher rewritten for ${sidecar.id}")
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun prepare(context: Context, store: Store, id: String, onReady: () -> Unit) = onReady()

    fun prepare(context: Context, game: Library.SteamGame, onReady: () -> Unit) {
        val store = Store.byId(game.source)
        val id = game.storeId
        if (store == null || id == null) { onReady(); return }
        prepare(context, store, id, onReady)
    }
}

