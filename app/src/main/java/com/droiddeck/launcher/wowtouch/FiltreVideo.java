package com.droiddeck.launcher.wowtouch;

import android.content.Context;
import android.preference.PreferenceManager;

/** Azeroth Pocket : les trois ambiances de l'image. SessionActivity les applique avec les effets du compositeur. */
public final class FiltreVideo {
    private static final String CLE = "touch_filtre";
    private FiltreVideo() {}

    public enum Ambiance {
        NORMAL("aucun", "Normal", "Normal", "L'image du jeu, sans retouche. Le plus léger.", "The game picture, untouched. The lightest."),
        NET("net", "Net", "Sharp", "Contours et textes plus nets, couleurs à peine relevées.", "Sharper edges and text, colours barely lifted."),
        DIVIN("divin", "Divin", "Divine", "Net, lumineux, couleurs riches, ciels sans bandes. Fait travailler un peu plus la puce.",
                "Sharp, bright, rich colours, smooth skies. Works the chip a little more.");

        final String cle, fr, en, aideFr, aideEn;
        Ambiance(String cle, String fr, String en, String aideFr, String aideEn) {
            this.cle = cle; this.fr = fr; this.en = en; this.aideFr = aideFr; this.aideEn = aideEn;
        }
        public Ambiance suivante() { return values()[(ordinal() + 1) % values().length]; }
        public String nom(Context c) { return Traduction.texte(c, fr, en); }
        public String aide(Context c) { return Traduction.texte(c, aideFr, aideEn); }
        static Ambiance de(String cle) {
            for (Ambiance a : values()) if (a.cle.equals(cle)) return a;
            return NORMAL;
        }
    }

    public static Ambiance ambiance(Context c) {
        return Ambiance.de(PreferenceManager.getDefaultSharedPreferences(c).getString(CLE, "aucun"));
    }

    public static void retenir(Context c, Ambiance a) {
        PreferenceManager.getDefaultSharedPreferences(c).edit().putString(CLE, a.cle).apply();
    }
}
