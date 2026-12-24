package com.droiddeck.launcher.wowtouch;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Azeroth Pocket : mesure sans PC. Pendant 5 secondes, ce que chaque programme de l'appli (WoW, Wine, FEX…) et
 * chaque tâche de l'appli elle-même (affichage, commandes…) demande au processeur, plus la mémoire et les
 * températures. Une capture d'écran de cette fenêtre suffit pour savoir quoi alléger.
 */
public final class Mesure {
    private Mesure() {}

    private static final long DUREE_MS = 5000;
    private static final double TICKS = 100.0; // USER_HZ d'Android

    private static final class Prog { String nom; long rss, swap, cpu0, cpu1; int n; }

    private static String lire(File f, int max) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[max];
            int lu = 0, k;
            while (lu < max && (k = in.read(b, lu, max - lu)) > 0) lu += k;
            return lu <= 0 ? "" : new String(b, 0, lu, StandardCharsets.UTF_8);
        } catch (Throwable t) { return ""; }
    }

    private static long kb(String status, String cle) {
        for (String l : status.split("\n")) if (l.startsWith(cle)) {
            String v = l.substring(cle.length()).replaceAll("[^0-9]", "");
            try { return Long.parseLong(v); } catch (Throwable t) { return 0; }
        }
        return 0;
    }

    /** Temps processeur (utime + stime, en ticks) d'un fichier stat ; le nom entre parenthèses peut contenir des espaces. */
    private static long ticks(String stat) {
        int f = stat.lastIndexOf(')');
        if (f < 0) return 0;
        String[] c = stat.substring(f + 2).split(" ");
        try { return Long.parseLong(c[11]) + Long.parseLong(c[12]); } catch (Throwable t) { return 0; }
    }

    private static String commDe(String stat) {
        int a = stat.indexOf('('), b = stat.lastIndexOf(')');
        return a >= 0 && b > a ? stat.substring(a + 1, b) : "?";
    }

    /** Nom lisible d'un processus : le .exe Windows s'il y en a un, sinon le programme. */
    private static String nom(String cmd, String comm) {
        String[] parts = cmd.split("\u0000");
        for (String p : parts) {
            if (p.toLowerCase(Locale.ROOT).endsWith(".exe")) {
                int i = Math.max(p.lastIndexOf('\\'), p.lastIndexOf('/'));
                return p.substring(i + 1);
            }
        }
        String c = comm.trim();
        if (!c.isEmpty() && c.toLowerCase(Locale.ROOT).endsWith(".exe")) return c;
        String p = parts.length > 0 && !parts[0].isEmpty() ? parts[0] : c;
        int i = p.lastIndexOf('/');
        return i >= 0 ? p.substring(i + 1) : p;
    }

    private static Map<String, Prog> programmes(Map<String, Prog> avant) {
        Map<String, Prog> progs = new LinkedHashMap<>();
        File[] dossiers = new File("/proc").listFiles();
        if (dossiers != null) for (File d : dossiers) {
            String n = d.getName();
            if (n.isEmpty() || !Character.isDigit(n.charAt(0))) continue;
            String status = lire(new File(d, "status"), 4096);
            if (status.isEmpty()) continue;
            String nom = nom(lire(new File(d, "cmdline"), 16384), lire(new File(d, "comm"), 64));
            Prog p = progs.get(nom);
            if (p == null) { p = new Prog(); p.nom = nom; progs.put(nom, p); }
            p.rss += kb(status, "VmRSS:");
            p.swap += kb(status, "VmSwap:");
            p.cpu1 += ticks(lire(new File(d, "stat"), 1024));
            p.n++;
        }
        return progs;
    }

    private static Map<String, Long> taches() {
        Map<String, Long> out = new HashMap<>();
        File[] t = new File("/proc/self/task").listFiles();
        if (t != null) for (File d : t) {
            String stat = lire(new File(d, "stat"), 1024);
            if (stat.isEmpty()) continue;
            String c = commDe(stat);
            Long v = out.get(c);
            out.put(c, (v == null ? 0 : v) + ticks(stat));
        }
        return out;
    }

    public static String rapport() {
        Map<String, Prog> p0 = programmes(null);
        Map<String, Long> t0 = taches();
        try { Thread.sleep(DUREE_MS); } catch (InterruptedException ignore) {}
        Map<String, Prog> p1 = programmes(null);
        Map<String, Long> t1 = taches();
        double secondes = DUREE_MS / 1000.0;
        for (Prog p : p1.values()) { Prog a = p0.get(p.nom); p.cpu0 = a == null ? p.cpu1 : a.cpu1; }

        StringBuilder s = new StringBuilder();
        String mem = lire(new File("/proc/meminfo"), 4096);
        long total = kb(mem, "MemTotal:"), dispo = kb(mem, "MemAvailable:"), swT = kb(mem, "SwapTotal:"), swL = kb(mem, "SwapFree:");
        s.append(String.format(Locale.FRANCE, "RAM %.1f / %.1f Go · échange %.1f / %.1f Go\n",
                (total - dispo) / 1048576.0, total / 1048576.0, (swT - swL) / 1048576.0, swT / 1048576.0));
        s.append(temperatures()).append("\n");

        List<Prog> cpu = new ArrayList<>(p1.values());
        cpu.sort((a, b) -> Long.compare(b.cpu1 - b.cpu0, a.cpu1 - a.cpu0));
        double totalCpu = 0;
        for (Prog p : cpu) totalCpu += (p.cpu1 - p.cpu0) / TICKS / secondes * 100;
        s.append(String.format(Locale.FRANCE, "\nPROCESSEUR (5 s, 100 %% = 1 cœur) — total %.0f %%\n", totalCpu));
        int k = 0;
        for (Prog p : cpu) {
            double pc = (p.cpu1 - p.cpu0) / TICKS / secondes * 100;
            if (k++ >= 14 || pc < 1) break;
            s.append(String.format(Locale.FRANCE, "%5.0f %%  %s (%d)\n", pc, p.nom, p.n));
        }

        List<Map.Entry<String, Long>> tl = new ArrayList<>();
        for (Map.Entry<String, Long> e : t1.entrySet()) {
            Long a = t0.get(e.getKey());
            tl.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), e.getValue() - (a == null ? 0 : a)));
        }
        tl.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        s.append("\nDANS L'APPLI (tâches Android)\n");
        k = 0;
        for (Map.Entry<String, Long> e : tl) {
            double pc = e.getValue() / TICKS / secondes * 100;
            if (k++ >= 12 || pc < 0.5) break;
            s.append(String.format(Locale.FRANCE, "%5.1f %%  %s\n", pc, e.getKey()));
        }

        List<Prog> ram = new ArrayList<>(p1.values());
        ram.sort((a, b) -> Long.compare(b.rss + b.swap, a.rss + a.swap));
        s.append("\nMÉMOIRE — RAM / échange\n");
        k = 0;
        for (Prog p : ram) {
            if (k++ >= 12 || p.rss + p.swap < 8192) break;
            s.append(String.format(Locale.FRANCE, "%s — %d / %d Mo\n", p.nom, p.rss / 1024, p.swap / 1024));
        }
        return s.toString();
    }

    private static String temperatures() {
        StringBuilder s = new StringBuilder("Températures :");
        File[] zones = new File("/sys/class/thermal").listFiles();
        float cpu = -1, gpu = -1, bat = -1;
        if (zones != null) for (File z : zones) {
            if (!z.getName().startsWith("thermal_zone")) continue;
            String type = lire(new File(z, "type"), 64).trim().toLowerCase(Locale.ROOT);
            float v;
            try { v = Long.parseLong(lire(new File(z, "temp"), 32).trim()) / 1000f; } catch (Throwable e) { continue; }
            if (v <= 0 || v > 150) continue;
            if (type.startsWith("cpu") && v > cpu) cpu = v;
            else if (type.contains("gpu") && v > gpu) gpu = v;
            else if (type.contains("batt") && bat < 0) bat = v;
        }
        if (cpu > 0) s.append(String.format(Locale.FRANCE, " processeur %.0f °C", cpu));
        if (gpu > 0) s.append(String.format(Locale.FRANCE, " · graphique %.0f °C", gpu));
        if (bat > 0) s.append(String.format(Locale.FRANCE, " · batterie %.0f °C", bat));
        return s.toString();
    }

    public static void montrer(Activity a) {
        Toast.makeText(a, "Mesure en cours (5 secondes)… continue de jouer normalement", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            String r = rapport();
            a.runOnUiThread(() -> {
                if (a.isFinishing()) return;
                float dp = a.getResources().getDisplayMetrics().density;
                TextView t = new TextView(a);
                t.setText(r);
                t.setTextSize(12);
                t.setTypeface(android.graphics.Typeface.MONOSPACE);
                t.setTextColor(Parure.CREME);
                t.setTextIsSelectable(true);
                int p = Math.round(16 * dp);
                t.setPadding(p, p / 2, p, p / 2);
                ScrollView sv = new ScrollView(a);
                sv.addView(t);
                AlertDialog f = new AlertDialog.Builder(a).setTitle("Mesure (processeur et mémoire)").setView(sv)
                        .setPositiveButton("Fermer", null).setNeutralButton("Refaire", (d, w) -> montrer(a)).create();
                f.show();
                try { Parure.habiller(f, dp); } catch (Throwable ignore) {}
            });
        }, "azeroth-mesure").start();
    }
}
