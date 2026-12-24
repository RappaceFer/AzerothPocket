package com.droiddeck.launcher.wowtouch;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import com.droiddeck.launcher.frontend.SteamFeatured;
import com.droiddeck.launcher.runtime.BattleNet;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Azeroth Pocket : l'accueil.
 * - Le mur incliné montre tes captures d'écran WoW (dossier Screenshots) mêlées aux images des dernières actus.
 * - Les actus WoW (Wowhead et Icy Veins, chargées à l'ouverture, rien dans l'APK) sont listées dans la fenêtre
 *   « Options » derrière le bouton Jouer (onglet « Actus WoW »).
 */
public final class Mur {
    private Mur() {}

    private static final String TAG = "AzerothPocket";
    private static final String PREFS = "azeroth_pocket";
    private static final String[][] FLUX = {
            {"Wowhead", "https://www.wowhead.com/fr/news/rss/all"},
            {"Icy Veins", "https://wp-prod.icy-veins.com/custom-rss/?category=wow"},
    };
    private static final long FRAIS_MS = 60 * 60 * 1000L;
    private static final int MAX_CAPTURES = 24, PAR_SOURCE = 15, MAX_ACTUS = 30;

    private static volatile boolean enCours;

    /** Appelé par l'accueil à chaque ouverture. */
    public static void charger(Context c) {
        Context app = c.getApplicationContext();
        if (enCours) return;
        enCours = true;
        Thread t = new Thread(() -> {
            try {
                List<File> captures = captures(app);
                List<SteamFeatured.Actu> actus = actus(app, false);
                publier(captures, actus);
                if (actusPerimees(app) || actus.isEmpty()) {
                    List<SteamFeatured.Actu> neuves = actus(app, true);
                    if (!neuves.isEmpty()) publier(captures, neuves);
                }
            } catch (Throwable e) {
                Log.w(TAG, "accueil", e);
            } finally {
                enCours = false;
            }
        }, "azeroth-mur");
        t.setDaemon(true);
        t.start();
    }

    // ---- Les captures d'écran WoW ----

