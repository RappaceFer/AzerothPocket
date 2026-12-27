package com.droiddeck.launcher.wowtouch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.droiddeck.launcher.FrontEndActivity;
import com.droiddeck.launcher.runtime.BattleNet;
import com.droiddeck.launcher.session.SessionService;
import com.droiddeck.launcher.session.SessionState;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Azeroth Pocket : le lancement de WoW (repris de l'ancienne version).
 * - Le bouton « Jouer » de l'accueil ouvre Battle.net et lance WoW (choix si plusieurs versions).
 * - À l'ouverture de l'appli (démarrage à froid seulement) : WoW se lance directement si l'option est cochée.
 * - « Redémarrer » (menu rond, grimoire) : ferme la session entière, attend qu'elle soit bien finie, puis relance WoW.
 */
public final class Accueil {
    private Accueil() {}

    private static final String TAG = "AzerothPocket";
    private static final String PREFS = "azeroth_pocket";
    private static final String RELANCER = "com.rappace.azerothpocket.RELANCER";
    private static final String RELANCE_DROIDDECK = "com.droiddeck.launcher.extra.RESTARTED";

    /** Les WoW installés : code Battle.net -> nom affiché. */
    public static Map<String, String> versions(Context c) {
        Map<String, String> out = new LinkedHashMap<>();
        try {
            for (BattleNet.Game j : BattleNet.INSTANCE.games(c)) {
                String code = j.getCode();
                if (code == null || !code.startsWith("WoW")) continue;
                String nom = j.getName();
                File d = j.getFolder();
                if (d != null) {
                    String n = d.getName();
                    if (n.equals("_classic_era_")) nom = "WoW Classic Era";
                    else if (n.equals("_anniversary_")) nom = "WoW Classic Anniversaire";
                    else if (n.equals("_forever_")) nom = "WoW Forever";
                    else if (code.equals("WoWC") && new File(d, "_classic_era_").isDirectory()
                            && !new File(d, "_classic_").isDirectory() && !new File(d, "_anniversary_").isDirectory()) nom = "WoW Classic Era";
                }
                out.put(code, nom == null ? code : nom);
            }
        } catch (Throwable t) {
            Log.w(TAG, "jeux Battle.net illisibles", t);
        }
        return out;
    }

    /** Le bouton « Jouer » de l'accueil. */
    public static void jouer(Activity a) {
        Map<String, String> v = versions(a);
        if (v.size() <= 1) {
            ouvrir(a, v.isEmpty() ? new ArrayList<>() : lancer(v.keySet().iterator().next()));
            return;
        }
        // La version choisie avec les pastilles de l'accueil (sinon la dernière jouée).
        ouvrir(a, lancer(derniere(a, v)));
    }

    /** La version choisie parmi celles installées. */
    public static String choisie(Context c, List<String> codes) {
        String code = c.getSharedPreferences(PREFS, 0).getString("derniere", null);
        return code != null && codes.contains(code) ? code : (codes.isEmpty() ? null : codes.get(0));
    }

    public static void choisir(Context c, String code) {
        c.getSharedPreferences(PREFS, 0).edit().putString("derniere", code).apply();
    }

    // ---- Lancement direct ----

    /** Réglage « Lancer WoW directement à l'ouverture » (activé d'office). */
    public static boolean direct(Context c) { return c.getSharedPreferences(PREFS, 0).getBoolean("lancementDirect", true); }
    public static void direct(Context c, boolean oui) { c.getSharedPreferences(PREFS, 0).edit().putBoolean("lancementDirect", oui).apply(); }

    /**
     * Appelé à l'ouverture à froid (froid = true) et à chaque nouvelle intention reçue par l'accueil (froid = false).
     * @return true si Azeroth Pocket s'en est occupé.
     */
    public static boolean auDemarrage(Activity a, boolean froid) {
        try {
            if (a.isFinishing() || a.isDestroyed()) return false;
            Intent i = a.getIntent();
            if (i == null) return false;
            String code = i.getStringExtra(RELANCER);
            if (code != null) {
                i.removeExtra(RELANCER);
                attendrePuisLancer(a, code);
                return true;
            }
            if (!froid || i.getBooleanExtra(RELANCE_DROIDDECK, false)) return false;
            if (i.getAction() != null && !Intent.ACTION_MAIN.equals(i.getAction())) return false;
            if (!direct(a) || sessionEnCours()) return false;
            Map<String, String> v = versions(a);
            if (v.isEmpty()) return false;          // pas encore installé : on reste dans le menu (installation)
            ouvrir(a, lancer(derniere(a, v)));
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "lancement direct", t);
            return false;
        }
    }

    // ---- Redémarrage ----

    /** Depuis le jeu : ferme toute la session (Proton, Battle.net, WoW) puis relance la même version. */
    public static void redemarrer(Activity jeu) {
        Context c = jeu.getApplicationContext();
        String code = derniere(c, versions(c));
        Toast.makeText(jeu, "Redémarrage de WoW…", Toast.LENGTH_LONG).show();
        try {
            SessionService.Companion.stop(c);
        } catch (Throwable t) {
            Log.e(TAG, "arrêt de session", t);
        }
        try {
            Intent accueil = new Intent(c, FrontEndActivity.class)
                    .putExtra(RELANCER, code == null ? "" : code)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            c.startActivity(accueil);
        } catch (Throwable t) {
            Log.e(TAG, "retour à l'accueil", t);
        }
    }

    /** Attend la vraie fin de la session (45 s maxi), puis relance WoW. */
    private static void attendrePuisLancer(Activity a, String code) {
        Handler h = new Handler(Looper.getMainLooper());
        long fin = System.currentTimeMillis() + 45_000;
        Runnable[] tic = new Runnable[1];
        tic[0] = () -> {
            if (a.isFinishing() || a.isDestroyed()) return;
            if (sessionEnCours() && System.currentTimeMillis() < fin) { h.postDelayed(tic[0], 400); return; }
            if (sessionEnCours()) {
                Toast.makeText(a, "La session ne s'est pas fermée : relance WoW à la main", Toast.LENGTH_LONG).show();
                return;
            }
            Map<String, String> v = versions(a);
            String choisi = code.isEmpty() || !v.containsKey(code) ? derniere(a, v) : code;
            if (choisi == null) return;
            // Laisser une seconde pour ranger la session finie.
            h.postDelayed(() -> { if (!a.isFinishing()) ouvrir(a, lancer(choisi)); }, 1200);
        };
        h.postDelayed(tic[0], 600);
    }

    // ---- Outils ----

    private static List<String> lancer(String code) { return new ArrayList<>(Arrays.asList("launch", code)); }

    /** La dernière version jouée si elle est encore installée, sinon la première. */
    private static String derniere(Context c, Map<String, String> v) {
        if (v.isEmpty()) return null;
        String code = c.getSharedPreferences(PREFS, 0).getString("derniere", null);
        return code != null && v.containsKey(code) ? code : v.keySet().iterator().next();
    }

    public static boolean sessionEnCours() {
        try {
            return SessionState.INSTANCE.getRunning();
        } catch (Throwable t) {
            return false;
        }
    }

    private static void ouvrir(Activity a, List<String> args) {
        if (args.size() == 2) a.getSharedPreferences(PREFS, 0).edit().putString("derniere", args.get(1)).apply();
        if (a instanceof FrontEndActivity) ((FrontEndActivity) a).ouvrirBattleNet(args);
        else Toast.makeText(a, "Battle.net n'a pas pu s'ouvrir", Toast.LENGTH_LONG).show();
    }
}
