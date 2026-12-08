package com.example.tp1;

// ----- IMPORTS: tools we bring in from Android / Java -----
import android.Manifest;                    // noms des permissions (RECORD_AUDIO...)
import android.app.Activity;
import android.content.ComponentName;       // identifie le service lors de la connexion
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;   // écouteur de la liaison avec le service
import android.content.pm.PackageManager;   // pour tester PERMISSION_GRANTED
import android.net.Uri;                     // adresse "package:..." pour ouvrir les paramètres
import android.os.Build;                    // version d'Android du téléphone
import android.os.Bundle;
import android.os.IBinder;                  // le "câble" reçu à la connexion
import android.provider.Settings;           // écran des paramètres de l'application
import android.widget.Button;
import android.widget.Toast;

import com.example.tp1.services.AnalyseService;         // service 3 : dictée
import com.example.tp1.services.EnregistrementService;  // service 2 : tâches sonores
import com.example.tp1.services.SimulationService;      // service 1 : sauvegarde (LIÉ)
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;

/**
 * MainActivity = the HOME screen = le CHEF D'ORCHESTRE des 3 services.
 * Layout file: activity_main.xml
 *
 *   - btnSync       -> SimulationService     (startService + bindService : service LIÉ)
 *   - btnProgress   -> demande la progression au service lié (appel direct de méthode)
 *   - btnVoiceNote  -> EnregistrementService (permission micro + foreground)
 *   - btnVoiceList  -> ouvre VoiceTasksActivity (écouter les tâches sonores)
 *   - btnDictate    -> AnalyseService        (permission micro)
 */
public class MainActivity extends Activity {

    private static final int REQUEST_ADD_TASK = 101;
    private static final int REQUEST_PERMISSIONS = 200;   // identifie notre demande de permissions

    private final ArrayList<String> taskList = TaskStore.titles;

    // "ce qu'on doit lancer si l'utilisateur accepte la permission"
    // Runnable = un bout de code rangé dans une variable, qu'on lance plus tard.
    private Runnable actionApresPermission;

    // ---------- LIAISON AVEC SimulationService (service lié) ----------
    private SimulationService simService;   // le service, une fois connecté (sinon null)
    private boolean lie = false;            // sommes-nous connectés au service ?

    // ServiceConnection = Android nous prévient quand la connexion est faite ou perdue
    private final ServiceConnection connexion = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            // On récupère le service grâce à son Binder
            simService = ((SimulationService.LocalBinder) binder).getService();
            lie = true;
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            simService = null;
            lie = false;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Au lancement, si la liste est vide, on recharge les tâches sauvegardées
        // par SimulationService (fichier taches_sauvegarde.txt)
        if (TaskStore.titles.isEmpty()) {
            TaskStore.charger(this);
        }

