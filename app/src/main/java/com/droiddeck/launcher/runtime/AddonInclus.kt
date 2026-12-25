package com.droiddeck.launcher.runtime

import android.content.Context
import android.util.Log
import com.droiddeck.launcher.frontend.Library
import java.io.File

/**
 * Azeroth Pocket : l'addon StreamingTouch est livré dans l'appli (assets/azeroth/StreamingTouch.zip).
 * Dès que WoW est installé, il est posé dans Interface/AddOns, et remis à jour quand l'appli en apporte un plus récent.
 * Une version plus récente (CurseForge, WoWInterface, à la main) n'est jamais écrasée : l'appli y ajoute seulement ses
 * deux fichiers, AzerothPocketBase.lua et AzerothPocket.lua (voir greffer).
 */
object AddonInclus {
    private const val TAG = "AddonInclus"
    const val NOM = "StreamingTouch"
    const val VERSION = "4.1.6"
    /** Empreinte de la copie livrée (fichier AzerothPocket.txt) : même version mais contenu changé, on la repose. */
    private const val EMPREINTE = "4dad5108bbac65e8"
    private const val ASSET = "azeroth/StreamingTouch.zip"

    @Synchronized
    fun installer(context: Context, jeux: List<Library.SteamGame>) {
        val app = context.applicationContext
        val toutes = ArrayList<WowAddons.Target>()
        for (jeu in jeux) {
            // la liste sert ensuite à savoir si l'addon de l'appli est bien partout
            val cibles = runCatching { WowAddons.targets(jeu) }.getOrDefault(emptyList())
            toutes += cibles
            for (cible in cibles) runCatching { poser(app, cible) }.onFailure { Log.w(TAG, "${cible.flavor}: ${it.message}") }
        }
        if (toutes.isNotEmpty()) com.droiddeck.launcher.wowtouch.TouchConfig.setMarcheSure(app, toutes.all { empreinte(it) == EMPREINTE })
    }

    private fun empreinte(cible: WowAddons.Target): String? =
        runCatching { File(cible.addOns, "$NOM/AzerothPocket.txt").readText().trim() }.getOrNull()

    private fun poser(app: Context, cible: WowAddons.Target) {
        val actuelle = versionInstallee(File(cible.addOns, NOM))
        val ordre = actuelle?.let { comparer(it, VERSION) }
        val posee = empreinte(cible)
        if (ordre != null && ordre >= 0 && posee == EMPREINTE) return
        if (ordre != null && ordre > 0) { greffer(app, cible); return }
        cible.addOns.mkdirs()
        val zip = File(app.cacheDir, "azeroth-${NOM}-${VERSION}.zip")
        app.assets.open(ASSET).use { entree -> zip.outputStream().use { entree.copyTo(it) } }
        try {
            WowAddons.import(zip, cible, null, app)
            WowAddons.changed()
            Log.i(TAG, "${cible.flavor}: $NOM ${actuelle ?: "absent"} -> $VERSION")
        } finally {
            zip.delete()
        }
    }

    /** Un StreamingTouch plus récent que celui de l'appli : ses fichiers restent, on ajoute les deux de l'appli. */
    private fun greffer(app: Context, cible: WowAddons.Target) {
        val dossier = File(cible.addOns, NOM)
        val toc = File(dossier, "$NOM.toc")
        val avant = toc.readText()
        val fin = if (avant.contains("\r\n")) "\r\n" else "\n"
        val lignes = avant.split(fin).filterNot { it.trim() in GREFFE }.toMutableList()
        val place = lignes.indexOfFirst { it.trim().endsWith(".lua", ignoreCase = true) && !it.trim().startsWith("#") }
        if (place < 0) return
        lignes.addAll(place, GREFFE)
        val fichiers = HashMap<String, ByteArray>()
        java.util.zip.ZipInputStream(app.assets.open(ASSET)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val nom = e.name.removePrefix("$NOM/")
                if (nom in GREFFE) fichiers[nom] = zip.readBytes()
            }
        }
        if (fichiers.size != GREFFE.size) return
        for ((nom, octets) in fichiers) File(dossier, nom).writeBytes(octets)
        toc.writeText(lignes.joinToString(fin))
        File(dossier, "AzerothPocket.txt").writeText(EMPREINTE)
        WowAddons.changed()
        Log.i(TAG, "${cible.flavor}: fichiers de l'appli ajoutés à $NOM ${versionInstallee(dossier)}")
    }

    private val GREFFE = listOf("AzerothPocketBase.lua", "AzerothPocket.lua")

    private fun versionInstallee(dossier: File): String? {
        val toc = dossier.listFiles().orEmpty().firstOrNull { it.isFile && it.name.endsWith(".toc", ignoreCase = true) } ?: return null
        return runCatching { toc.readLines() }.getOrDefault(emptyList())
            .firstOrNull { it.trim().removePrefix("\uFEFF").startsWith("## Version:") }
            ?.substringAfter(':')?.trim()
    }

    private fun comparer(a: String, b: String): Int {
        val x = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }
}
