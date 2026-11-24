package com.example.tp1;

// ----- IMPORTS: tools we bring in from Android / Java -----
import android.Manifest;                    // NEW: noms des permissions (RECORD_AUDIO...)
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;   // NEW: pour tester PERMISSION_GRANTED
import android.net.Uri;                     // NEW: adresse "package:..." pour ouvrir les paramètres
import android.os.Build;                    // NEW: version d'Android du téléphone
import android.os.Bundle;
import android.provider.Settings;           // NEW: écran des paramètres de l'application
import android.widget.Button;
import android.widget.Toast;

import com.example.tp1.services.AnalyseService;         // NEW: service de dictée
import com.example.tp1.services.EnregistrementService;  // NEW: service de note vocale
import com.example.tp1.services.SimulationService;      // NEW: service de synchronisation
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;

/**
 * MainActivity = the HOME screen.
 * It owns the list of task titles and opens the other screens.
 * Layout file: activity_main.xml
 *
 * NEW (TP services) : MainActivity est maintenant le CHEF D'ORCHESTRE des 3 services :
 *   - btnSync      -> démarre SimulationService       (synchronisation, sans permission)
 *   - btnVoiceNote -> démarre EnregistrementService   (note vocale, permission micro)
 *   - btnDictate   -> démarre AnalyseService          (dictée d'une tâche, permission micro)
 * Pour les deux boutons qui utilisent le micro, on demande d'abord les permissions.
 */
public class MainActivity extends Activity {

    private static final int REQUEST_ADD_TASK = 101;

    // NEW: code qui identifie NOTRE demande de permissions dans onRequestPermissionsResult
    private static final int REQUEST_PERMISSIONS = 200;

    private final ArrayList<String> taskList = TaskStore.titles;

    // NEW: "ce qu'on doit lancer si l'utilisateur accepte la permission".
    // Runnable = un petit bout de code qu'on peut ranger dans une variable et lancer plus tard.
    private Runnable actionApresPermission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // ---------- PART 2: the round "+" button ----------
        FloatingActionButton fabAddTask = findViewById(R.id.fabAddTask);
        fabAddTask.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, AddTaskActivity.class);
            startActivityForResult(intent, REQUEST_ADD_TASK);
        });

        // ---------- PART 3: the "See my list" button ----------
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
        // NEW ---------- LES 3 BOUTONS DES SERVICES ----------
        // (les ids btnSync, btnVoiceNote, btnDictate doivent exister dans activity_main.xml)
        // =====================================================================

        // 1) SYNCHRONISER : aucune permission nécessaire, on démarre directement.
        //    startService = démarre un service NON LIÉ.
        Button btnSync = findViewById(R.id.btnSync);
        btnSync.setOnClickListener(v -> {
            startService(new Intent(MainActivity.this, SimulationService.class));
            Toast.makeText(this, "Synchronisation lancee (voir Logcat)",
                    Toast.LENGTH_SHORT).show();
        });

        // 2) NOTE VOCALE : permission micro d'abord, PUIS on démarre le service en foreground.
        Button btnVoiceNote = findViewById(R.id.btnVoiceNote);
        btnVoiceNote.setOnClickListener(v ->
                demanderPuisLancer(() -> demarrerServiceEnregistrement()));

        // 3) DICTER UNE TÂCHE : permission micro d'abord, PUIS on démarre AnalyseService.
        Button btnDictate = findViewById(R.id.btnDictate);
        btnDictate.setOnClickListener(v ->
                demanderPuisLancer(() ->
                        startService(new Intent(MainActivity.this, AnalyseService.class))));
    } // onCreate()

    // ////////////////////////////////////////////////////////////////////////////
    // NEW: GESTION DES PERMISSIONS (ancienne méthode, compatible avec "extends Activity")
    // (le PDF utilise registerForActivityResult, qui n'existe que dans AppCompatActivity)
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
    // On gère ici les TROIS CAS DE REFUS demandés par le TP :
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
    // (inchangé) réponse de AddTaskActivity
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
}// MainActivity