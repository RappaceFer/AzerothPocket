package com.droiddeck.launcher.wowtouch;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Colle le presse-papiers du téléphone dans WoW, quelle que soit sa taille (guides RestedXP de
 * plus d'un million de caractères compris).
 *
 * DroidDeck passe le texte Android au presse-papiers du jeu par un petit fichier que lit son assistant
 * dans la session (files/session/android-clipboard), mais refuse tout ce qui dépasse 64 Ko. Taper le
 * texte touche par touche fait planter le jeu au-delà de quelques milliers de caractères.
 * Ici : le texte est découpé en morceaux de moins de 60 Ko, chacun posé dans ce fichier puis collé
 * avec Ctrl+V, à la suite, dans le champ ouvert du jeu.
 */
final class Coller {
    private static final int MORCEAU = 60_000;     // octets, sous la limite de 64 Ko de DroidDeck
    private static final long POSE_MS = 450;        // le temps que l'assistant reprenne le fichier
    private static final long COLLE_MS = 700;       // le temps que WoW avale le morceau
    private static boolean enCours;

    private Coller() {}

    /** Ouvre le sélecteur de fichiers ; le texte choisi est collé dans le champ ouvert de WoW au retour. */
    @SuppressWarnings("unchecked")
    static void depuisFichier(Activity a, MoonlightTouchBridge pont) {
        if (!(a instanceof androidx.activity.ComponentActivity) || pont == null) return;
        if (enCours) { Toast.makeText(a, "Collage déjà en cours…", Toast.LENGTH_SHORT).show(); return; }
        androidx.activity.result.ActivityResultRegistry reg = ((androidx.activity.ComponentActivity) a).getActivityResultRegistry();
        final androidx.activity.result.ActivityResultLauncher<String[]>[] l = new androidx.activity.result.ActivityResultLauncher[1];
        l[0] = reg.register("azeroth-coller-fichier", new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), uri -> {
            l[0].unregister();
            if (uri == null) return;
            Handler h = new Handler(Looper.getMainLooper());
            new Thread(() -> {
                String texte = null;
                try (java.io.InputStream in = a.getContentResolver().openInputStream(uri)) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] b = new byte[65536]; int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    texte = new String(out.toByteArray(), StandardCharsets.UTF_8);
                    if (!texte.isEmpty() && texte.charAt(0) == '\uFEFF') texte = texte.substring(1);
                    texte = texte.trim();
                } catch (Throwable t) { Log.w("AzerothPocket", "fichier illisible", t); }
                final String fin = texte;
                // Le temps que la session reprenne (le jeu et son presse-papiers) après le sélecteur.
                h.postDelayed(() -> {
                    if (fin == null || fin.isEmpty()) { Toast.makeText(a, "Fichier vide ou illisible", Toast.LENGTH_SHORT).show(); return; }
                    coller(a, pont, fin);
                }, 2500);
            }, "azeroth-fichier").start();
        });
        l[0].launch(new String[]{"text/*", "application/octet-stream", "*/*"});
    }

    static void coller(Activity a, MoonlightTouchBridge pont, String texte) {
        if (texte == null || texte.isEmpty() || pont == null) return;
        if (enCours) { Toast.makeText(a, "Collage déjà en cours…", Toast.LENGTH_SHORT).show(); return; }
        List<String> morceaux = decouper(texte);
        File fichier = new File(a.getFilesDir(), "session/android-clipboard");
        enCours = true;
        if (morceaux.size() > 1)
            Toast.makeText(a, "Collage de " + texte.length() + " caractères en " + morceaux.size()
                    + " morceaux… ne touche à rien", Toast.LENGTH_LONG).show();
        etape(a, pont, new Handler(Looper.getMainLooper()), fichier, morceaux, 0);
    }

    private static void etape(Activity a, MoonlightTouchBridge pont, Handler h, File fichier, List<String> morceaux, int i) {
        if (i >= morceaux.size() || a.isFinishing()) {
            enCours = false;
            if (morceaux.size() > 1 && !a.isFinishing()) Toast.makeText(a, "Collage terminé ✔", Toast.LENGTH_SHORT).show();
            return;
        }
        String m = morceaux.get(i);
        new Thread(() -> {
            boolean ok = poser(fichier, m);
            h.postDelayed(() -> {
                if (!ok) { enCours = false; Toast.makeText(a, "Collage impossible", Toast.LENGTH_SHORT).show(); return; }
                pont.injectKeyPress(TouchKey.KEY_CTRL_L);
                pont.injectKeyPress(TouchKey.KEY_V);
                pont.injectKeyRelease(TouchKey.KEY_V);
                pont.injectKeyRelease(TouchKey.KEY_CTRL_L);
                h.postDelayed(() -> etape(a, pont, h, fichier, morceaux, i + 1), COLLE_MS);
            }, POSE_MS);
        }, "azeroth-coller").start();
    }

    /** Comme DroidDeck : écrit à côté puis renomme, pour que l'assistant voie un fichier complet. */
    private static boolean poser(File fichier, String texte) {
        File attente = new File(fichier.getParentFile(), "android-clipboard.pending");
        try {
            fichier.getParentFile().mkdirs();
            java.nio.file.Files.write(attente.toPath(), texte.getBytes(StandardCharsets.UTF_8));
            android.system.Os.rename(attente.getPath(), fichier.getPath());
            return true;
        } catch (Throwable t) {
            Log.w("AzerothPocket", "presse-papiers non posé", t);
            attente.delete();
            return false;
        }
    }

    /** Morceaux de moins de 60 Ko en UTF-8, sans couper un caractère en deux. */
    static List<String> decouper(String t) {
        List<String> out = new ArrayList<>();
        int debut = 0, octets = 0;
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i), n = Character.charCount(cp);
            int taille = cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4;
            if (octets + taille > MORCEAU) { out.add(t.substring(debut, i)); debut = i; octets = 0; }
            octets += taille;
            i += n;
        }
        if (debut < t.length()) out.add(t.substring(debut));
        return out;
    }
}
