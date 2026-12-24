package com.droiddeck.launcher.wowtouch;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import java.util.EnumMap;
import java.util.EnumSet;

/**
 * Azeroth Pocket : même rôle et mêmes méthodes que le pont Moonlight de StreamTouch, mais les touches, clics et
 * mouvements vont directement au WoW qui tourne dans le téléphone (via {@link HoteJeu}).
 * Appels sur le fil d'Android ; un appui court dure au moins 25 ms ; l'ordre des événements est conservé.
 */
public final class MoonlightTouchBridge {
    public enum Button { BUTTON_LEFT, BUTTON_RIGHT, BUTTON_SCROLL_UP, BUTTON_SCROLL_DOWN }
    public static final class EcranJeu {
        public final int width, height;
        EcranJeu(int w, int h) { width = Math.max(1, Math.min(32000, w)); height = Math.max(1, Math.min(32000, h)); }
    }
    public final EcranJeu ecranJeu;
    private final HoteJeu hote;
    private final View streamView;
    private final Handler boucle = new Handler(Looper.getMainLooper());
    private final EnumMap<TouchKey, Long> requestedKeys = new EnumMap<>(TouchKey.class);
    private final EnumMap<Button, Long> requestedButtons = new EnumMap<>(Button.class);
    private final EnumSet<TouchKey> sentKeys = EnumSet.noneOf(TouchKey.class);
    private final EnumSet<Button> sentButtons = EnumSet.noneOf(Button.class);
    private boolean active;
    private long nextAt;
    private static final long MIN_TAP_MS = 25;
    private static final int BTN_LEFT = 0x110, BTN_RIGHT = 0x111;

    public MoonlightTouchBridge(HoteJeu hote, View streamView, int width, int height) {
        this.hote = hote; this.streamView = streamView;
        ecranJeu = new EcranJeu(width, height);
    }
    public void activate() { active = true; nextAt = SystemClock.uptimeMillis(); }
    private long enqueue(Runnable event, long notBefore) {
        if (!active) return 0;
        long at = Math.max(Math.max(SystemClock.uptimeMillis(), nextAt), notBefore);
        nextAt = at;
        boucle.postAtTime(() -> { if (active) event.run(); }, at);
        return at;
    }

    /** Touche Windows (code virtuel) -> touche Linux (evdev), à la même place sur le clavier. */
    static int evdev(TouchKey k) {
        switch (k) {
            case KEY_W: return 17; case KEY_S: return 31; case KEY_A: return 30; case KEY_D: return 32;
            case KEY_SPACE: return 57; case KEY_TAB: return 15; case KEY_F: return 33; case KEY_B: return 48;
            case KEY_M: return 50; case KEY_N: return 49; case KEY_R: return 19; case KEY_G: return 34;
            case KEY_X: return 45; case KEY_ESC: return 1; case KEY_ENTER: return 28;
            case KEY_SHIFT_L: return 42; case KEY_CTRL_L: return 29; case KEY_ALT_L: return 56;
            case KEY_F1: return 59; case KEY_F2: return 60; case KEY_F3: return 61; case KEY_F4: return 62;
            case KEY_F5: return 63; case KEY_F6: return 64; case KEY_F7: return 65; case KEY_F8: return 66;
            case KEY_F9: return 67; case KEY_F10: return 68; case KEY_F11: return 87; case KEY_F12: return 88;
            case KEY_0: return 11; case KEY_1: return 2; case KEY_2: return 3; case KEY_3: return 4; case KEY_4: return 5;
            case KEY_5: return 6; case KEY_6: return 7; case KEY_7: return 8; case KEY_8: return 9; case KEY_9: return 10;
            case KEY_C: return 46; case KEY_E: return 18; case KEY_H: return 35; case KEY_I: return 23; case KEY_J: return 36;
            case KEY_K: return 37; case KEY_L: return 38; case KEY_O: return 24; case KEY_P: return 25; case KEY_Q: return 16;
            case KEY_T: return 20; case KEY_U: return 22; case KEY_V: return 47; case KEY_Y: return 21; case KEY_Z: return 44;
            case KEY_BACK: return 14; case KEY_CAPS: return 58;
            case KEY_LEFT: return 105; case KEY_UP: return 103; case KEY_RIGHT: return 106; case KEY_DOWN: return 108;
            case KEY_LWIN: return 125; case KEY_ALT_R: return 100;
            case KEY_OEM_1: return 39; case KEY_OEM_2: return 53; case KEY_OEM_3: return 41; case KEY_OEM_4: return 26;
            case KEY_OEM_6: return 27; case KEY_OEM_7: return 40; case KEY_OEM_MINUS: return 12; case KEY_OEM_PERIOD: return 52;
            case KEY_OEM_COMMA: return 51; case KEY_OEM_102: return 86; case KEY_OEM_PLUS: return 13; case KEY_OEM_5: return 43;
            case KEY_NUMLOCK: return 69; case KEY_DIVIDE: return 98;
            default: return 0;
        }
    }

