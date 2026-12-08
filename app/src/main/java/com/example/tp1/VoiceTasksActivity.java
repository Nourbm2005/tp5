package com.example.tp1;

import android.app.Activity;
import android.app.AlertDialog;           // le petit menu de choix
import android.media.MediaPlayer;         // lecteur audio
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;

/**
 * VoiceTasksActivity = l'écran des TÂCHES SONORES.
 * Layout : activity_voice_tasks.xml
 *
 * - Il affiche la liste (✔ ou ☐ + "Tâche vocale N") lue dans VoiceStore.
 * - Un appui sur une ligne ouvre un petit menu : "Écouter" ou "Marquer fait / pas fait".
 * - Pas de suppression, volontairement.
 * - Les tâches sont créées par EnregistrementService (bouton "Note vocale").
 */
public class VoiceTasksActivity extends Activity {

    private final ArrayList<String> rows = new ArrayList<>();   // ce que l'utilisateur voit
    private ArrayAdapter<String> adapter;                       // relie "rows" au ListView
    private TextView tvVoiceSummary;                            // le compteur "1 / 3 faites"
    private MediaPlayer player;                                 // le lecteur audio

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_voice_tasks);

        tvVoiceSummary = findViewById(R.id.tvVoiceSummary);
        ListView lvVoice = findViewById(R.id.lvVoice);
        Button btnVoiceClose = findViewById(R.id.btnVoiceClose);

        // Même design de ligne que tes autres listes (item_task)
        adapter = new ArrayAdapter<>(this, R.layout.item_task, R.id.tvItemTitle, rows);
        lvVoice.setAdapter(adapter);

        // Appui sur une ligne -> petit menu (position = numéro de la ligne, dès 0)
        lvVoice.setOnItemClickListener((parent, view, position, id) -> ouvrirMenu(position));

        btnVoiceClose.setOnClickListener(v -> finish());   // ferme l'écran
    }

    // onResume : chaque fois que l'écran devient visible, on redessine la liste
    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    // Reconstruit les lignes et le compteur à partir de VoiceStore
    private void refreshList() {
        rows.clear();
        int doneCount = 0;
        for (int i = 0; i < VoiceStore.paths.size(); i++) {
            boolean fait = VoiceStore.done.get(i);
            if (fait) doneCount++;
            rows.add((fait ? "✔ " : "☐ ") + "Tâche vocale " + (i + 1));
        }
        if (VoiceStore.paths.isEmpty()) {
            tvVoiceSummary.setText(R.string.voice_none);
        } else {
            tvVoiceSummary.setText(doneCount + " / " + VoiceStore.paths.size() + " faites");
        }
        adapter.notifyDataSetChanged();   // le ListView se redessine
    }

    // Menu avec 2 choix pour la tâche appuyée
    private void ouvrirMenu(int position) {
        boolean fait = VoiceStore.done.get(position);
        String[] choix = {
                "Écouter",
                fait ? "Marquer comme pas fait" : "Marquer comme fait"
        };
        new AlertDialog.Builder(this)
                .setTitle("Tâche vocale " + (position + 1))
                .setItems(choix, (dialog, which) -> {
                    if (which == 0) {
                        jouer(VoiceStore.paths.get(position));       // Écouter
                    } else {
                        VoiceStore.done.set(position, !fait);        // inverse l'état
                        refreshList();
                    }
                })
                .show();
    }

    // Joue le fichier audio avec MediaPlayer
    private void jouer(String chemin) {
        // Vérification : le fichier existe et n'est pas vide
        File f = new File(chemin);
        if (!f.exists() || f.length() == 0) {
            Toast.makeText(this, "Fichier audio vide ou introuvable", Toast.LENGTH_SHORT).show();
            return;
        }
        libererPlayer();   // arrête une lecture éventuelle
        try {
            player = new MediaPlayer();
            player.setDataSource(chemin);     // quel fichier lire
            player.prepare();                 // préparation (fichier local : rapide)
            player.setOnCompletionListener(mp -> libererPlayer());   // libère à la fin
            player.start();                   // lecture
        } catch (Exception e) {
            Toast.makeText(this, "Impossible de lire l'audio", Toast.LENGTH_SHORT).show();
            libererPlayer();
        }
    }

    // Libère le lecteur (important, sinon fuite de ressources)
    private void libererPlayer() {
        if (player != null) { player.release(); player = null; }
    }

    // Quand on quitte l'écran, on coupe le son
    @Override
    protected void onPause() {
        libererPlayer();
        super.onPause();
    }
}