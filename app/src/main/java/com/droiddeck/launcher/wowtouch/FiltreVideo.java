package com.droiddeck.launcher.wowtouch;

import android.content.Context;
import android.preference.PreferenceManager;

/** Azeroth Pocket : les ambiances de l'image, « Mon réglage » et le lissage des bords. SessionActivity les applique avec les effets du compositeur. */
public final class FiltreVideo {
    private static final String CLE = "touch_filtre";
    private FiltreVideo() {}

    public enum Ambiance {
        NORMAL("aucun", "Normal", "Normal", "L'image du jeu, sans retouche. Le plus léger.", "The game picture, untouched. The lightest."),
        NET("net", "Net", "Sharp", "Contours et textes plus nets, couleurs à peine relevées.", "Sharper edges and text, colours barely lifted."),
        DIVIN("divin", "Divin", "Divine", "Net, lumineux, couleurs riches, ciels sans bandes. Fait travailler un peu plus la puce.",
                "Sharp, bright, rich colours, smooth skies. Works the chip a little more."),
        FEERIQUE("feerique", "Féerique", "Fairytale", "Doux et lumineux, ombres éclaircies. Bien la nuit et en forêt.",
                "Soft and bright, lifted shadows. Good at night and in forests."),
        SOMBRE("sombre", "Sombre", "Dark", "Contrasté et un peu moins coloré. Pour les donjons.",
                "Contrasted, slightly less colourful. For dungeons."),
        PERSO("perso", "Mon réglage", "My look", "Tes curseurs, dans « Mon réglage ».", "Your sliders, in “My look”.");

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

    // ---- Mon réglage : lumière, contraste, couleurs, ombres, netteté, ciels sans bandes (0 ou 1) ----
    public static final int LUMIERE = 0, CONTRASTE = 1, COULEURS = 2, OMBRES = 3, NETTETE = 4, CIEL = 5;
    private static final String CLE_PERSO = "azeroth_mon_reglage", CLE_LISSAGE = "azeroth_lissage";
    private static final int[] NEUTRE = {0, 0, 100, 0, 0, 0}, MINI = {-15, 0, 50, -20, 0, 0}, MAXI = {20, 40, 170, 40, 100, 1};
    public static int mini(int i) { return MINI[i]; }
    public static int maxi(int i) { return MAXI[i]; }

    public static int[] perso(Context c) {
        int[] v = NEUTRE.clone();
        String s = PreferenceManager.getDefaultSharedPreferences(c).getString(CLE_PERSO, null);
        if (s == null) return v;
        String[] m = s.split(",");
        for (int i = 0; i < Math.min(v.length, m.length); i++) {
            try { v[i] = Math.max(MINI[i], Math.min(MAXI[i], Integer.parseInt(m[i].trim()))); } catch (NumberFormatException ignore) {}
        }
        return v;
    }

    /** null : tout remettre à neutre. */
    public static void perso(Context c, int[] v) {
        StringBuilder s = new StringBuilder();
        for (int x : v == null ? NEUTRE : v) s.append(s.length() == 0 ? "" : ",").append(x);
        PreferenceManager.getDefaultSharedPreferences(c).edit().putString(CLE_PERSO, s.toString()).apply();
    }

    /** Lissage des bords : 0 = aucun (d'origine), 1 = FXAA, 2 = SMAA. */
    public static int lissage(Context c) {
        return Math.max(0, Math.min(2, PreferenceManager.getDefaultSharedPreferences(c).getInt(CLE_LISSAGE, 0)));
    }
    public static void lissage(Context c, int v) {
        PreferenceManager.getDefaultSharedPreferences(c).edit().putInt(CLE_LISSAGE, v).apply();
    }

    public static void retenir(Context c, Ambiance a) {
        PreferenceManager.getDefaultSharedPreferences(c).edit().putString(CLE, a.cle).apply();
    }
}