    /** Les captures (jpg/png) de chaque WoW installé, les plus récentes d'abord. */
    static List<File> captures(Context c) {
        List<File> out = new ArrayList<>();
        try {
            for (BattleNet.Game j : BattleNet.INSTANCE.games(c)) {
                File d = j.getFolder();
                if (d == null || !d.isDirectory()) continue;
                List<File> dossiers = new ArrayList<>();
                dossiers.add(new File(d, "Screenshots"));
                File[] saveurs = d.listFiles(f -> f.isDirectory() && f.getName().startsWith("_") && f.getName().endsWith("_"));
                if (saveurs != null) for (File s : saveurs) dossiers.add(new File(s, "Screenshots"));
                for (File dossier : dossiers) {
                    File[] images = dossier.listFiles(f -> {
                        String n = f.getName().toLowerCase(Locale.ROOT);
                        return f.isFile() && f.length() > 0 && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png"));
                    });
                    if (images != null) out.addAll(Arrays.asList(images));
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "captures introuvables", t);
        }
        out.sort((x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        return out.size() > MAX_CAPTURES ? new ArrayList<>(out.subList(0, MAX_CAPTURES)) : out;
    }

    // ---- Les actus WoW ----

    private static boolean actusPerimees(Context c) {
        return System.currentTimeMillis() - c.getSharedPreferences(PREFS, 0).getLong("actusV2Quand", 0) > FRAIS_MS;
    }

    /** Les actus en cache ; avec recharger = true, les flux sont relus (et le cache remplacé si ça marche). */
    static List<SteamFeatured.Actu> actus(Context c, boolean recharger) {
        SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        if (recharger) {
            List<SteamFeatured.Actu> neuves = new ArrayList<>();
            for (String[] f : FLUX) {
                try {
                    neuves.addAll(lireFlux(f[0], telecharger(f[1], 4_000_000)));
                } catch (Throwable t) {
                    Log.w(TAG, "flux " + f[0] + " illisible", t);
                }
            }
            if (!neuves.isEmpty()) {
                neuves.sort((x, y) -> Long.compare(y.getQuand(), x.getQuand()));
                if (neuves.size() > MAX_ACTUS) neuves = new ArrayList<>(neuves.subList(0, MAX_ACTUS));
                try {
                    JSONArray json = new JSONArray();
                    for (SteamFeatured.Actu x : neuves)
                        json.put(new JSONObject().put("t", x.getTitre()).put("l", x.getLien()).put("i", x.getImage())
                                .put("s", x.getSource()).put("d", x.getQuand()));
                    p.edit().putString("actusV2", json.toString()).putLong("actusV2Quand", System.currentTimeMillis()).apply();
                } catch (Throwable ignore) {}
                return neuves;
            }
        }
        List<SteamFeatured.Actu> out = new ArrayList<>();
        try {
            JSONArray json = new JSONArray(p.getString("actusV2", "[]"));
            for (int i = 0; i < json.length(); i++) {
                JSONObject o = json.getJSONObject(i);
                out.add(new SteamFeatured.Actu(o.optString("t"), o.optString("l"), o.optString("i"), o.optString("s"), o.optLong("d")));
            }
        } catch (Throwable ignore) {}
        return out;
    }

    private static final Pattern ITEM = Pattern.compile("<item>(.*?)</item>", Pattern.DOTALL);
    private static final Pattern TITRE = Pattern.compile("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", Pattern.DOTALL);
    private static final Pattern LIEN = Pattern.compile("<link>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</link>", Pattern.DOTALL);
    private static final Pattern DATE = Pattern.compile("<pubDate>(.*?)</pubDate>", Pattern.DOTALL);
    /** Icy Veins : l'image de l'article ; Wowhead : media:content. */
    private static final Pattern IMAGE_ICY = Pattern.compile("<featured-image>(?:<!\\[CDATA\\[)?\\s*(https?://[^<\\]\\s]+)");
    private static final Pattern IMAGE = Pattern.compile("<media:content[^>]*url=\"(https?://[^\"]+)\"|(?:url|src)=\"(https?://[^\"]+\\.(?:jpg|jpeg|png|webp)[^\"]*)\"");

    static List<SteamFeatured.Actu> lireFlux(String source, String xml) {
        List<SteamFeatured.Actu> out = new ArrayList<>();
        if (xml == null) return out;
        SimpleDateFormat rfc = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US);
        Matcher m = ITEM.matcher(xml);
        while (m.find() && out.size() < PAR_SOURCE) {
            String bloc = m.group(1);
            Matcher t = TITRE.matcher(bloc), l = LIEN.matcher(bloc), d = DATE.matcher(bloc);
            if (!t.find()) continue;
            String titre = android.text.Html.fromHtml(t.group(1).trim(), 0).toString().trim();
            String image = "";
            Matcher ic = IMAGE_ICY.matcher(bloc);
            if (ic.find()) image = ic.group(1);
            else {
                Matcher i = IMAGE.matcher(bloc);
                if (i.find()) image = i.group(1) != null ? i.group(1) : i.group(2);
            }
            long quand = 0;
            if (d.find()) try { quand = rfc.parse(d.group(1).trim()).getTime(); } catch (Throwable ignore) {}
            out.add(new SteamFeatured.Actu(titre, l.find() ? l.group(1).trim() : "", image.replace("&amp;", "&"), source, quand));
        }
        return out;
    }

    private static byte[] octets(String adresse, int maxi) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(adresse).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(12000);
        h.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AzerothPocket");
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > maxi) break;
            }
            return out.toByteArray();
        } finally {
            h.disconnect();
        }
    }

    private static String telecharger(String adresse, int maxi) throws Exception {
        return new String(octets(adresse, maxi), "UTF-8");
    }

    // ---- Le mur et la liste ----

    /** Captures et images d'actus en alternance (identifiants négatifs : rien à voir avec une bibliothèque). */
    private static List<SteamFeatured.Game> mur(List<File> captures, List<SteamFeatured.Actu> actus) {
        List<SteamFeatured.Game> out = new ArrayList<>();
        int ic = 0, ia = 0, id = -1;
        while (ic < captures.size() || ia < actus.size()) {
            if (ic < captures.size()) {
                File f = captures.get(ic++);
                out.add(new SteamFeatured.Game(id--, f.getName(), Uri.fromFile(f).toString()));
            }
            while (ia < actus.size()) {
                SteamFeatured.Actu x = actus.get(ia++);
                if (TextUtils.isEmpty(x.getImage())) continue;
                out.add(new SteamFeatured.Game(id--, x.getTitre(), x.getImage()));
                break;
            }
        }
        return out;
    }

    /** Donne le mur et les actus à l'accueil (état Compose : il se redessine tout seul). */
    private static void publier(List<File> captures, List<SteamFeatured.Actu> actus) {
        List<SteamFeatured.Game> liste = mur(captures, actus);
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                SteamFeatured.INSTANCE.setGames(liste);
                SteamFeatured.INSTANCE.setActus(actus);
            } catch (Throwable t) {
                Log.w(TAG, "accueil non mis à jour", t);
            }
        });
    }
}
