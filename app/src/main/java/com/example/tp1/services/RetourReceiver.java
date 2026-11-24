package com.example.tp1.services;

// ----- IMPORTS -----
import android.content.BroadcastReceiver;   // classe de base d'un récepteur
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import com.example.tp1.TaskStore;            // la mémoire partagée de l'app

/**
 * RetourReceiver = le RÉCEPTEUR du broadcast envoyé par AnalyseService.
 *
 * CE QU'IL FAIT :
 *   1. Android l'appelle (onReceive) quand AnalyseService diffuse ACTION_PREFERENCES.
 *   2. Il lit la phrase dictée ("texte") et ajoute une NOUVELLE TÂCHE dans TaskStore
 *      (titles + done, toujours ensemble pour rester alignés).
 *   3. Il affiche un Toast avec la phrase et les catégories détectées (musique, sport...).
 *
 * La tâche apparaît dans les listes quand on ouvre/retourne sur TaskListActivity
 * ou MyListActivity (elles relisent TaskStore dans onResume).
 *
 * MANIFEST : <receiver android:name=".services.RetourReceiver" android:exported="false">
 *            avec un <intent-filter> dont l'action est EXACTEMENT
 *            "com.example.PREFERENCES_ANALYSEES".
 */
public class RetourReceiver extends BroadcastReceiver {

    private static final String TAG = "RetourReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        // Sécurité : on vérifie que c'est bien notre annonce
        if (intent == null
                || !AnalyseService.ACTION_PREFERENCES.equals(intent.getAction())) {
            return;
        }

        Bundle extras = intent.getExtras();
        if (extras == null || extras.isEmpty()) {
            Log.d(TAG, "Broadcast recu sans donnees");
            return;
        }

        // ---------- 1) AJOUTER LA TÂCHE ----------
        String texte = extras.getString("texte");
        if (texte != null && !texte.trim().isEmpty()) {
            texte = texte.trim();
            // Première lettre en majuscule : "acheter du lait" -> "Acheter du lait"
            texte = texte.substring(0, 1).toUpperCase() + texte.substring(1);

            TaskStore.titles.add(texte);   // nouveau titre
            TaskStore.done.add(false);     // nouvelle tâche = "pas faite"
        }

        // ---------- 2) CONSTRUIRE LE MESSAGE (texte + catégories détectées) ----------
        StringBuilder sb = new StringBuilder();
        for (String key : extras.keySet()) {
            if (!"texte".equals(key)) {                 // les autres clés = catégories
                sb.append(key).append(" ");
            }
        }
        String categories = sb.toString().trim();
        Log.d(TAG, "Tache dictee : " + texte + " | categories : " + categories);

        Toast.makeText(context,
                "Tache ajoutee : " + texte
                        + (categories.isEmpty() ? "" : "\nCategories : " + categories),
                Toast.LENGTH_LONG).show();
    }
}