package com.droiddeck.launcher.wowtouch;

/** Azeroth Pocket : ce que la couche tactile attend de l'activité de jeu (autrefois l'activité Game de StreamTouch). */
public interface HoteJeu {
    android.view.SurfaceView vueFlux();
    void ouvrirGrimoire();
    int allumerFiltre();
    boolean statsVisibles();
    void montrerStats(boolean oui);
    void replacerStats();
    String choisirAmbiance(FiltreVideo.Ambiance a);
    String infosStream();
    void petiteFenetre();
    boolean pipActive();
    void reglerPip(boolean oui);
    void deconnecter();
    void startWowTouchDictation();
    void toggleKeyboard();

    // --- Sorties vers WoW (le jeu tourne dans le téléphone : plus de réseau, plus de Moonlight).
    /** Touche Linux (evdev), appuyée ou relâchée. */
    void toucheJeu(int evdev, boolean bas);
    /** Bouton de souris Linux (BTN_LEFT 0x110, BTN_RIGHT 0x111). */
    void boutonJeu(int code, boolean bas);
    /** Molette : positif vers le haut. */
    void moletteJeu(int pas);
    /** Curseur à une position de l'image du jeu (x, y sur largeur x hauteur). */
    void pointeurJeu(int x, int y, int largeur, int hauteur);
    /** Déplacement relatif du curseur, en pixels du jeu. */
    void pointeurDelta(int dx, int dy);
    /** Texte tapé dans le champ actif du jeu. */
    void texteJeu(String texte);
    /** Taille de l'image du jeu (largeur, hauteur). */
    int[] tailleJeu();
    /** Où l'image du jeu est dessinée, dans les coordonnées de la vue vidéo ; null si inconnu. */
    android.graphics.RectF cadreImage();
}
