package com.droiddeck.launcher.stores

enum class Store(val id: String, val label: String, val shortLabel: String) {
    BATTLENET("battlenet", "Battle.net", "Battle.net"),
    STEAM("steamstore", "Steam", "Steam");

    val folder: String get() = shortLabel

    /** The Library tab its games list under: Steam's are the Steam client's own tab. */
    val librarySource: String get() = if (this == STEAM) com.droiddeck.launcher.frontend.Library.SOURCE_STEAM else id

    companion object {
        fun byId(id: String?): Store? = entries.firstOrNull { it.id == id }

        /** The stores with a tab of their own; Steam's games list in the Library's Steam tab. */
        val tabbed: List<Store> get() = entries - STEAM
    }
}
