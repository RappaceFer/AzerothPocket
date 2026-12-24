package com.droiddeck.launcher.wowtouch;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Azeroth Pocket : l'écran de lancement. Pendant que le système et Battle.net démarrent, on ne voit que lui ;
 * il s'efface tout seul quand World of Warcraft est lancé. « Voir Battle.net » le retire tout de suite
 * (connexion, mise à jour…), et il se retire aussi au bout de 3 minutes si WoW ne démarre pas.
 */
public final class Rideau extends FrameLayout {
    private static final String TAG = "AzerothPocket";
    private static final long PATIENCE_MS = 180_000, APRES_WOW_MS = 5_000;
    private static final Pattern WOW = Pattern.compile("(^|[\\\\/\\u0000 ])wow[a-z_-]*\\.exe", Pattern.CASE_INSENSITIVE);

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Portail portail;
    private final long debut = System.currentTimeMillis();
    private volatile boolean fini;
    private long wowVu;

    public Rideau(Activity a) {
        super(a);
        float dp = a.getResources().getDisplayMetrics().density;
        setBackgroundColor(0xFF05080F);
        setClickable(true);
        setFocusable(true);
        portail = new Portail(a);
        portail.dire("Le portail s'ouvre…");
        addView(portail, new LayoutParams(-1, -1));
        Button voir = new Button(a);
        voir.setText("Voir Battle.net");
        voir.setAllCaps(false);
        try { Parure.habiller(voir, dp); } catch (Throwable ignore) {}
        voir.setOnClickListener(v -> retirer());
        LayoutParams place = new LayoutParams(-2, Math.round(46 * dp), Gravity.BOTTOM | Gravity.END);
        place.setMargins(0, 0, Math.round(24 * dp), Math.round(20 * dp));
        addView(voir, place);
    }

    /** WoW tourne-t-il déjà ? (processus Wow.exe, WowClassic.exe… de l'appli) */
    public static boolean wowLance() {
        File[] dossiers = new File("/proc").listFiles();
        if (dossiers == null) return false;
        byte[] buf = new byte[16384];
        for (File d : dossiers) {
            String n = d.getName();
            if (n.isEmpty() || !Character.isDigit(n.charAt(0))) continue;
            // Wine donne au processus le nom du .exe (comm, 15 caractères au plus : « Wow.exe », « WowClassic.exe »).
            try (FileInputStream in = new FileInputStream(new File(d, "comm"))) {
                int lu = in.read(buf, 0, 64);
                if (lu > 0) {
                    String comm = new String(buf, 0, lu, StandardCharsets.UTF_8).trim().toLowerCase(java.util.Locale.ROOT);
                    if (comm.startsWith("wow") && !comm.startsWith("wowvoice")) return true;
                }
            } catch (Throwable ignore) {}
            try (FileInputStream in = new FileInputStream(new File(d, "cmdline"))) {
                int lu = 0, k;
                while (lu < buf.length && (k = in.read(buf, lu, buf.length - lu)) > 0) lu += k;
                if (lu <= 0) continue;
                String cmd = new String(buf, 0, lu, StandardCharsets.UTF_8);
                if (WOW.matcher(cmd).find()) return true;
            } catch (Throwable ignore) {}
        }
        return false;
    }

