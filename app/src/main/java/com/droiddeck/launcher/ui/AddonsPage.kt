package com.droiddeck.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droiddeck.launcher.runtime.WowAddons

/** Azeroth Pocket : l'onglet Addons de WoW (StreamingTouch est posé tout seul par l'appli). */
@Composable
internal fun AddonsPage(s: FrontEndState, a: FrontEndActions, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val wow = remember(s.steamGames) { s.steamGames.firstOrNull { runCatching { WowAddons.targets(it) }.getOrDefault(emptyList()).isNotEmpty() } }
    Column(modifier.verticalScroll(rememberScrollState())) {
        Text("Addons", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.padding(bottom = 6.dp))
        Text(
            "StreamingTouch est installé et mis à jour automatiquement. Ajoute ici tes autres addons.",
            fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 14.dp),
        )
        if (wow == null) Text(
            "Installe World of Warcraft depuis l'onglet Battle.net : tes addons apparaîtront ici.",
            fontSize = 15.sp, color = colors.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        ) else {
            val cibles = remember(wow.gameId, wow.gameFiles) { WowAddons.targets(wow) }
            AddonsTab(wow, cibles, s.sessionRunning, a)
        }
    }
}
