package com.droiddeck.launcher

import android.app.Application
import com.droiddeck.launcher.runtime.BwrapSpawner
import com.droiddeck.launcher.session.CrashHandler
import com.droiddeck.launcher.session.EnhancedSessionLogShare
import com.droiddeck.launcher.session.GpuClockPin

class App : Application() {
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.droiddeck.launcher.core.AppLanguage.wrap(base))
        val process = if (android.os.Build.VERSION.SDK_INT >= 28) Application.getProcessName() else packageName
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.droiddeck.launcher.core.AppLanguage.systemChanged(newConfig)
    }

    override fun onCreate() {
        super.onCreate()
        if (android.os.Build.VERSION.SDK_INT >= 28 &&
            com.droiddeck.launcher.runtime.GuestWorker.isWorkerProcess(this, Application.getProcessName())) return
        if (android.os.Build.VERSION.SDK_INT >= 28 && Application.getProcessName() == packageName)
            com.droiddeck.launcher.runtime.GuestWorkers.attach(this)
        com.droiddeck.launcher.runtime.NativeGuest.init(this)
        com.droiddeck.launcher.session.Onboarding.attach(this)
        Thread({ runCatching { EnhancedSessionLogShare.cleanupAbandonedStages(this) } }, "diagnostic-stage-cleanup").start()
        // Azeroth Pocket, version perso seulement : pose une fois le nouveau thème (la version publique garde le choix du joueur).
        if (packageName.endsWith(".test")) getSharedPreferences("azeroth_pocket", 0).let {
            if (!it.getBoolean("themeAzerothPose", false)) {
                com.droiddeck.launcher.session.SessionPrefs.setTheme(this, com.droiddeck.launcher.ui.Themes.AZEROTH)
                it.edit().putBoolean("themeAzerothPose", true).apply()
            }
        }
        // Une fois : « Auto » et « Manuel » coupaient WoW dès qu'on quittait l'appli ; « 10 min » les remplace. « Jamais » est gardé.
        getSharedPreferences("azeroth_pocket", 0).let {
            if (!it.getBoolean("dixMinutesPose", false)) {
                val mode = com.droiddeck.launcher.session.SessionService.MODE_RUN
                if (com.droiddeck.launcher.session.SessionPrefs.suspendPolicy(this, mode) != com.droiddeck.launcher.session.SessionPrefs.SUSPEND_NEVER)
                    com.droiddeck.launcher.session.SessionPrefs.setSuspendPolicy(this, mode, com.droiddeck.launcher.session.SessionPrefs.SUSPEND_TEN)
                it.edit().putBoolean("dixMinutesPose", true).apply()
            }
        }
        com.droiddeck.launcher.ui.Themes.loadGradient(this)
        com.droiddeck.launcher.ui.BuildWatermark.install(this)
        val process = if (android.os.Build.VERSION.SDK_INT >= 28) Application.getProcessName()
            else (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager)
                .runningAppProcesses?.firstOrNull { it.pid == android.os.Process.myPid() }?.processName
        if (process == "$packageName:xboxlogin") {
            if (android.os.Build.VERSION.SDK_INT >= 28) android.webkit.WebView.setDataDirectorySuffix("xbox")
            return
        }
        if (process == "$packageName:xboxcloud") {
            if (android.os.Build.VERSION.SDK_INT >= 28) android.webkit.WebView.setDataDirectorySuffix("xboxcloud")
            return
        }
        if (process == "$packageName:xcloudnative") {
            com.droiddeck.launcher.stores.StoresState.init(this)
            return
        }
        if (process == "$packageName:vr_recovery" || process == "$packageName:rgb_diagnostic" ||
            process == "$packageName:shortcuts_sync" || process == "$packageName:bottom_desktop") return
        CrashHandler.install(this)
        com.droiddeck.launcher.input.ShortcutsRelay.Holder.install(this)
        com.droiddeck.launcher.ui.NavTabs.load(this)
        com.droiddeck.launcher.ui.DrawerPages.load(this)
        com.droiddeck.launcher.ui.DeveloperTools.load(this)
        com.droiddeck.launcher.session.QuestExperimental.initialize(this)
        com.droiddeck.launcher.session.SessionPrefs.applyNtsyncDefault(this)
        com.droiddeck.launcher.session.SessionPrefs.settleGpuDriverMode(this)
        com.droiddeck.launcher.session.SessionPrefs.settleStoresTabOrder(this, com.droiddeck.launcher.stores.Store.tabbed.map { it.id })
        com.droiddeck.launcher.core.DownloadSource.init(this)
        prefetchAddonPacks()
        GpuClockPin.clearLeftover(this)
        com.droiddeck.launcher.input.UsbMouse.returnLeftover(this)
        BwrapSpawner.start(this)
        com.droiddeck.launcher.runtime.RootSpawner.start(this)
        com.droiddeck.launcher.frontend.GameFileSync.start(this)
        com.droiddeck.launcher.stores.StoresState.init(this)
        com.droiddeck.launcher.stores.StoresState.register(com.droiddeck.launcher.stores.battlenet.BattleNetBackend)
    }

    private fun prefetchAddonPacks() {
        val app = this
        Thread({
            runCatching {
                if (com.droiddeck.launcher.runtime.LinuxRuntime.rootDir(app).isDirectory) {
                    if (!com.droiddeck.launcher.runtime.LinuxRuntime.patchedProot(app)) com.droiddeck.launcher.core.AddonPack.PROOT.ensure(app)
                    com.droiddeck.launcher.core.AddonPack.DIRECTAUDIO.ensure(app)
                    com.droiddeck.launcher.session.SessionFiles.ensureDirtStandIn(app)
                }
            }.onFailure { android.util.Log.w("App", "add-on pack prefetch failed", it) }
        }, "addon-packs").start()
    }
}