    /** Ferme le client CurseForge (catalogue d'addons) s'il tourne : il ne sert plus une fois dans le jeu. */
    public static int fermerCurseForge() {
        File[] dossiers = new File("/proc").listFiles();
        if (dossiers == null) return 0;
        int n = 0;
        byte[] buf = new byte[16384];
        for (File d : dossiers) {
            String nom = d.getName();
            if (nom.isEmpty() || !Character.isDigit(nom.charAt(0))) continue;
            try (FileInputStream in = new FileInputStream(new File(d, "cmdline"))) {
                int lu = in.read(buf);
                if (lu <= 0) continue;
                String cmd = new String(buf, 0, lu, StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
                if (!cmd.contains("curseforge")) continue;
                android.os.Process.killProcess(Integer.parseInt(nom));
                n++;
            } catch (Throwable ignore) {}
        }
        if (n > 0) Log.i(TAG, "CurseForge fermé (" + n + " processus) : WoW tourne");
        return n;
    }

    /** Met en pause le chat vocal de WoW (WowVoiceProxy.exe) : gelé, il ne prend plus de processeur. */
    public static int gelerVocal() {
        File[] dossiers = new File("/proc").listFiles();
        if (dossiers == null) return 0;
        int n = 0;
        byte[] buf = new byte[16384];
        for (File d : dossiers) {
            String nom = d.getName();
            if (nom.isEmpty() || !Character.isDigit(nom.charAt(0))) continue;
            String comm = "", cmd = "";
            try (FileInputStream in = new FileInputStream(new File(d, "comm"))) {
                int lu = in.read(buf, 0, 64);
                if (lu > 0) comm = new String(buf, 0, lu, StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
            } catch (Throwable ignore) {}
            if (!comm.contains("wowvoice")) try (FileInputStream in = new FileInputStream(new File(d, "cmdline"))) {
                int lu = 0, k;
                while (lu < buf.length && (k = in.read(buf, lu, buf.length - lu)) > 0) lu += k;
                if (lu > 0) cmd = new String(buf, 0, lu, StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
            } catch (Throwable ignore) {}
            if (!comm.contains("wowvoice") && !cmd.contains("wowvoiceproxy")) continue;
            String etat = "";
            try (FileInputStream in = new FileInputStream(new File(d, "stat"))) {
                int lu = in.read(buf, 0, 512);
                if (lu > 0) etat = new String(buf, 0, lu, StandardCharsets.UTF_8);
            } catch (Throwable ignore) {}
            int p = etat.lastIndexOf(')');
            if (p > 0 && p + 2 < etat.length() && etat.charAt(p + 2) == 'T') continue; // déjà en pause
            try { android.os.Process.sendSignal(Integer.parseInt(nom), 19); n++; } catch (Throwable ignore) {} // SIGSTOP
        }
        if (n > 0) Log.i(TAG, "chat vocal de WoW en pause (" + n + " processus)");
        return n;
    }

    /** Surveille la session : quand WoW tourne, CurseForge est fermé (toutes les 15 s, tant que l'activité vit). */
    public static void surveiller(Activity a) {
        Thread t = new Thread(() -> {
            while (!a.isFinishing() && !a.isDestroyed()) {
                try { if (wowLance()) { fermerCurseForge(); gelerVocal(); } } catch (Throwable ignore) {}
                try { Thread.sleep(15_000); } catch (InterruptedException e) { return; }
            }
        }, "azeroth-curseforge");
        t.setDaemon(true);
        t.start();
    }

    public void demarrer() {
        Thread t = new Thread(() -> {
            while (!fini) {
                boolean vu = false;
                try { vu = wowLance(); } catch (Throwable e) { Log.w(TAG, "rideau", e); }
                final boolean wow = vu;
                h.post(() -> tic(wow));
                try { Thread.sleep(1500); } catch (InterruptedException e) { return; }
            }
        }, "azeroth-rideau");
        t.setDaemon(true);
        t.start();
    }

    private void tic(boolean wow) {
        if (fini) return;
        long t = System.currentTimeMillis() - debut;
        if (wow && wowVu == 0) wowVu = System.currentTimeMillis();
        if (wowVu > 0) {
            portail.ouvrir();
            portail.dire("World of Warcraft se lance… Bon jeu !");
            if (System.currentTimeMillis() - wowVu > APRES_WOW_MS) retirer();
        } else if (t > PATIENCE_MS) {
            retirer();
        } else if (t > 60_000) {
            portail.dire("Battle.net prend du temps… Connexion ou mise à jour ? Touche « Voir Battle.net ».");
        } else if (t > 22_000) {
            portail.dire("Battle.net prépare World of Warcraft…");
        } else if (t > 8_000) {
            portail.dire("Battle.net se réveille…");
        }
    }

    public void retirer() {
        if (fini) return;
        fini = true;
        animate().alpha(0f).setDuration(450).withEndAction(() -> {
            if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
        }).start();
    }
}
