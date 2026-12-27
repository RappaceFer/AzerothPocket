package com.droiddeck.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droiddeck.launcher.wowtouch.Accueil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Azeroth Pocket : à côté du bouton Jouer, le choix de la version de WoW (quand il y en a plusieurs). */
@Composable
internal fun VersionsWow(cle: Any?) {
    val ctx = LocalContext.current
    val versions by produceState(emptyList<Pair<String, String>>(), cle) {
        value = withContext(Dispatchers.IO) { runCatching { Accueil.versions(ctx).toList() }.getOrDefault(emptyList()) }
    }
    val colors0 = MaterialTheme.colorScheme
    val forme0 = RoundedCornerShape(50)
    if (versions.size < 2) { InstallerAutre(ctx, colors0.onSurface, forme0); return }
    var choisie by remember(versions) { mutableStateOf(Accueil.choisie(ctx, versions.map { it.first })) }
    val colors = MaterialTheme.colorScheme
    val forme = RoundedCornerShape(50)
    versions.forEach { (code, nom) ->
        val actif = code == choisie
        Box(
            Modifier.clip(forme)
                .background(if (actif) colors.primary else Color.Black.copy(alpha = 0.55f))
                .border(1.dp, if (actif) colors.primary else Color.White.copy(alpha = 0.25f), forme)
                .clickable { choisie = code; Accueil.choisir(ctx, code) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(court(nom), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (actif) colors.onPrimary else Color.White)
        }
    }
    InstallerAutre(ctx, colors.onSurface, forme)
}

/** Petit bouton « + Installer » : ouvre Battle.net pour installer une autre version de WoW. */
@Composable
private fun InstallerAutre(ctx: android.content.Context, couleur: Color, forme: RoundedCornerShape) {
    Box(
        Modifier.clip(forme).background(Color.Black.copy(alpha = 0.55f)).border(1.dp, Color.White.copy(alpha = 0.25f), forme)
            .clickable { (ctx as? com.droiddeck.launcher.FrontEndActivity)?.ouvrirBattleNet(emptyList()) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text("+ Installer", fontSize = 14.sp, color = couleur.copy(alpha = 0.85f)) }
}

private fun court(nom: String): String = when {
    nom.startsWith("WoW ") -> nom.removePrefix("WoW ")
    nom.contains("Classic", ignoreCase = true) -> nom.replace("World of Warcraft", "").trim().ifEmpty { "Classic" }
    nom.equals("World of Warcraft", ignoreCase = true) -> "Retail"
    else -> nom.replace("World of Warcraft", "WoW").trim()
}
