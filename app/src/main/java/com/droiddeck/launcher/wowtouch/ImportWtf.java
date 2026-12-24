package com.droiddeck.launcher.wowtouch;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Enumeration;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Azeroth Pocket : un zip d'addons peut aussi porter les réglages d'addons du compte, dans un dossier
 * « WTF/SavedVariables/ » (par exemple RXPGuides.lua : les guides RestedXP importés sur le PC).
 * Chaque fichier est posé dans WTF/Account/<compte>/SavedVariables de cette version de WoW ; l'ancien est gardé
 * à côté (nom.lua.avant-import-AAAAMMJJ-HHMM). Les réglages de chaque personnage ne sont pas touchés.
 */
public final class ImportWtf {
    private static final String DOSSIER = "WTF/SavedVariables/";
    private static final long MAXI = 64L * 1024 * 1024;

    private ImportWtf() {}

    /** Le nombre de fichiers posés (un par compte trouvé et par fichier du zip). */
    public static int copier(File zip, File addOns) {
        File saveur = addOns == null || addOns.getParentFile() == null ? null : addOns.getParentFile().getParentFile();
        if (saveur == null || zip == null || !zip.isFile()) return 0;
        File[] comptes = new File(saveur, "WTF/Account").listFiles(File::isDirectory);
        if (comptes == null || comptes.length == 0) return 0;
        String quand = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(new Date());
        int n = 0;
        try (ZipFile z = new ZipFile(zip)) {
            Enumeration<? extends ZipEntry> liste = z.entries();
            while (liste.hasMoreElements()) {
                ZipEntry e = liste.nextElement();
                String nom = e.getName().replace('\\', '/');
                int i = nom.indexOf(DOSSIER);
                if (e.isDirectory() || i < 0) continue;
                String fichier = nom.substring(i + DOSSIER.length());
                if (fichier.isEmpty() || fichier.contains("/") || fichier.startsWith(".")
                        || !fichier.toLowerCase(Locale.ROOT).endsWith(".lua")) continue;
                byte[] data = lire(z, e);
                if (data == null) continue;
                for (File compte : comptes) {
                    File dir = new File(compte, "SavedVariables");
                    if (!dir.isDirectory() && !dir.mkdirs()) continue;
                    File cible = new File(dir, fichier);
                    if (cible.isFile()) cible.renameTo(new File(dir, fichier + ".avant-import-" + quand));
                    try (FileOutputStream out = new FileOutputStream(cible)) {
                        out.write(data);
                        n++;
                    }
                }
            }
        } catch (Throwable t) {
            Log.w("AzerothPocket", "réglages d'addons non importés", t);
        }
        return n;
    }

    private static byte[] lire(ZipFile z, ZipEntry e) throws java.io.IOException {
        try (InputStream in = z.getInputStream(e)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            long total = 0;
            int k;
            while ((k = in.read(b)) > 0) {
                total += k;
                if (total > MAXI) return null;
                out.write(b, 0, k);
            }
            return out.toByteArray();
        }
    }
}
