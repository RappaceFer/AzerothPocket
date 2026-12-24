package com.droiddeck.launcher.wowtouch;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Point;
import android.util.Log;
import android.view.WindowManager;
import com.droiddeck.launcher.runtime.BattleNet;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Azeroth Pocket : moins de chauffe (repris de l'ancienne version).
 * - Avant chaque lancement, la config de WoW (WTF/Config.wtf) reçoit la limite d'images (30 ou 60, 5 en arrière-plan)
 *   et, si « Économie » est coché, un préréglage léger (DX11, rendu à 75 % + FSR, ombres basses, sans SSAO ni anticrénelage…).
 * - L'écran est plafonné à 60 Hz pendant le jeu (PerfMode.peakRefreshCap).
 * - La définition de la session (Légère, Nette, Très nette), agrandie par Snapdragon GSR.
 */
public final class Economie {
    private Economie() {}

    private static final String TAG = "AzerothPocket";
    private static final String PREFS = "azeroth_pocket";

    // ---- Réglages de l'appli ----
    private static int limite(int v) { return v == 20 || v == 24 || v == 60 ? v : 30; }
    public static int fps(Context c) { return limite(c.getSharedPreferences(PREFS, 0).getInt("fps", 30)); }
    public static void fps(Context c, int v) { c.getSharedPreferences(PREFS, 0).edit().putInt("fps", limite(v)).apply(); }
    public static boolean economie(Context c) { return c.getSharedPreferences(PREFS, 0).getBoolean("economie", true); }
    public static void economie(Context c, boolean v) { c.getSharedPreferences(PREFS, 0).edit().putBoolean("economie", v).apply(); }
    public static boolean ecran60(Context c) { return c.getSharedPreferences(PREFS, 0).getBoolean("ecran60", true); }
    public static void ecran60(Context c, boolean v) { c.getSharedPreferences(PREFS, 0).edit().putBoolean("ecran60", v).apply(); }

    // ---- Config de WoW ----

    static Map<String, String> reglages(Context c) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("maxFPS", String.valueOf(fps(c)));
        m.put("useMaxFPS", "1");
        m.put("maxFPSBk", "5");
        m.put("useMaxFPSBk", "1");
        if (economie(c)) {
            m.put("gxApi", "D3D11");
            m.put("renderScale", definition(c) == 0 ? "0.75" : "0.67"); // l'interface reste à la définition de la session
            m.put("ResampleQuality", "3");          // FSR
            m.put("graphicsShadowQuality", "0");     // basses
            m.put("graphicsSSAO", "0");              // désactivée
            m.put("MSAAQuality", "0");               // pas d'anticrénelage
            m.put("ffxAntiAliasingMode", "0");
            m.put("graphicsLiquidDetail", "0");      // eau basse
            m.put("graphicsParticleDensity", "1");   // particules basses
            m.put("graphicsViewDistance", "3");      // distance d'affichage
            m.put("graphicsSpellDensity", "0");      // densité des sorts : Essentiel
            m.put("RAIDsettingsEnabled", "0");       // mêmes réglages en raid
        }
        return m;
    }

    /** Écrit les réglages dans chaque WoW installé (toutes les versions : _retail_, _forever_, _classic_…). */
    public static void appliquer(Context c) {
        Map<String, String> voulu = reglages(c);
        try {
            for (BattleNet.Game j : BattleNet.INSTANCE.games(c)) {
                String code = j.getCode();
                if (code == null || !code.startsWith("WoW")) continue;
                File d = j.getFolder();
                if (d == null || !d.isDirectory()) continue;
                File[] saveurs = d.listFiles(f -> f.isDirectory() && f.getName().length() > 2
                        && f.getName().startsWith("_") && f.getName().endsWith("_"));
                if (saveurs != null && saveurs.length > 0) for (File s : saveurs) ecrire(new File(s, "WTF/Config.wtf"), voulu);
                else if (d.getName().startsWith("_") && d.getName().endsWith("_")) ecrire(new File(d, "WTF/Config.wtf"), voulu);
            }
        } catch (Throwable t) {
            Log.w(TAG, "config WoW non écrite", t);
        }
    }

    static String fusionner(String texte, Map<String, String> voulu) {
        String nl = texte.contains("\r\n") ? "\r\n" : "\n";
        StringBuilder fin = new StringBuilder();
        for (Map.Entry<String, String> e : voulu.entrySet()) {
            String ligne = "SET " + e.getKey() + " \"" + e.getValue() + "\"";
            Matcher m = Pattern.compile("(?im)^SET\\s+" + Pattern.quote(e.getKey()) + "\\s+\"[^\"\\r\\n]*\"[ \\t]*$").matcher(texte);
            if (m.find()) texte = m.replaceAll(Matcher.quoteReplacement(ligne));
            else fin.append(ligne).append(nl);
        }
        if (fin.length() == 0) return texte;
        if (!texte.isEmpty() && !texte.endsWith("\n")) texte += nl;
        return texte + fin;
    }

    /**
     * L'échelle de l'interface, si le joueur n'en a pas choisi : 1, soit 768 points de haut à toute définition. Sans ça,
     * le jeu choisit selon la définition et l'interface peut changer de taille. Une échelle choisie en jeu est gardée.
     */
    static Map<String, String> avecEchelle(String avant, Map<String, String> voulu) {
        if (Pattern.compile("(?im)^SET\\s+(useUiScale|uiScale)\\s").matcher(avant).find()) return voulu;
        Map<String, String> m = new LinkedHashMap<>(voulu);
        m.put("useUiScale", "1");
        m.put("uiScale", "1");
        return m;
    }

    private static void ecrire(File config, Map<String, String> voulu) {
        try {
            String avant = config.isFile() ? new String(Files.readAllBytes(config.toPath()), StandardCharsets.UTF_8) : "";
            String apres = fusionner(avant, avecEchelle(avant, voulu));
            if (apres.equals(avant)) return;
            File dossier = config.getParentFile();
            if (dossier != null && !dossier.isDirectory() && !dossier.mkdirs()) return;
            File tmp = new File(config.getPath() + ".azeroth");
            Files.write(tmp.toPath(), apres.getBytes(StandardCharsets.UTF_8));
            if (!tmp.renameTo(config)) {
                Files.write(config.toPath(), apres.getBytes(StandardCharsets.UTF_8));
                tmp.delete();
            }
            Log.i(TAG, "config WoW : " + voulu.size() + " réglages dans " + config);
        } catch (Throwable t) {
            Log.w(TAG, "config WoW " + config, t);
        }
    }

    // ---- Écran à 60 Hz ----

    /** Plafond d'écran pendant le jeu : celui du téléphone, et 60 Hz au plus si demandé. */
    public static float plafondHz(Context c, float peak) {
        float plafond = peak;
        try { if (ecran60(c)) plafond = Math.min(plafond, 60f); } catch (Throwable ignore) {}
        return plafond;
    }

    // ---- Définition de la session ----

    /** 0 = légère (~1280 de large), 1 = nette (~1600), 2 = très nette (~1920). */
    public static int definition(Context c) {
        return Math.max(0, Math.min(2, c.getSharedPreferences(PREFS, 0).getInt("definition", 1)));
    }

    public static void definition(Context c, int niveau) {
        c.getSharedPreferences(PREFS, 0).edit().putInt("definition", niveau).apply();
        int[] t = taille(c, niveau);
        c.getSharedPreferences("session", Context.MODE_PRIVATE).edit()
                .putString("displayResolution.steam", t[0] + "x" + t[1]).putBoolean("azerothDefinitionV2", true).apply();
        Log.i(TAG, "définition de session : " + t[0] + "x" + t[1]);
    }

    /** La taille de la session, à la forme de l'écran : tablette 1280/1600/1920 de large, téléphone 720/900/1080 de haut. */
    public static int[] taille(Context c, int niveau) {
        Point p = new Point();
        ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p);
        int grand = Math.max(p.x, p.y), petit = Math.max(1, Math.min(p.x, p.y));
        int l, h;
        if ((float) grand / petit >= 1.9f) {
            h = new int[]{720, 900, 1080}[niveau];
            l = Math.round((float) h * grand / petit);
        } else {
            l = new int[]{1280, 1600, 1920}[niveau];
            h = Math.round((float) l * petit / grand);
        }
        return new int[]{l + (l & 1), h + (h & 1)};
    }

    /** v1.1 : passe une fois de « légère » (floue sur un grand écran) à « nette ». Une définition choisie à la main reste. */
    public static void definitionUneFois(Context c) {
        try {
            SharedPreferences s = c.getSharedPreferences("session", Context.MODE_PRIVATE);
            if (s.getBoolean("azerothDefinitionV2", false)) return;
            boolean premiere = !s.getBoolean("azerothDefinitionV1", false);
            String avant = s.getString("displayResolution.steam", "");
            int[] t = taille(c, 0);
            if (premiere) s.edit().putInt("upscaler", 3).putBoolean("azerothDefinitionV1", true).apply(); // Snapdragon GSR
            if (premiere || avant.isEmpty() || avant.equals("720p") || avant.equals(t[0] + "x" + t[1])) definition(c, 1);
            else {
                s.edit().putBoolean("azerothDefinitionV2", true).apply();
                c.getSharedPreferences(PREFS, 0).edit().putInt("definition", 0).apply();
            }
        } catch (Throwable t) {
            Log.w(TAG, "définition de session", t);
        }
    }

    /**
     * Battle.net sous Wine : son navigateur intégré (CEF) affiche des fenêtres blanches ou incomplètes avec
     * l'accélération matérielle (connexion, code de sécurité). On la coupe dans Battle.net.config.
     */
    public static void battleNetSansAcceleration(Context c) {
        try {
            File f = new File(BattleNet.INSTANCE.prefix(c), "pfx/drive_c/users/steamuser/AppData/Roaming/Battle.net/Battle.net.config");
            org.json.JSONObject racine = new org.json.JSONObject();
            if (f.isFile()) try {
                racine = new org.json.JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
            } catch (Throwable illisible) { return; }
            org.json.JSONObject client = racine.optJSONObject("Client");
            if (client == null) { client = new org.json.JSONObject(); racine.put("Client", client); }
            if ("false".equals(client.optString("HardwareAcceleration"))) return;
            client.put("HardwareAcceleration", "false");
            File d = f.getParentFile();
            if (d != null && !d.isDirectory() && !d.mkdirs()) return;
            Files.write(f.toPath(), racine.toString(2).getBytes(StandardCharsets.UTF_8));
            Log.i(TAG, "Battle.net : accélération matérielle du navigateur coupée");
        } catch (Throwable t) {
            Log.w(TAG, "Battle.net.config", t);
        }
    }

    /** Tout ce qui se fait juste avant un lancement de WoW (hors du fil de l'écran). */
    public static void avantLancement(Context c) {
        battleNetSansAcceleration(c);
        definitionUneFois(c);
        appliquer(c);
    }
}
