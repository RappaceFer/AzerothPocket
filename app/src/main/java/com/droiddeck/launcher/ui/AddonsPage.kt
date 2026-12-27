package com.droiddeck.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droiddeck.launcher.frontend.Library
import com.droiddeck.launcher.runtime.BattleNet
import com.droiddeck.launcher.runtime.WowAddons
import com.droiddeck.launcher.wowtouch.Accueil

/** Un WoW installé et son dossier d'addons. */
private class WowAvecAddons(val jeu: Library.SteamGame, val cible: WowAddons.Target)

/** Tous les WoW installés (Forever, Classic, Retail…), chacun une seule fois. */
private fun wowAvecAddons(jeux: List<Library.SteamGame>): List<WowAvecAddons> =
    jeux.flatMap { jeu -> runCatching { WowAddons.targets(jeu) }.getOrDefault(emptyList()).map { WowAvecAddons(jeu, it) } }
        .distinctBy { it.cible.addOns.path }

private fun nomVersion(dossier: String): String = when (dossier) {
    "_retail_" -> "Retail"
    "_forever_" -> "Forever"
    "_classic_" -> "Classic"
    "_classic_era_" -> "Classic Era"
    "_anniversary_" -> "Classic Anniversaire"
    else -> dossier.trim('_').replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** Le WoW montré en premier : celui choisi à l'accueil, sinon Forever, sinon le premier. */
private fun parDefaut(liste: List<WowAvecAddons>, code: String?): WowAvecAddons? {
    val choisi = liste.filter { w -> code != null && w.jeu.storeId?.let(BattleNet::title)?.code == code }
    return choisi.firstOrNull { it.cible.flavor == it.jeu.gameFiles?.name } ?: choisi.firstOrNull()
        ?: liste.firstOrNull { it.cible.flavor == "_forever_" } ?: liste.firstOrNull()
}

/** Azeroth Pocket : l'onglet Addons de WoW (StreamingTouch est posé tout seul par l'appli). */
@Composable
internal fun AddonsPage(s: FrontEndState, a: FrontEndActions, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val liste = remember(s.steamGames) { wowAvecAddons(s.steamGames) }
    var touche by rememberSaveable { mutableStateOf<String?>(null) }
    val wow = remember(liste, touche) {
        liste.firstOrNull { it.cible.addOns.path == touche }
            ?: parDefaut(liste, Accueil.choisie(ctx, liste.mapNotNull { w -> w.jeu.storeId?.let(BattleNet::title)?.code }.distinct()))
    }
    Column(modifier.verticalScroll(rememberScrollState())) {
        Text("Addons", fontSize = 30.sp, fontWeight = FontWeight.Bold,
            color = if (LocalPalette.current.azeroth) Color.Unspecified else colors.onBackground,
            style = if (LocalPalette.current.azeroth) LocalTextStyle.current.merge(TitreAzeroth) else LocalTextStyle.current,
            modifier = Modifier.padding(bottom = 6.dp))
        Text(
            "StreamingTouch est installé et mis à jour automatiquement. Ajoute ici tes autres addons.",
            fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 14.dp),
        )
        if (wow == null) Text(
            "Installe World of Warcraft depuis l'onglet Battle.net : tes addons apparaîtront ici.",
            fontSize = 15.sp, color = colors.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        ) else {
            if (liste.size > 1) {
                Text("Installer dans quel WoW ?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val forme = RoundedCornerShape(50)
                    liste.forEach { w ->
                        val actif = w.cible.addOns.path == wow.cible.addOns.path
                        Box(
                            Modifier.clip(forme)
                                .background(if (actif) colors.primary else colors.surfaceVariant)
                                .border(1.dp, if (actif) colors.primary else colors.outline.copy(alpha = 0.4f), forme)
                                .clickable { touche = w.cible.addOns.path }
                                .padding(horizontal = 18.dp, vertical = 11.dp),
                        ) {
                            Text(nomVersion(w.cible.flavor), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                color = if (actif) colors.onPrimary else colors.onSurfaceVariant)
                        }
                    }
                }
            }
            key(wow.cible.addOns.path) { AddonsTab(wow.jeu, listOf(wow.cible), s.sessionRunning, a) }
        }
    }
}
