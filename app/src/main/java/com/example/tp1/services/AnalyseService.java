package com.example.tp1.services;

// ----- IMPORTS -----
import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.speech.RecognitionListener;   // reçoit les événements de la reconnaissance
import android.speech.RecognizerIntent;      // paramètres de la reconnaissance
import android.speech.SpeechRecognizer;      // transforme la voix en texte
import android.util.Log;
import android.widget.Toast;

import java.text.Normalizer;                 // enlever les accents
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * AnalyseService = service de DICTÉE VOCALE d'une tâche.
 *
 * CE QU'IL FAIT :
 *   1. MainActivity le démarre quand on clique sur "Dicter une tâche"
 *      (après avoir obtenu la permission du micro).
 *   2. Il écoute l'utilisateur avec SpeechRecognizer (micro en direct).
 *   3. Il transforme la phrase en texte, puis détecte des catégories par mots-clés
 *      (musique, sport, cinéma...).
 *   4. Il envoie le résultat par BROADCAST (action ACTION_PREFERENCES)
 *      -> c'est RetourReceiver qui le reçoit et ajoute la tâche dans TaskStore.
 *   5. Il se détruit proprement (destroy) et s'arrête (stopSelf).
 *
 * RÈGLE : SpeechRecognizer doit être créé et utilisé sur le THREAD PRINCIPAL.
 * C'est le cas ici (onStartCommand tourne sur le thread principal). Pas d'executor !
 *
 * MANIFEST : service déclaré + balise <queries> pour Android 11+ + permission RECORD_AUDIO.
 */
public class AnalyseService extends Service {

    private static final String TAG = "AnalyseService";

    // Nom de l'annonce diffusée. IDENTIQUE dans le manifest (intent-filter du receiver) !
    public static final String ACTION_PREFERENCES = "com.example.PREFERENCES_ANALYSEES";

    // null = on diffuse vers sa propre application (setPackage(getPackageName()))
    private static final String PACKAGE_DESTINATAIRE = null;

    private SpeechRecognizer recognizer;

    @Override
    public IBinder onBind(Intent intent) {
        return null;   // service non lié
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        lancerAnalyse();
        return START_NOT_STICKY;   // une dictée interrompue ne doit pas se relancer seule
    }

    private void lancerAnalyse() {
        // Certains appareils/émulateurs n'ont pas de reconnaissance vocale
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.e(TAG, "Reconnaissance vocale indisponible");
            Toast.makeText(this, "Reconnaissance vocale indisponible", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(this);

        // L'écouteur : Android appelle ces méthodes selon ce qui se passe
        recognizer.setRecognitionListener(new RecognitionListener() {

            // Le micro est prêt : on prévient l'utilisateur qu'il peut parler
            @Override public void onReadyForSpeech(Bundle p) {
                Toast.makeText(AnalyseService.this, "Parlez maintenant...",
                        Toast.LENGTH_SHORT).show();
            }
            // Méthodes obligatoires mais inutiles ici
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle p) { }
            @Override public void onEvent(int type, Bundle p) { }

            // Résultat final : liste de phrases possibles, la 1re est la plus probable
            @Override public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    // pipeline : texte -> extraction mots-clés -> broadcast
                    diffuserResultats(extrairePreferences(matches.get(0)));
                }
                terminer();
            }

            // Erreur (rien entendu, pas de réseau...) : on log et on termine
            @Override public void onError(int error) {
                Log.e(TAG, "Erreur SpeechRecognizer : " + error);
                Toast.makeText(AnalyseService.this,
                        "Je n'ai rien compris (erreur " + error + ")",
                        Toast.LENGTH_SHORT).show();
                terminer();
            }
        });

        // Paramètres : langage libre, en français
        Intent reco = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        reco.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        reco.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR");
        recognizer.startListening(reco);   // revient tout de suite, résultat dans l'écouteur
    }

    // Cherche des mots-clés dans le texte et construit une Map (clé -> valeur)
    private Map<String, String> extrairePreferences(String texte) {
        Map<String, String> prefs = new LinkedHashMap<>();
        prefs.put("texte", texte);                 // la phrase complète (sera le titre de la tâche)
        String t = normaliser(texte);              // minuscules, sans accents

        // Chaque ligne : {nom de la catégorie, mot1, mot2, ...}
        String[][] categories = {
                {"musique", "musique", "chanson", "concert", "guitare", "piano"},
                {"sport", "sport", "football", "foot", "tennis", "course", "natation", "basket"},
                {"cinema", "cinema", "film", "serie"},
                {"lecture", "lecture", "livre", "lire", "roman"},
                {"voyage", "voyage", "voyager", "vacances", "plage"},
                {"cuisine", "cuisine", "cuisiner", "recette", "manger"},
                {"jeux", "jeu", "jeux", "jouer", "gaming"}
        };
        for (String[] cat : categories) {
            for (int i = 1; i < cat.length; i++) {          // i = 1 : on saute le nom
                if (t.contains(cat[i])) { prefs.put(cat[0], "oui"); break; }
            }
        }
        return prefs;
    }

    // "Écouter de la Musique" -> "ecouter de la musique"
    private static String normaliser(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);   // sépare lettre et accent
        return n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")   // supprime les accents
                .toLowerCase(Locale.ROOT);
    }

    // Envoie le broadcast CIBLÉ (setPackage) pour que seule notre app le reçoive
    private void diffuserResultats(Map<String, String> preferences) {
        Intent i = new Intent(ACTION_PREFERENCES);
        for (Map.Entry<String, String> e : preferences.entrySet()) {
            i.putExtra(e.getKey(), e.getValue());   // chaque clé devient un extra
        }
        i.setPackage(PACKAGE_DESTINATAIRE != null
                ? PACKAGE_DESTINATAIRE : getPackageName());
        sendBroadcast(i);
    }

    // Libère le recognizer puis arrête le service
    private void terminer() {
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        super.onDestroy();
    }
}