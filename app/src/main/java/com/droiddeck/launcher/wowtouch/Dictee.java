package com.droiddeck.launcher.wowtouch;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.util.Log;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

/**
 * La dictée du clavier : le bouton 🎤 ouvre une fenêtre où les mots apparaissent pendant qu'on parle.
 * On corrige si besoin, puis « Écrire » les pose dans le champ ouvert de WoW. Rien n'est envoyé dans le
 * chat tout seul : c'est au joueur d'appuyer sur Entrée. L'écoute s'arrête dès que la fenêtre se ferme.
 */
public final class Dictee {
    public static final int DEMANDE_MICRO = 32;
    private static final int MAX = 255; // la longueur d'un message du chat de WoW

    private static Dictee ouverte;

    private final Activity activite;
    private final MoonlightTouchBridge pont;
    private SpeechRecognizer oreille;
    private AlertDialog fenetre;
    private EditText champ;
    private String avant = ""; // ce qui était déjà écrit quand l'écoute a commencé
    private boolean ecoute;

    private Dictee(Activity a, MoonlightTouchBridge p) { activite = a; pont = p; }

    /** Demande le micro si besoin (réponse dans {@link #reponseMicro}), sinon ouvre la fenêtre. */
    public static void lancer(Activity a, MoonlightTouchBridge pont) {
        if (a == null || pont == null || a.isFinishing() || ouverte != null) return;
        if (a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, DEMANDE_MICRO);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(a)) {
            Toast.makeText(a, t(a, "Aucune dictée sur cet appareil : installe ou active l'appli Google.",
                    "No speech recognition on this device: install or enable the Google app."), Toast.LENGTH_LONG).show();
            return;
        }
        ouverte = new Dictee(a, pont);
        ouverte.ouvrir();
    }

    public static void reponseMicro(Activity a, MoonlightTouchBridge pont, boolean oui) {
        if (oui) lancer(a, pont);
        else Toast.makeText(a, t(a, "Sans le micro, pas de dictée. Tu peux l'autoriser dans les réglages d'Android.",
                "Dictation needs the microphone. You can allow it in Android settings."), Toast.LENGTH_LONG).show();
    }

    /** L'appli passe derrière ou se ferme : le micro se coupe. */
    public static void fermer() {
        Dictee d = ouverte;
        if (d != null && d.fenetre != null) d.fenetre.dismiss();
    }

    private static String t(Context c, String fr, String en) { return Traduction.texte(c, fr, en); }

    private void ouvrir() {
        float dp = activite.getResources().getDisplayMetrics().density;
        champ = new EditText(activite);
        champ.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        champ.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        champ.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(MAX)});
        champ.setTextSize(20);
        champ.setMinLines(2);
        champ.setMaxLines(4);
        FrameLayout cadre = new FrameLayout(activite);
        int m = Math.round(16 * dp);
        cadre.setPadding(m, 0, m, 0);
        cadre.addView(champ);
        fenetre = new AlertDialog.Builder(activite)
                .setTitle("🎤")
                .setView(cadre)
                .setNegativeButton(t(activite, "Annuler", "Cancel"), null)
                .setNeutralButton("…", null)
                .setPositiveButton(t(activite, "Écrire", "Write"), (d, w) -> {
                    String texte = champ.getText().toString().replace('\n', ' ').trim();
                    // Le jeu reprend la main d'abord, puis le texte arrive dans son champ ouvert.
                    if (!texte.isEmpty()) activite.getWindow().getDecorView()
                            .postDelayed(() -> Coller.coller(activite, pont, texte), 250);
                })
                .create();
        fenetre.setCanceledOnTouchOutside(false);
        fenetre.setOnDismissListener(d -> { taire(); if (ouverte == this) ouverte = null; });
        fenetre.show();
        Parure.habiller(fenetre, dp);
        // Ce bouton ne ferme pas la fenêtre : il arrête ou relance l'écoute.
        Button neutre = fenetre.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (neutre != null) neutre.setOnClickListener(v -> { if (ecoute) { if (oreille != null) oreille.stopListening(); } else ecouter(); });
        ecouter();
    }

    private void etat(boolean enEcoute, String titre) {
        ecoute = enEcoute;
        if (fenetre == null) return;
        fenetre.setTitle(titre);
        Button neutre = fenetre.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (neutre != null) neutre.setText(enEcoute ? "■ Stop" : t(activite, "🎤 Encore", "🎤 More"));
    }

    private void taire() {
        ecoute = false;
        if (oreille != null) { oreille.destroy(); oreille = null; }
    }

    private String langueParlee() {
        Locale tel = activite.getResources().getConfiguration().getLocales().get(0);
        String l = Traduction.langue(activite);
        return tel.getLanguage().equals(l) ? tel.toLanguageTag() : l;
    }

    private void ecouter() {
        taire();
        avant = champ.getText().toString().trim();
        try {
            oreille = SpeechRecognizer.createSpeechRecognizer(activite);
            oreille.setRecognitionListener(new Ecoute());
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langueParlee());
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            etat(true, t(activite, "Un instant…", "One moment…"));
            oreille.startListening(i);
        } catch (RuntimeException e) {
            Log.w("AzerothPocket", "dictée impossible", e);
            taire();
            etat(false, t(activite, "La dictée n'a pas démarré", "Dictation did not start"));
        }
    }

    private void poser(Bundle b) {
        ArrayList<String> mots = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (mots == null || mots.isEmpty() || mots.get(0) == null || mots.get(0).isEmpty()) return;
        champ.setText(avant.isEmpty() ? mots.get(0) : avant + " " + mots.get(0));
        champ.setSelection(champ.length());
    }

    private String erreur(int code) {
        switch (code) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return t(activite, "Je n'ai rien entendu", "I heard nothing");
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
            case SpeechRecognizer.ERROR_SERVER:
                return t(activite, "Pas de réseau pour la dictée", "No network for dictation");
            case SpeechRecognizer.ERROR_AUDIO:
                return t(activite, "Le micro est déjà pris", "The microphone is in use");
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return t(activite, "L'appli Google n'a pas le micro", "The Google app has no microphone access");
            default:
                return t(activite, "Dictée arrêtée", "Dictation stopped") + " (" + code + ")";
        }
    }

    private final class Ecoute implements RecognitionListener {
        private final SpeechRecognizer moi = oreille;
        private boolean finie() { return moi != oreille || oreille == null; }
        @Override public void onReadyForSpeech(Bundle b) { if (!finie()) etat(true, t(activite, "🎤 Parle…", "🎤 Speak…")); }
        @Override public void onPartialResults(Bundle b) { if (!finie()) poser(b); }
        @Override public void onResults(Bundle b) {
            if (finie()) return;
            poser(b);
            taire();
            etat(false, t(activite, "Vérifie, puis « Écrire »", "Check, then “Write”"));
        }
        @Override public void onError(int code) {
            if (finie()) return;
            Log.i("AzerothPocket", "dictée : code " + code);
            taire();
            etat(false, erreur(code));
        }
        @Override public void onEndOfSpeech() { if (!finie()) etat(true, t(activite, "J'écris…", "Writing…")); }
        @Override public void onBeginningOfSpeech() {}
        @Override public void onRmsChanged(float v) {}
        @Override public void onBufferReceived(byte[] b) {}
        @Override public void onEvent(int type, Bundle b) {}
    }
}
