package com.example.tp1;

import android.content.Context;                 // NOUVEAU : pour trouver le dossier privé de l'app

import java.io.BufferedReader;                  // NOUVEAU : lire un fichier texte
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * TaskStore = a small "memory box" shared by the whole app.
 *
 * It is NOT a screen:
 *   - no XML layout
 *   - not declared in AndroidManifest.xml
 * It is just a normal Java class that holds data.
 *
 * NOUVEAU : la méthode charger() relit le fichier écrit par SimulationService,
 * pour retrouver les tâches après la fermeture de l'application.
 */
public class TaskStore {

    // This list remembers if each task is done (true) or not done (false).
    //   done.get(0) -> is task number 1 done?
    // Same order as the list of titles.
    // "static" -> belongs to the class itself, so every screen can use it directly.
    // "final"  -> the list itself is never replaced, but we can change items inside it.
    // It only lives in memory: closing the app erases it (sauf si on a synchronisé).
    public static final ArrayList<Boolean> done = new ArrayList<>();

    // The REAL list of task titles, shared by the whole app.
    // Same order as "done": titles.get(0) goes with done.get(0), and so on.
    public static final ArrayList<String> titles = new ArrayList<>();

    // ---------- NOUVEAU : recharger les tâches sauvegardées ----------
    // Appelée par MainActivity.onCreate() au lancement de l'app.
    // Format du fichier : une tâche par ligne. 1er caractère = 1 (faite) ou 0 (pas faite),
    // le reste de la ligne = le titre. Ce format est écrit par SimulationService.sauvegarder().
    public static void charger(Context context) {
        File fichier = new File(context.getFilesDir(), "taches_sauvegarde.txt");
        if (!fichier.exists()) return;   // rien n'a été sauvegardé : on ne fait rien

        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream(fichier), StandardCharsets.UTF_8))) {
            String ligne;
            while ((ligne = r.readLine()) != null) {
                if (ligne.length() < 2) continue;        // ligne invalide : on saute
                done.add(ligne.charAt(0) == '1');        // 1er caractère = fait ou pas
                titles.add(ligne.substring(1));          // le reste = le titre
            }
        } catch (Exception e) {
            // fichier illisible : on ignore, l'app démarre avec ce qui a été lu
        }
    }
}