    public void injectKeyPress(TouchKey key) {
        if (!active || requestedKeys.containsKey(key)) return;
        long at = enqueue(() -> { sentKeys.add(key); hote.toucheJeu(evdev(key), true); }, 0);
        requestedKeys.put(key, at);
    }
    public void injectKeyRelease(TouchKey key) {
        Long down = requestedKeys.remove(key);
        if (down == null || !active) return;
        enqueue(() -> { sentKeys.remove(key); hote.toucheJeu(evdev(key), false); }, down + MIN_TAP_MS);
    }
    private int mouseCode(Button b) { return b == Button.BUTTON_LEFT ? BTN_LEFT : BTN_RIGHT; }
    public void injectPointerButtonPress(Button button) {
        if (!active) return;
        if (button == Button.BUTTON_SCROLL_UP || button == Button.BUTTON_SCROLL_DOWN) {
            enqueue(() -> hote.moletteJeu(button == Button.BUTTON_SCROLL_UP ? 1 : -1), 0);
            return;
        }
        if (requestedButtons.containsKey(button)) return;
        long at = enqueue(() -> { sentButtons.add(button); hote.boutonJeu(mouseCode(button), true); }, 0);
        requestedButtons.put(button, at);
    }
    public void injectPointerButtonRelease(Button button) {
        Long down = requestedButtons.remove(button);
        if (down == null || !active) return;
        enqueue(() -> { sentButtons.remove(button); hote.boutonJeu(mouseCode(button), false); }, down + MIN_TAP_MS);
    }
    public void injectText(String value) {
        if (!active || value == null || value.isEmpty()) return;
        String t = value.length() > 2000 ? value.substring(0, 2000) : value;
        enqueue(() -> hote.texteJeu(t), 0);
    }
    /** Une commande de jeu choisie par le joueur, jamais une action de fond ni un script arbitraire. */
    public void injectSlashCommand(String command) {
        if (!active || command == null || command.length() > 160 || !command.startsWith("/")
                || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) return;
        injectKeyPress(TouchKey.KEY_ESC);
        injectKeyRelease(TouchKey.KEY_ESC);
        enqueue(() -> {}, nextAt + 80);
        injectKeyPress(TouchKey.KEY_ENTER);
        injectKeyRelease(TouchKey.KEY_ENTER);
        enqueue(() -> hote.texteJeu(command), nextAt + 120);
        enqueue(() -> {}, nextAt + 120);
        injectKeyPress(TouchKey.KEY_ENTER);
        injectKeyRelease(TouchKey.KEY_ENTER);
    }
    public void injectPointerMove(int x, int y) {
        int px = Math.max(0, Math.min(ecranJeu.width - 1, x));
        int py = Math.max(0, Math.min(ecranJeu.height - 1, y));
        enqueue(() -> hote.pointeurJeu(px, py, ecranJeu.width, ecranJeu.height), 0);
    }
    public void injectPointerMoveDelta(int dx, int dy) {
        if (dx != 0 || dy != 0) enqueue(() -> hote.pointeurDelta(dx, dy), 0);
    }
    /** Où est l'image du jeu dans les commandes : le cadre réel de l'image, sinon un calcul avec bandes noires. */
    public Commandes.Cadre viewport(View overlay) {
        android.graphics.RectF cadre = hote.cadreImage();
        if (cadre == null || streamView.getWidth() == 0 || streamView.getHeight() == 0)
            return Commandes.image(Math.max(1, overlay.getWidth()), Math.max(1, overlay.getHeight()), ecranJeu.width, ecranJeu.height);
        int[] video = new int[2], commandes = new int[2];
        streamView.getLocationOnScreen(video); overlay.getLocationOnScreen(commandes);
        float dx = video[0] - commandes[0], dy = video[1] - commandes[1];
        return new Commandes.Cadre(cadre.left + dx, cadre.top + dy, cadre.right + dx, cadre.bottom + dy);
    }
    /** Relâche ce que la couche tactile tient encore (touches, boutons) avant de s'arrêter. */
    public void close() {
        boucle.removeCallbacksAndMessages(null);
        if (active) {
            for (Button b : sentButtons) hote.boutonJeu(mouseCode(b), false);
            for (TouchKey k : sentKeys) hote.toucheJeu(evdev(k), false);
        }
        active = false; requestedKeys.clear(); requestedButtons.clear(); sentKeys.clear(); sentButtons.clear(); nextAt = 0;
    }
}
