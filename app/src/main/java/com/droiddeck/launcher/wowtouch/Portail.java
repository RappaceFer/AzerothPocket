package com.droiddeck.launcher.wowtouch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import com.droiddeck.launcher.R;
import java.util.Random;

/**
 * Azeroth Pocket : le portail animé de l'écran de lancement. Un anneau de runes tourne lentement autour de l'emblème,
 * l'énergie court dans l'autre sens, un halo respire, des braises montent, un reflet passe sur le titre, et une barre
 * d'or avance. Derrière, une pluie de lettres « AZEROTH POCKET » tombe, avec un merci à DroidDeck. 30 images par seconde et de simples images déplacées : le processeur reste à Battle.net, qui démarre.
 */
final class Portail extends ViewGroup {
    private static final long PAS_MS = 33;

    private final ImageView fond, halo, anneau, energie, embleme;
    private final Pluie pluie;
    private final Braises braises;
    private final Titre titre;
    private final TextView etat, merci;
    private final Barre barre;
    private final long debut = SystemClock.uptimeMillis();
    private long depart;            // WoW est là : le portail s'ouvre
    private boolean tourne;
    private float avance;

    Portail(Context c) {
        super(c);
        fond = image(c, R.drawable.ap_fond);
        fond.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pluie = new Pluie(c);
        addView(pluie);
        halo = image(c, R.drawable.ap_halo);
        braises = new Braises(c);
        addView(braises);
        anneau = image(c, R.drawable.ap_anneau);
        energie = image(c, R.drawable.ap_energie);
        embleme = image(c, R.drawable.ap_embleme);
        titre = new Titre(c);
        addView(titre);
        etat = new TextView(c);
        etat.setTextColor(0xFFD9E3F5);
        etat.setTextSize(16);
        etat.setGravity(Gravity.CENTER);
        etat.setMaxLines(2);
        etat.setShadowLayer(8, 0, 2, 0xFF000000);
        addView(etat);
        merci = new TextView(c);
        merci.setText("Merci à DroidDeck  ·  Thank you DroidDeck");
        merci.setTextColor(0xFFF0C878);
        merci.setTextSize(12.5f);
        merci.setTypeface(Typeface.SERIF);
        merci.setGravity(Gravity.CENTER);
        merci.setSingleLine(true);
        merci.setIncludeFontPadding(false);
        merci.setShadowLayer(6, 0, 1, 0xFF000000);
        merci.setAlpha(0);
        addView(merci);
        barre = new Barre(c);
        addView(barre);
    }

    private ImageView image(Context c, int id) {
        ImageView v = new ImageView(c);
        v.setImageResource(id);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(v);
        return v;
    }

    void dire(String texte) {
        if (texte.contentEquals(etat.getText())) return;
        etat.setText(texte);
        // La place du texte prend toute la largeur : on le remet en page sur place (il n'est plus jamais coupé).
        if (getWidth() > 0) placer(getWidth(), getHeight());
    }

    /** WoW est lancé : la barre finit et l'emblème s'avance vers nous. */
    void ouvrir() { if (depart == 0) depart = SystemClock.uptimeMillis(); }

