package com.example.tp1.services;   // le service est dans le sous-package "services"

// ----- IMPORTS -----
import android.app.Service;          // classe de base de tout service
import android.content.Intent;       // message qui a démarré le service
import android.os.Handler;           // permet d'exécuter du code sur le thread principal
import android.os.IBinder;           // utilisé seulement par onBind (obligatoire)
import android.os.Looper;            // "file d'attente" du thread principal
import android.util.Log;             // écrire dans Logcat
import android.widget.Toast;         // petit message en bas de l'écran

import com.example.tp1.TaskStore;    // la "boîte mémoire" qui contient tes tâches

import java.util.ArrayList;          // liste qui peut grandir

/**
 * SimulationService = service de SYNCHRONISATION des tâches (simulée).
 *
 * CE QU'IL FAIT :
 *   1. MainActivity le démarre avec startService() quand on clique sur "Synchroniser".
 *   2. Il prend une copie des titres de TaskStore.
 *   3. Il lance un thread secondaire qui fait 10 étapes d'une seconde
 *      (on voit "Synchronisation ... i/10" dans Logcat).
 *   4. À la fin, il affiche un Toast puis s'arrête tout seul avec stopSelf().
 *
 * C'est un service NON LIÉ (Started Service) :
 *   - onBind() retourne null
 *   - l'Activity ne reçoit aucun retour direct.
 *
 * MANIFEST : à déclarer (voir explication à la fin de la réponse).
 */
public class SimulationService extends Service {

    private static final String TAG = "SimulationService";   // étiquette pour filtrer Logcat

    // Le thread qui fait le travail long (pour ne PAS bloquer l'écran)
    private Thread workerThread;

    // Handler lié au thread principal : seul ce thread a le droit d'afficher un Toast
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Service non lié => on ne propose aucune interface de liaison
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // Android appelle onStartCommand à chaque startService(...)
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "Service demarre");

        // Si une synchronisation tourne déjà, on n'en lance pas une deuxième
        if (workerThread != null && workerThread.isAlive()) {
            Log.d(TAG, "Synchronisation deja en cours");
            return START_STICKY;
        }

        // IMPORTANT : on copie la liste ICI (thread principal), car le thread secondaire
        // ne doit pas lire TaskStore.titles pendant qu'un écran la modifie (risque de crash).
        final ArrayList<String> copie = new ArrayList<>(TaskStore.titles);

        workerThread = new Thread(() -> {
            // 10 étapes d'une seconde = on simule un travail long
            for (int i = 1; i <= 10; i++) {
                Log.d(TAG, "Synchronisation en cours : " + i + "/10 ("
                        + copie.size() + " taches)");
                try {
                    Thread.sleep(1000);              // pause 1 seconde
                } catch (InterruptedException e) {
                    return;                          // service détruit : on quitte sans stopSelf
                }
            }
            // Toast => obligatoirement sur le thread principal, d'où le Handler
            mainHandler.post(() -> Toast.makeText(getApplicationContext(),
                    "Synchronisation terminee (" + copie.size() + " taches)",
                    Toast.LENGTH_SHORT).show());

            stopSelf();   // travail fini : le service demande son propre arrêt
        });
        workerThread.start();

        return START_STICKY;   // comme dans le cours
    }

    // Appelé quand le service est détruit : on arrête proprement le thread
    @Override
    public void onDestroy() {
        if (workerThread != null) workerThread.interrupt();
        super.onDestroy();
    }
}