        // ---------- the round "+" button ----------
        FloatingActionButton fabAddTask = findViewById(R.id.fabAddTask);
        fabAddTask.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, AddTaskActivity.class);
            startActivityForResult(intent, REQUEST_ADD_TASK);
        });

        // ---------- the "See my list" button ----------
        Button btnSeeList = findViewById(R.id.btnSeeList);
        btnSeeList.setOnClickListener(v -> {
            boolean[] flags = new boolean[taskList.size()];
            for (int i = 0; i < flags.length; i++) {
                flags[i] = i < TaskStore.done.size() && TaskStore.done.get(i);
            }
            Bundle listBundle = new Bundle();
            listBundle.putStringArrayList("TITLES", taskList);
            listBundle.putBooleanArray("DONE", flags);

            Intent intent = new Intent(MainActivity.this, MyListActivity.class);
            intent.putExtra("LIST_BUNDLE", listBundle);
            startActivity(intent);
        });

        // =====================================================================
        // LES BOUTONS DES SERVICES
        // =====================================================================

        // 1) SYNCHRONISER : on DÉMARRE le service (startService) ET on s'y LIE (bindService).
        //    startService : le travail commence et continue seul.
        //    bindService  : on garde un contact direct pour lui demander la progression.
        Button btnSync = findViewById(R.id.btnSync);
        btnSync.setOnClickListener(v -> {
            Intent simIntent = new Intent(MainActivity.this, SimulationService.class);
            startService(simIntent);                                          // 1) démarre le travail
            if (!lie) {
                bindService(simIntent, connexion, Context.BIND_AUTO_CREATE);  // 2) se connecte
            }
            Toast.makeText(this, "Synchronisation lancee", Toast.LENGTH_SHORT).show();
        });

        // 1 bis) VOIR LA PROGRESSION : appel DIRECT d'une méthode du service lié
        findViewById(R.id.btnProgress).setOnClickListener(v -> {
            if (lie && simService != null) {
                int p = simService.getProgression();   // méthode du SERVICE appelée depuis l'Activity
                String msg = simService.isEnCours()
                        ? "Synchronisation : " + p + "/10"
                        : (p == 10 ? "Synchronisation terminee (10/10)"
                           : "Aucune synchronisation en cours");
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Cliquez d'abord sur Synchroniser",
                        Toast.LENGTH_SHORT).show();
            }
        });

        // 2) NOTE VOCALE : permission micro d'abord, PUIS service en foreground.
        Button btnVoiceNote = findViewById(R.id.btnVoiceNote);
        btnVoiceNote.setOnClickListener(v ->
                demanderPuisLancer(() -> demarrerServiceEnregistrement()));

        // 2 bis) MES TÂCHES VOCALES : ouvre l'écran pour écouter les tâches sonores
        findViewById(R.id.btnVoiceList).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, VoiceTasksActivity.class)));

        // 3) DICTER UNE TÂCHE : permission micro d'abord, PUIS AnalyseService.
        Button btnDictate = findViewById(R.id.btnDictate);
        btnDictate.setOnClickListener(v ->
                demanderPuisLancer(() ->
                        startService(new Intent(MainActivity.this, AnalyseService.class))));
    } // onCreate()

    // ////////////////////////////////////////////////////////////////////////////
    // GESTION DES PERMISSIONS (ancienne méthode, compatible avec "extends Activity")
    // ////////////////////////////////////////////////////////////////////////////

    // Liste des permissions à demander, selon la version d'Android du téléphone
    private String[] permissionsDemandees() {
        ArrayList<String> liste = new ArrayList<>();
        liste.add(Manifest.permission.RECORD_AUDIO);                 // micro (obligatoire)
        if (Build.VERSION.SDK_INT >= 33) {
            liste.add(Manifest.permission.READ_MEDIA_AUDIO);         // lecture audio (Android 13+)
            liste.add(Manifest.permission.POST_NOTIFICATIONS);       // afficher la notification
        } else {
            liste.add(Manifest.permission.READ_EXTERNAL_STORAGE);    // lecture audio (Android 12-)
        }
        return liste.toArray(new String[0]);
    }

    // Si le micro est déjà autorisé : on lance tout de suite l'action.
    // Sinon : on mémorise l'action, on affiche la fenêtre de permissions, et on la lancera
    // dans onRequestPermissionsResult si l'utilisateur accepte.
    private void demanderPuisLancer(Runnable action) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            action.run();
        } else {
            actionApresPermission = action;
            requestPermissions(permissionsDemandees(), REQUEST_PERMISSIONS);
        }
    }

    // Android appelle cette méthode quand l'utilisateur a répondu à la fenêtre de permissions.
    // On gère ici les TROIS CAS DE REFUS demandés par le TP.
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_PERMISSIONS) return;   // ce n'est pas notre demande

        boolean microOk = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;

        if (microOk) {
            // CAS 3 : REFUS PARTIEL. Micro accepté mais notifications refusées (Android 13+) :
            // le service démarre quand même, mais la notification sera invisible.
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Notification refusee : enregistrement non visible",
                        Toast.LENGTH_LONG).show();
            }
            if (actionApresPermission != null) actionApresPermission.run();   // on lance !

        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            // CAS 2 : REFUS DÉFINITIF ("ne plus demander") : Android n'affichera plus la fenêtre.
            // Seule solution : envoyer l'utilisateur dans les paramètres de l'application.
            Toast.makeText(this, "Permission refusee definitivement : ouvrez les parametres",
                    Toast.LENGTH_LONG).show();
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.fromParts("package", getPackageName(), null));
            startActivity(i);

        } else {
            // CAS 1 : REFUS SIMPLE : on prévient, l'utilisateur pourra recliquer.
            Toast.makeText(this, "Permissions manquantes", Toast.LENGTH_SHORT).show();
        }
        actionApresPermission = null;   // on oublie l'action mémorisée
    }

    // Démarre EnregistrementService en FOREGROUND.
    // Depuis Android 8 il faut startForegroundService(), et le service doit ensuite
    // appeler startForeground() (c'est fait dans EnregistrementService).
    private void demarrerServiceEnregistrement() {
        Intent intent = new Intent(this, EnregistrementService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        Toast.makeText(this, "Enregistrement de 15 secondes...", Toast.LENGTH_SHORT).show();
    }

    // ////////////////////////////////////////////////////////////////////////////
    // Réponse de AddTaskActivity (inchangé)
    // ////////////////////////////////////////////////////////////////////////////
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        try {
            if ((requestCode == REQUEST_ADD_TASK) && (resultCode == Activity.RESULT_OK)) {

                Bundle myResults = data.getExtras();
                String taskTitle = myResults.getString("TASK_TITLE");

                taskList.add(taskTitle);
                TaskStore.done.add(false);

                Toast.makeText(this, "Task added: " + taskTitle, Toast.LENGTH_SHORT).show();

                Bundle bundle = new Bundle();
                bundle.putStringArrayList("TASK_LIST", taskList);

                Intent listIntent = new Intent(MainActivity.this, TaskListActivity.class);
                listIntent.putExtras(bundle);
                startActivity(listIntent);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Problèmes : " + requestCode + " " + resultCode,
                    Toast.LENGTH_SHORT).show();
        }
    }// onActivityResult

    // ////////////////////////////////////////////////////////////////////////////
    // On se DÉCONNECTE du service lié quand l'écran est détruit (sinon fuite de connexion)
    // ////////////////////////////////////////////////////////////////////////////
    @Override
    protected void onDestroy() {
        if (lie) {
            unbindService(connexion);
            lie = false;
        }
        super.onDestroy();
    }
}// MainActivity