    private final Runnable pas = new Runnable() {
        @Override public void run() {
            if (!tourne) return;
            animer();
            postDelayed(this, PAS_MS);
        }
    };

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); tourne = true; removeCallbacks(pas); post(pas); }
    @Override protected void onDetachedFromWindow() { tourne = false; removeCallbacks(pas); super.onDetachedFromWindow(); }

    private static float doux(float x) { x = Math.max(0, Math.min(1, x)); return 1 - (1 - x) * (1 - x) * (1 - x); }

    private void animer() {
        long t = SystemClock.uptimeMillis();
        float s = (t - debut) / 1000f, entree = doux(s / 1.1f);
        float ouvre = depart == 0 ? 0 : Math.min(1, (t - depart) / 4000f);
        float vite = ouvre * ouvre * 260;
        anneau.setRotation(s * 5 - (1 - entree) * 120 + vite);
        energie.setRotation(-s * 26 - vite * 2);
        float souffle = (float) Math.sin(s * 1.3f), z = (.82f + .18f * entree) * (1 + .06f * ouvre);
        for (View v : new View[]{anneau, energie, embleme}) { v.setScaleX(z); v.setScaleY(z); v.setAlpha(entree); }
        embleme.setTranslationY(souffle * getHeight() * .0035f);
        halo.setAlpha(entree * Math.min(1, .72f + .2f * souffle + .3f * ouvre));
        float g = 1 + .05f * souffle + .3f * ouvre;
        halo.setScaleX(g); halo.setScaleY(g);
        float ti = doux((s - .35f) / .9f);
        titre.setAlpha(ti);
        titre.setTranslationY((1 - ti) * getHeight() * .03f);
        titre.reflet((s % 4.2f) / 1.3f);
        // Durée habituelle du démarrage : la barre ralentit en approchant du bout, et finit quand WoW est là.
        float but = depart == 0 ? .93f * (1 - (float) Math.exp(-s / 32)) : 1;
        avance += (but - avance) * (depart == 0 ? .2f : .05f);
        barre.montrer(avance, s, ti);
        etat.setAlpha(ti);
        merci.setAlpha(doux((s - 1.2f) / 1.5f));
        pluie.montrer(s, entree * (1 - ouvre));
        braises.montrer(s, entree);
    }

    @Override protected void onMeasure(int lw, int lh) {
        setMeasuredDimension(MeasureSpec.getSize(lw), MeasureSpec.getSize(lh));
    }
    @Override protected void onLayout(boolean change, int g, int h, int d, int b) { placer(d - g, b - h); }

    private void placer(int w, int h) {
        float cx = w / 2f, cy = h * .36f, d = Math.min(h * .48f, w * .44f);
        poser(fond, cx, h / 2f, w, h);
        pluie.centre(d);
        poser(pluie, cx, h / 2f, w, h);
        poser(braises, cx, h / 2f, w, h);
        poser(halo, cx, cy, d * 2.1f, d * 2.1f);
        poser(anneau, cx, cy, d * 1.3f, d * 1.3f);
        poser(energie, cx, cy, d * 1.16f, d * 1.16f);
        poser(embleme, cx, cy, d, d);
        poser(titre, cx, h * .715f, d * 1.22f, d * 1.22f * 360 / 1210);
        poser(etat, cx, h * .865f, w * .8f, h * .08f);
        poser(barre, cx, h * .925f, Math.min(w * .5f, d * 1.1f), h * .03f);
        poser(merci, cx, h * .969f, w * .6f, h * .055f);
    }
    private static void poser(View v, float cx, float cy, float w, float h) {
        int iw = Math.max(1, Math.round(w)), ih = Math.max(1, Math.round(h));
        v.measure(MeasureSpec.makeMeasureSpec(iw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ih, MeasureSpec.EXACTLY));
        int x = Math.round(cx - w / 2), y = Math.round(cy - h / 2);
        v.layout(x, y, x + iw, y + ih);
    }

    /**
     * La pluie de lettres : des colonnes « AZEROTH POCKET » en or et bleu, quelques « DROIDDECK THANK YOU » en bleu clair.
     * Elle s'efface autour de l'emblème, du titre et des textes. Redessinée 15 fois par seconde, seulement ici : elle
     * disparaît avec l'écran de lancement.
     */
    private static final class Pluie extends View {
        private static final String NOUS = "AZEROTH POCKET ", EUX = "DROIDDECK THANK YOU ";
        private static final int OR = 0xF6CF72, BLEU = 0x6FAAFF, CLAIR = 0x96EBFF, TETE = 0xFFF6D8;
        private static final int LIGNES = 39;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tete = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final char[] un = new char[1];
        private String[] mot = {};
        private int[] teinte, decale, longueur;
        private float[] vitesse, phase;
        private float[][] voile;      // ce que chaque case laisse voir (0 = caché derrière l'emblème)
        private float s, force, d = 1, pas = 1;
        private long derniere;

        Pluie(Context c) {
            super(c);
            for (Paint q : new Paint[]{p, tete}) { q.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); q.setTextAlign(Paint.Align.CENTER); }
        }
        void centre(float d) { if (this.d != d) { this.d = d; if (getWidth() > 0) semer(getWidth(), getHeight()); } }
        void montrer(float s, float force) {
            this.s = s; this.force = force;
            long t = SystemClock.uptimeMillis();
            if (t - derniere < 60) return;
            derniere = t;
            invalidate();
        }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { semer(w, h); }

        private void semer(int w, int h) {
            pas = Math.max(8, h / (float) LIGNES);
            p.setTextSize(pas * .82f);
            tete.setTextSize(pas * .82f);
            tete.setShadowLayer(pas * .45f, 0, 0, 0xFF000000 | TETE);
            int n = (int) Math.ceil(w / pas);
            Random a = new Random(77);
            teinte = new int[n]; decale = new int[n]; longueur = new int[n];
            vitesse = new float[n]; phase = new float[n]; voile = new float[n][LIGNES + 1];
            String[] m = new String[n];
            for (int i = 0; i < n; i++) {
                boolean eux = i % 7 == 3;
                m[i] = eux ? EUX : NOUS;
                teinte[i] = eux ? CLAIR : a.nextFloat() < .33f ? BLEU : OR;
                decale[i] = a.nextInt(15);
                longueur[i] = 12 + a.nextInt(14);
                vitesse[i] = 5 + a.nextFloat() * 8;
                phase[i] = a.nextFloat() * 60;
                for (int l = 0; l <= LIGNES; l++) {
                    float x = (i + .5f) * pas - w / 2f, y = (l + .5f) * pas;
                    float dx = x / (d * .95f), dy = (y - h * .47f) / (h * .5f);
                    float v = Math.min(1, Math.max(.05f, (dx * dx + dy * dy - .45f) * 1.5f));
                    voile[i][l] = Math.abs(x) < d * .62f && y > h * .6f ? v * .12f : v;
                }
            }
            mot = m;
        }

        @Override protected void onDraw(Canvas c) {
            if (force <= .01f) return;
            float bas = pas * .29f;
            for (int i = 0; i < mot.length; i++) {
                int cycle = LIGNES + longueur[i] + 11;
                float x = (i + .5f) * pas;
                for (int g = 0; g < 2; g++) {
                    int haut = (int) ((s * vitesse[i] + phase[i] + g * cycle * .5f) % cycle);
                    for (int k = 0; k < longueur[i]; k++) {
                        int l = haut - k;
                        if (l < 0 || l > LIGNES) continue;
                        float reste = 1 - k / (float) longueur[i], a = reste * (float) Math.sqrt(reste) * .85f * voile[i][l] * force;
                        if (a < .03f) continue;
                        un[0] = mot[i].charAt((l + decale[i]) % mot[i].length());
                        if (un[0] == ' ') continue;
                        Paint q = k == 0 ? tete : p;
                        q.setColor((k == 0 ? TETE : teinte[i]) | Math.min(255, Math.round((k == 0 ? 1.2f : 1) * a * 255)) << 24);
                        c.drawText(un, 0, 1, x, (l + .5f) * pas + bas, q);
                    }
                }
            }
        }
    }

    /** Des braises d'or et de magie bleue qui montent doucement. */
    static final class Braises extends View {
        private static final int N = 34;
        private final float[] x = new float[N], phase = new float[N], vit = new float[N], r = new float[N];
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float s, force;
        Braises(Context c) {
            super(c);
            Random a = new Random(11);
            for (int i = 0; i < N; i++) {
                x[i] = .5f + (a.nextFloat() - .5f) * (.35f + .6f * a.nextFloat());
                phase[i] = a.nextFloat(); vit[i] = .035f + .06f * a.nextFloat(); r[i] = .0012f + .0022f * a.nextFloat();
            }
        }
        void montrer(float s, float force) { this.s = s; this.force = force; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            for (int i = 0; i < N; i++) {
                float k = (phase[i] + s * vit[i]) % 1, a = force * (float) Math.sin(Math.PI * k);
                float px = w * x[i] + h * .025f * (float) Math.sin(s * .8f + i * 1.7f), py = h * (1.02f - k), ra = h * r[i];
                int couleur = i % 3 == 0 ? 0x6FB4FF : 0xFFC765;
                p.setColor(couleur | (Math.round(a * 46) << 24));
                c.drawCircle(px, py, ra * 3, p);
                p.setColor(couleur | (Math.round(a * 220) << 24));
                c.drawCircle(px, py, ra, p);
            }
        }
    }

    /** Le titre, avec un reflet qui passe sur les lettres. */
    private static final class Titre extends View {
        private final Bitmap image;
        private final BitmapShader lettres;
        private final Paint net = new Paint(Paint.FILTER_BITMAP_FLAG), eclat = new Paint(Paint.FILTER_BITMAP_FLAG);
        private float ou = 2;
        Titre(Context c) {
            super(c);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            image = BitmapFactory.decodeResource(c.getResources(), R.drawable.ap_titre, o);
            lettres = new BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }
        void reflet(float ou) {
            boolean avant = this.ou <= 1;
            this.ou = ou;
            if (ou <= 1 || avant) invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            float k = getWidth() / (float) image.getWidth();
            c.save();
            c.scale(k, k);
            c.drawBitmap(image, 0, 0, net);
            if (ou <= 1) {
                float w = image.getWidth(), x = -.2f * w + ou * 1.4f * w;
                LinearGradient bande = new LinearGradient(x - 90, 0, x + 90, 60,
                        new int[]{0x00FFFFFF, 0xB0FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
                eclat.setShader(new ComposeShader(lettres, bande, PorterDuff.Mode.SRC_IN));
                c.drawRect(0, 0, w, image.getHeight(), eclat);
            }
            c.restore();
        }
    }

    /** La barre d'or, avec une lueur qui la parcourt. */
    private static final class Barre extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Matrix m = new Matrix();
        private LinearGradient or;
        private float avance, s;
        Barre(Context c) { super(c); }
        void montrer(float avance, float s, float alpha) { this.avance = avance; this.s = s; setAlpha(alpha); invalidate(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            or = new LinearGradient(0, 0, w * .5f, 0, new int[]{0xFFC98A2E, 0xFFFFE9AE, 0xFFC98A2E}, null, Shader.TileMode.REPEAT);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), cy = getHeight() / 2f, e = Math.max(3, getHeight() * .16f), l = Math.max(e * 2, w * avance);
            p.setShader(null); p.setStyle(Paint.Style.FILL);
            p.setColor(0x66203A66);
            r.set(0, cy - e, w, cy + e); c.drawRoundRect(r, e, e, p);
            m.setTranslate((s * w * .22f) % (w * .5f), 0);
            or.setLocalMatrix(m);
            p.setColor(0xFFFFFFFF); p.setShader(or);
            r.set(0, cy - e, l, cy + e); c.drawRoundRect(r, e, e, p);
            p.setShader(null);
            p.setColor(0x4479B8FF); c.drawCircle(l - e, cy, e * 2.6f, p);
            p.setColor(0xFFEAF4FF); c.drawCircle(l - e, cy, e * 1.15f, p);
        }
    }
}
