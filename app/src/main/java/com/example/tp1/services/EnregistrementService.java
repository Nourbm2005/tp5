package com.example.tp1.services;

// ----- IMPORTS -----
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;   // constante du type "microphone"
import android.media.MediaRecorder;      // classe Android qui enregistre le son
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import com.example.tp1.R;                // pour lire les textes de strings.xml

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * EnregistrementService = service de NOTE VOCALE (version corrigée, section 9 du PDF).
 *
 * CE QU'IL FAIT :
 *   1. MainActivity le démarre (après avoir obtenu la permission du micro).
 *   2. Il passe tout de suite en FOREGROUND : une notification "Enregistrement en cours"
 *      apparaît. C'est obligatoire pour utiliser le micro.
 *   3. Sur un thread secondaire (ExecutorService), il prépare et lance MediaRecorder.
 *   4. Après 15 secondes, un Handler arrête l'enregistrement, affiche un Toast
 *      avec le chemin du fichier, et le service s'arrête (stopSelf).
 *
 * Le fichier créé : <dossier privé de l'app>/note_vocale.3gp
 *
 * POURQUOI UN EXECUTOR ? prepare() peut durer plusieurs centaines de ms.
 * Sur le thread principal, cela peut figer l'écran (ANR). On le déplace donc
 * sur un thread secondaire. Un executor "mono-thread" fait les appels l'un après l'autre,
 * car MediaRecorder n'est pas thread-safe.
 *
 * MANIFEST : <service ... android:foregroundServiceType="microphone"> + permissions
 *            FOREGROUND_SERVICE et FOREGROUND_SERVICE_MICROPHONE.
 */
public class EnregistrementService extends Service {

    private static final String TAG = "EnregistrementService";
    private static final String CHANNEL_ID = "service_audio";   // id du canal de notification
    private static final long DUREE_MS = 15000;                 // 15 secondes

    private MediaRecorder mRecorder;     // l'enregistreur
    private Handler mHandler;            // pour planifier l'arrêt à 15 s (thread principal)
    private ExecutorService mExecutor;   // thread secondaire pour les appels lents

    // onCreate : exécuté UNE fois à la création du service
    @Override
    public void onCreate() {
        super.onCreate();
        mHandler = new Handler(Looper.getMainLooper());
        mExecutor = Executors.newSingleThreadExecutor();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;   // service non lié
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // 1) FOREGROUND d'abord (Android exige de le faire dans les 5 premières secondes)
        demarrerForeground();
        // 2) l'enregistrement se fait hors du thread principal
        mExecutor.execute(this::demarrerEnregistrement);
        return START_NOT_STICKY;   // si Android tue le service, on ne relance pas une vieille note
    }

    // Crée la notification et passe le service en foreground avec le type "microphone"
    private void demarrerForeground() {
        // Depuis Android 8 (API 26), une notification doit appartenir à un "canal"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),       // nom visible dans les réglages
                    NotificationManager.IMPORTANCE_LOW);          // discrète, sans son
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }

        // Construction de la notification (version native : pas besoin d'androidx)
        Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        Notification notif = builder
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)        // l'utilisateur ne peut pas la balayer
                .build();

        // Android 10+ (API 29) : on précise le type du foreground ; avant : version simple
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, notif);
        }
    }

    // Tourne sur le THREAD SECONDAIRE (appelée via mExecutor)
    private void demarrerEnregistrement() {
        try {
            // Dossier privé de l'app (pas besoin de permission pour y écrire)
            File dossier = getExternalFilesDir(null);
            if (dossier == null) dossier = getFilesDir();   // plan B si stockage externe absent
            File audioFile = new File(dossier, "note_vocale.3gp");

            // Configuration : l'ORDRE des appels est imposé par MediaRecorder
            mRecorder = new MediaRecorder();
            mRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            mRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            mRecorder.setOutputFile(audioFile.getAbsolutePath());

            mRecorder.prepare();   // synchrone, mais ici sur le thread secondaire : OK
            mRecorder.start();     // le micro enregistre
            Log.d(TAG, "Enregistrement demarre : " + audioFile.getAbsolutePath());

            // Arrêt automatique après 15 s. Le callback s'exécute sur le thread principal.
            mHandler.postDelayed(() -> {
                mExecutor.execute(this::arreterEnregistrement);   // arrêt sur thread secondaire
                Toast.makeText(getApplicationContext(),
                        "Note vocale enregistree :\n" + audioFile.getName(),
                        Toast.LENGTH_LONG).show();
                stopSelf();   // le service se termine
            }, DUREE_MS);

        } catch (IOException | RuntimeException e) {
            // RuntimeException : par ex. micro déjà utilisé par une autre application
            Log.e(TAG, "Erreur MediaRecorder", e);
            mHandler.post(this::stopSelf);   // stopSelf depuis le thread principal
        }
    }

    // Arrête et libère l'enregistreur (toujours appelée via mExecutor)
    private void arreterEnregistrement() {
        if (mRecorder != null) {
            try {
                mRecorder.stop();
            } catch (RuntimeException ignored) {
                // stop() plante si l'enregistrement n'a jamais démarré : on ignore
            }
            mRecorder.release();   // libère le micro (important !)
            mRecorder = null;
        }
    }

    // Service détruit : on annule le minuteur, on libère le micro, on ferme l'executor
    @Override
    public void onDestroy() {
        mHandler.removeCallbacksAndMessages(null);       // annule l'arrêt programmé
        mExecutor.execute(this::arreterEnregistrement);  // libère MediaRecorder
        mExecutor.shutdown();                            // plus de nouvelles tâches
        super.onDestroy();
    }
}