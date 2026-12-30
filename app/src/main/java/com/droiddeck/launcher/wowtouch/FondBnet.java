package com.droiddeck.launcher.wowtouch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;
import com.droiddeck.launcher.R;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Azeroth Pocket : le fond d'écran de Battle.net, écrit à la taille exacte de l'écran de la session. Wine centre un
 * fond sans l'agrandir : à la bonne taille, il remplit tout. droiddeck-battlenet le copie ensuite chez Windows.
 */
public final class FondBnet {
    private static final int VERSION = 3; // à changer avec l'image
    private FondBnet() {}

    public static void ecrire(Context c, File racine, int w, int h) {
        if (w < 64 || h < 64 || w > 7680 || h > 4320) return;
        File dossier = new File(racine, "usr/local/share/droiddeck");
        File cible = new File(dossier, "azeroth-fond-" + w + "x" + h + "-" + VERSION + ".bmp");
        if (cible.isFile() && cible.length() > 54) return;
        try {
            dossier.mkdirs();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap art = BitmapFactory.decodeResource(c.getResources(), w > h * 1.85f ? R.drawable.ap_bnet_large : R.drawable.ap_bnet, o); // écran allongé : scène plus large
            int aw = art.getWidth(), ah = art.getHeight();
            float k = Math.max(w / (float) aw, h / (float) ah);
            int sw = Math.min(aw, Math.round(w / k)), sh = Math.min(ah, Math.round(h / k));
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            new Canvas(b).drawBitmap(art, new Rect((aw - sw) / 2, (ah - sh) / 2, (aw + sw) / 2, (ah + sh) / 2),
                    new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
            art.recycle();
            int pas = (w * 3 + 3) & ~3;
            ByteBuffer t = ByteBuffer.allocate(54).order(ByteOrder.LITTLE_ENDIAN);
            t.put((byte) 'B').put((byte) 'M').putInt(54 + pas * h).putInt(0).putInt(54);
            t.putInt(40).putInt(w).putInt(h).putShort((short) 1).putShort((short) 24).putInt(0).putInt(pas * h)
                    .putInt(2835).putInt(2835).putInt(0).putInt(0);
            File attente = new File(dossier, cible.getName() + ".tmp");
            int[] px = new int[w];
            byte[] ligne = new byte[pas];
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(attente), 1 << 16)) {
                out.write(t.array());
                for (int y = h - 1; y >= 0; y--) {
                    b.getPixels(px, 0, w, 0, y, w, 1);
                    for (int x = 0, i = 0; x < w; x++) {
                        ligne[i++] = (byte) px[x]; ligne[i++] = (byte) (px[x] >> 8); ligne[i++] = (byte) (px[x] >> 16);
                    }
                    out.write(ligne);
                }
            }
            b.recycle();
            if (!attente.renameTo(cible)) attente.delete();
            // Les fonds des versions d'avant, à la même taille, ne servent plus.
            for (int v = 1; v < VERSION; v++) new File(dossier, "azeroth-fond-" + w + "x" + h + "-" + v + ".bmp").delete();
        } catch (Throwable e) {
            Log.w("AzerothPocket", "fond de Battle.net", e);
        }
    }
}
