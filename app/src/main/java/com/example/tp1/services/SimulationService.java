package com.example.tp1.services;   // le service est dans le sous-package "services"

// ----- IMPORTS -----
import android.app.Service;          // classe de base de tout service
import android.content.Intent;       // message qui a démarré / lié le service
import android.os.Binder;            // NOUVEAU : le "câble" de la liaison Activity <-> service
import android.os.Handler;           // permet d'exécuter du code sur le thread principal
import android.os.IBinder;           // type retourné par onBind
import android.os.Looper;            // "file d'attente" du thread principal
import android.util.Log;             // écrire dans Logcat
import android.widget.Toast;         // petit message en bas de l'écran

import com.example.tp1.TaskStore;    // la "boîte mémoire" qui contient tes tâches

import java.io.BufferedWriter;       // écrire du texte dans un fichier
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * SimulationService = service de SAUVEGARDE / SYNCHRONISATION des tâches.
 *
 * CE QU'IL FAIT :
 *   1. MainActivity le démarre avec startService() quand on clique sur "Synchroniser".
 *   2. Il copie les listes de TaskStore (titles + done).
 *   3. Un thread secondaire fait 10 étapes d'une seconde (simulation d'un envoi à un serveur).
 *   4. À la fin, il ÉCRIT les tâches dans le fichier "taches_sauvegarde.txt"
 *      (dossier privé de l'app). TaskStore.charger() les relira au prochain lancement.
 *   5. Il affiche un Toast puis s'arrête tout seul avec stopSelf().
 *
 * NOUVEAU : CE SERVICE EST AUSSI UN SERVICE LIÉ (Bound Service).
 *   - startService()  -> lance le travail (le service continue seul, comme avant)
 *   - bindService()   -> MainActivity se CONNECTE au service et peut lui poser des
 *                        questions directement : getProgression() et isEnCours().
 *   Les deux se combinent : on démarre ET on se lie.
 *
 * MANIFEST : <service android:name=".services.SimulationService" android:exported="false" />
 */
public class SimulationService extends Service {

    private static final String TAG = "SimulationService";   // étiquette pour filtrer Logcat

    // Le thread qui fait le travail long (pour ne PAS bloquer l'écran)
    private Thread workerThread;

    // Handler lié au thread principal : seul ce thread a le droit d'afficher un Toast
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // ---------- PARTIE SERVICE LIÉ (NOUVEAU) ----------

    // Progression de 0 à 10. "volatile" = valeur lue de façon sûre par plusieurs threads :
    // le thread secondaire l'écrit, l'Activity (thread principal) la lit.
    private volatile int progression = 0;
    private volatile boolean enCours = false;   // true pendant que le thread travaille

    // Le Binder = le "câble" que l'Activity reçoit en se connectant.
    // Il donne accès à l'objet service lui-même.
    public class LocalBinder extends Binder {
        public SimulationService getService() {
            return SimulationService.this;
        }
    }
    private final IBinder binder = new LocalBinder();

    // Méthodes que l'Activity peut appeler DIRECTEMENT une fois connectée
    public int getProgression() { return progression; }
    public boolean isEnCours() { return enCours; }

    // onBind est appelée par bindService(). AVANT elle retournait null (non lié).
    // Maintenant elle retourne le Binder : les clients peuvent se connecter.
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    // ---------- PARTIE SERVICE DÉMARRÉ ----------

    // Android appelle onStartCommand à chaque startService(...)
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "Service demarre");

        // Si une synchronisation tourne déjà, on n'en lance pas une deuxième
        if (workerThread != null && workerThread.isAlive()) {
            Log.d(TAG, "Synchronisation deja en cours");
            return START_STICKY;
        }

        // IMPORTANT : on copie les listes ICI (thread principal), car le thread secondaire
        // ne doit pas lire TaskStore pendant qu'un écran la modifie (risque de crash).
        final ArrayList<String> copie = new ArrayList<>(TaskStore.titles);
        final ArrayList<Boolean> copieDone = new ArrayList<>(TaskStore.done);

        progression = 0;     // on repart de zéro
        enCours = true;      // la synchronisation commence

        workerThread = new Thread(() -> {
            // 1) 10 étapes d'une seconde = on simule l'envoi vers un serveur
            for (int i = 1; i <= 10; i++) {
                progression = i;   // mise à jour lisible par l'Activity (service lié)
                Log.d(TAG, "Synchronisation en cours : " + i + "/10 ("
                        + copie.size() + " taches)");
                try {
                    Thread.sleep(1000);              // pause 1 seconde
                } catch (InterruptedException e) {
                    enCours = false;
                    return;                          // service détruit : on quitte sans stopSelf
                }
            }

            // 2) VRAI TRAVAIL : écrire les tâches dans un fichier
            final boolean ok = sauvegarder(copie, copieDone);
            enCours = false;   // le travail est terminé

            // 3) Toast => obligatoirement sur le thread principal, d'où le Handler
            mainHandler.post(() -> Toast.makeText(getApplicationContext(),
                    ok ? "Sauvegarde terminee (" + copie.size() + " taches)"
                            : "Erreur de sauvegarde",
                    Toast.LENGTH_SHORT).show());

            stopSelf();   // travail fini : le service demande son propre arrêt
        });
        workerThread.start();

        return START_STICKY;   // comme dans le cours
    }

    // Écrit une ligne par tâche : "1titre" si faite, "0titre" sinon.
    // TaskStore.charger() lit ce même format.
    private boolean sauvegarder(ArrayList<String> titres, ArrayList<Boolean> faits) {
        // getFilesDir() = dossier privé de l'app (aucune permission nécessaire)
        File fichier = new File(getFilesDir(), "taches_sauvegarde.txt");
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(fichier), StandardCharsets.UTF_8))) {
            for (int i = 0; i < titres.size(); i++) {
                boolean fait = i < faits.size() && faits.get(i);
                w.write((fait ? "1" : "0") + titres.get(i));
                w.newLine();
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Erreur de sauvegarde", e);
            return false;
        }
    }

    // Appelé quand le service est détruit : on arrête proprement le thread
    @Override
    public void onDestroy() {
        if (workerThread != null) workerThread.interrupt();
        super.onDestroy();
    }
}