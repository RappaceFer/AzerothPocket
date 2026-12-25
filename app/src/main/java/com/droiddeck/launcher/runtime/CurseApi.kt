package com.droiddeck.launcher.runtime

import android.content.Context
import com.droiddeck.launcher.core.Downloader
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Azeroth Pocket : les addons de CurseForge par leur API officielle, avec la clé personnelle du joueur.
 * Aucune clé n'est livrée avec l'appli : elle est tapée ici, gardée dans les données privées de l'appli, et n'est
 * envoyée qu'à api.curseforge.com. Un addon dont l'auteur refuse le téléchargement hors de CurseForge est respecté.
 */
object CurseApi {
    const val PREFIXE = "cf-"
    const val CONSOLE = "https://console.curseforge.com/"
    private const val API = "https://api.curseforge.com/v1/"
    private const val JEU = 1 // World of Warcraft
    private const val CLASSE_ADDONS = 1
    private const val PREFS = "azeroth_curseforge"

    class Refus(message: String) : IOException(message)

    internal class Cible(val type: Int?, val version: String?)
    internal class Fichier(val id: Long, val nom: String)

    fun cle(c: Context): String = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cle", "").orEmpty()
    fun cle(c: Context, v: String) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("cle", v.trim()).apply()
    }

    private fun tr(c: Context, fr: String, en: String): String = if (c.resources.configuration.locales[0]?.language == "fr") fr else en

    private fun lire(c: Context, chemin: String): JSONObject {
        val con = URL(API + chemin).openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 20_000
            con.readTimeout = 30_000
            con.instanceFollowRedirects = false // la clé ne part jamais vers un autre site
            con.setRequestProperty("x-api-key", cle(c))
            con.setRequestProperty("Accept", "application/json")
            con.setRequestProperty("User-Agent", "AzerothPocket")
            when (val code = con.responseCode) {
                200 -> return JSONObject(con.inputStream.bufferedReader().use { it.readText() })
                401, 403 -> throw Refus(tr(c, "CurseForge refuse cette clé. Vérifie-la, ou attends qu'elle soit activée.",
                    "CurseForge refused this key. Check it, or wait until it is activated."))
                429 -> throw IOException(tr(c, "Trop de demandes à CurseForge : attends une minute.", "Too many CurseForge requests: wait a minute."))
                else -> throw IOException("CurseForge : $code")
            }
        } finally {
            con.disconnect()
        }
    }

    // ---- La version du jeu ----

    @Volatile private var types: List<Pair<Int, String>>? = null

    /** Le mot qui reconnaît la version du jeu dans les noms de CurseForge (« World of Warcraft Forever »…). */
    internal fun mot(dossier: String): String? = when (WowAddonCatalog.baseFolder(dossier)) {
        WowAddonCatalog.FOREVER -> "forever"
        WowAddonCatalog.RETAIL -> "retail"
        else -> null
    }

    internal fun type(liste: List<Pair<Int, String>>, dossier: String): Int? {
        val m = mot(dossier) ?: return null
        return liste.firstOrNull { it.second.lowercase().contains(m) }?.first
    }

    private fun cible(c: Context, t: WowAddons.Target): Cible {
        val liste = types ?: run {
            val d = lire(c, "games/$JEU/version-types").optJSONArray("data") ?: JSONArray()
            (0 until d.length()).map { d.getJSONObject(it) }.map { it.optInt("id") to (it.optString("name") + " " + it.optString("slug")) }.also { types = it }
        }
        val version = WowAddons.flavorDir(t)?.let(WowAddonCatalog::clientVersion)?.split('.')?.take(3)?.joinToString(".")
        return Cible(type(liste, t.flavor), version)
    }

    // ---- Lecture des réponses ----

    /** Le fichier à prendre pour ce jeu : la version stable la plus récente, sinon bêta, sinon alpha. */
    internal fun choisir(mod: JSONObject, cible: Cible): Fichier? {
        val a = mod.optJSONArray("latestFilesIndexes") ?: return null
        val tous = (0 until a.length()).map { a.getJSONObject(it) }
        val branche = cible.version?.split('.')?.take(2)?.joinToString(".")
        val bons = when {
            cible.type != null -> tous.filter { it.optInt("gameVersionTypeId", -1) == cible.type }
            branche != null -> tous.filter { it.optString("gameVersion") == branche || it.optString("gameVersion").startsWith("$branche.") }
            else -> tous
        }
        val f = bons.sortedWith(compareBy<JSONObject> { it.optInt("releaseType", 3) }.thenByDescending { it.optLong("fileId") }).firstOrNull() ?: return null
        return Fichier(f.optLong("fileId"), f.optString("filename").removeSuffix(".zip").trim())
    }

    internal fun lireAddon(mod: JSONObject, cible: Cible): WowAddonCatalog.Addon? {
        val f = choisir(mod, cible) ?: return null
        val fichiers = mod.optJSONArray("latestFiles") ?: JSONArray()
        val detail = (0 until fichiers.length()).map { fichiers.getJSONObject(it) }.firstOrNull { it.optLong("id") == f.id }
        val modules = detail?.optJSONArray("modules") ?: JSONArray()
        return WowAddonCatalog.Addon(
            PREFIXE + mod.optLong("id"), mod.optString("name"),
            mod.optJSONArray("authors")?.optJSONObject(0)?.optString("name").orEmpty(), f.nom,
            mod.optLong("downloadCount"), 0L,
            mod.optJSONObject("logo")?.optString("thumbnailUrl")?.takeIf { WowAddonCatalog.isHttps(it) },
            (0 until modules.length()).map { modules.getJSONObject(it).optString("name") }.filter { it.isNotEmpty() },
        )
    }

    private const val PAR_PAGE = 40

    fun search(c: Context, cibleJeu: WowAddons.Target, mots: String, ordre: WowAddonCatalog.Sort, page: Int): WowAddonCatalog.Page {
        val cible = cible(c, cibleJeu)
        val tri = when (ordre) {
            WowAddonCatalog.Sort.POPULAR -> "sortField=2&sortOrder=desc"
            WowAddonCatalog.Sort.UPDATED -> "sortField=3&sortOrder=desc"
            WowAddonCatalog.Sort.NAME -> "sortField=4&sortOrder=asc"
            WowAddonCatalog.Sort.DOWNLOADS -> "sortField=6&sortOrder=desc"
        }
        val filtre = cible.type?.let { "&gameVersionTypeId=$it" } ?: cible.version?.let { "&gameVersion=" + URLEncoder.encode(it, "UTF-8") }.orEmpty()
        val r = lire(c, "mods/search?gameId=$JEU&classId=$CLASSE_ADDONS&$tri$filtre&pageSize=$PAR_PAGE&index=${page * PAR_PAGE}" +
            "&searchFilter=" + URLEncoder.encode(mots.trim(), "UTF-8"))
        val d = r.optJSONArray("data") ?: JSONArray()
        val total = r.optJSONObject("pagination")?.optInt("totalCount") ?: 0
        val suite = d.length() > 0 && (page + 1) * PAR_PAGE < minOf(total, 9_900)
        return WowAddonCatalog.Page((0 until d.length()).mapNotNull { lireAddon(d.getJSONObject(it), cible) }, suite)
    }

    /** Télécharge le bon fichier dans [dest] et rend sa version (le nom du fichier). */
    fun download(c: Context, addon: WowAddonCatalog.Addon, cibleJeu: WowAddons.Target, dest: File, progress: (Int) -> Unit): String {
        val id = addon.id.removePrefix(PREFIXE)
        val mod = lire(c, "mods/$id").getJSONObject("data")
        val f = choisir(mod, cible(c, cibleJeu)) ?: throw IOException(tr(c, "Pas de fichier pour cette version de WoW", "No file for this WoW version"))
        val o = lire(c, "mods/$id/files/${f.id}").getJSONObject("data")
        val url = if (o.isNull("downloadUrl")) "" else o.optString("downloadUrl")
        if (!WowAddonCatalog.isHttps(url)) throw IOException(tr(c, "Son auteur ne permet le téléchargement que sur CurseForge", "Its author only allows downloads on CurseForge"))
        val sommes = o.optJSONArray("hashes") ?: JSONArray()
        val md5 = (0 until sommes.length()).map { sommes.getJSONObject(it) }.firstOrNull { it.optInt("algo") == 2 }?.optString("value")
        dest.parentFile?.mkdirs()
        dest.delete()
        val ok = Downloader.downloadFile(url, dest, false) { x -> if (x >= 0) progress((x * 100).toInt().coerceIn(0, 100)) }
        if (!ok || !dest.isFile) { dest.delete(); throw IOException(tr(c, "Le téléchargement a échoué", "The download failed")) }
        if (!WowAddonCatalog.md5Matches(dest, md5)) { dest.delete(); throw IOException(tr(c, "Fichier abîmé, réessaie", "Damaged file, try again")) }
        progress(100)
        return f.nom
    }
}
