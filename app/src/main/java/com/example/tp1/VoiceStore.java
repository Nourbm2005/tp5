package com.example.tp1;

import java.util.ArrayList;

/**
 * VoiceStore = la mémoire des TÂCHES SONORES (comme TaskStore, mais séparée).
 *
 * Chaque tâche sonore = un fichier audio + un état fait / pas fait.
 * Les deux listes ont le même ordre : paths.get(0) va avec done.get(0).
 * Comme on ne supprime jamais, elles restent toujours alignées.
 *
 * Elle est remplie par EnregistrementService (méthode ajouter)
 * et lue par VoiceTasksActivity.
 * Elle ne vit qu'en mémoire : fermer l'app l'efface (comme TaskStore).
 */
public class VoiceStore {

    public static final ArrayList<String> paths = new ArrayList<>();   // chemin de chaque fichier audio
    public static final ArrayList<Boolean> done = new ArrayList<>();   // fait ou pas

    // Ajoute une tâche sonore : appelée par EnregistrementService après les 15 s
    public static void ajouter(String cheminAudio) {
        paths.add(cheminAudio);
        done.add(false);   // une nouvelle tâche commence "pas faite"
    }
}