package com.droiddeck.launcher.frontend

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** L'accueil : le mur (captures WoW + images d'actus) et la liste des actus WoW, remplis par wowtouch.Mur. */
object SteamFeatured {
    data class Game(val appId: Int, val name: String, val art: String)
    data class Actu(val titre: String, val lien: String, val image: String, val source: String, val quand: Long)

    var games by mutableStateOf<List<Game>>(emptyList())
    var actus by mutableStateOf<List<Actu>>(emptyList())
}
