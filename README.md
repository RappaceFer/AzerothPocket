<p align="center"><img src="docs/azeroth-pocket.jpg" width="80%" alt="Azeroth Pocket"></p>

# Azeroth Pocket

World of Warcraft on an Android phone or tablet, running **on the device itself**, with full touch controls.

> **Azeroth Pocket is based on [DroidDeck](https://github.com/Droid-Deck/DroidDeck) 0.8.0** (GPL-3.0).
> The engine (Linux runtime, Proton, FEX, graphics drivers, compositor) is the work of the DroidDeck team.
> Azeroth Pocket is an independent fork that keeps only what WoW needs. Please do not report its bugs to DroidDeck.

*[Version française plus bas](#français)*

## What it adds

- **Made for WoW only**: Steam, desktop mode, emulators and other stores are gone.
- **Touch controls**: two sticks, round menu, keyboard, tap and double-tap gestures (from [StreamTouch](https://github.com/RappaceFer/StreamTouch)).
- **Streaming Touch addon included**: spell arc, bags, minimap and unit frames, laid out for phone or tablet.
- **Less heat**: frame limit (20, 24, 30 or 60), Economy preset, 60 Hz screen.
- **Picture**: three resolutions (Light, Sharp, Very sharp) and three looks (Normal, Sharp, Divine), changed from the in-game Grimoire.
- **Addons**: browse and install from the app. CurseForge search needs your own API key; none is included.

## Install

1. Android 9 or newer, 64-bit, Adreno 730 or newer recommended. Tested on a POCO F7 and a Xiaomi Pad 8 only.
2. Download the APK from **Releases** and install it.
3. Open it, let it download the Linux runtime, then sign in to Battle.net and install WoW. Allow for WoW's own size (about 50 GB for Forever).

You need your own Battle.net account and game. No game file is included. Playing this way is not supported by Blizzard: you use it at your own risk.

## Build

Same tools as DroidDeck, see [README-DroidDeck.md](README-DroidDeck.md). The addon in `app/src/main/assets/azeroth/StreamingTouch.zip` is the
[Streaming Touch](https://github.com/RappaceFer/StreamTouch) addon plus two app-only files, `AzerothPocketBase.lua` and `AzerothPocket.lua`.

## Credits and licences

- **[DroidDeck](https://github.com/Droid-Deck/DroidDeck)**, GPL-3.0: the base of this app. Its full history is kept in this repository.
- **[Moonlight](https://moonlight-stream.org)**, GPL-3.0: base of StreamTouch, where the touch layer comes from.
- **[game-icons.net](https://game-icons.net)** (Lorc, Delapouite, Caro Asercion, sbed), CC BY 3.0: icons, coloured by the app.
- **Snapdragon GSR**, BSD-3-Clause.
- Streaming Touch addon: MIT.

Azeroth Pocket is released under the **GPL-3.0**, like DroidDeck. See [LICENSE](LICENSE).

Unofficial fan project, not affiliated with or endorsed by Blizzard Entertainment or the DroidDeck team.
World of Warcraft, Warcraft and Battle.net are trademarks of Blizzard Entertainment, Inc.

---

## Français

World of Warcraft sur un téléphone ou une tablette Android, **directement sur l'appareil**, avec des commandes tactiles complètes.

> **Azeroth Pocket est basé sur [DroidDeck](https://github.com/Droid-Deck/DroidDeck) 0.8.0** (GPL-3.0).
> Le moteur (système Linux, Proton, FEX, pilotes graphiques, affichage) est le travail de l'équipe DroidDeck.
> Azeroth Pocket est une version indépendante qui ne garde que ce qui sert à WoW. Merci de ne pas signaler ses bugs à DroidDeck.

- **Seulement pour WoW** : Steam, le bureau, les émulateurs et les autres boutiques sont retirés.
- **Commandes tactiles** : deux joysticks, menu rond, clavier, gestes (repris de StreamTouch).
- **Addon Streaming Touch inclus** : arc de sorts, sacs, mini-carte et cadres, placés pour téléphone ou tablette.
- **Moins de chauffe** : 20, 24, 30 ou 60 images par seconde, préréglage Économie, écran à 60 Hz.
- **Image** : trois définitions (Légère, Nette, Très nette) et trois ambiances (Normal, Net, Divin), depuis le Grimoire.
- **Addons** : à chercher et installer depuis l'appli. La recherche CurseForge demande ta propre clé ; aucune n'est fournie.

**Installation** : Android 9 ou plus, 64 bits, Adreno 730 ou plus conseillé (testé seulement sur POCO F7 et Xiaomi Pad 8). Installe l'APK des
**Releases**, laisse l'appli télécharger le système, connecte-toi à Battle.net et installe WoW (environ 50 Go pour Forever).

Il faut ton compte Battle.net et ton jeu. Aucun fichier du jeu n'est fourni. Blizzard ne prend pas en charge cette façon de jouer : c'est à tes risques.

Projet de fan non officiel, sans lien avec Blizzard Entertainment ni avec l'équipe DroidDeck.

Made in Rappace
