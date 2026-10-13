package com.example.tp1;

// ----- IMPORTS: tools we bring in from Android / Java -----
import android.app.Activity;        // CHANGED: base class of every screen (was AppCompatActivity)
import android.content.Intent;      // message used to open another screen
import android.os.Bundle;           // envelope of key -> value data
import android.widget.Button;       // a normal button
import android.widget.Toast;        // small popup message at the bottom

import com.google.android.material.floatingactionbutton.FloatingActionButton; // the round "+" button

import java.util.ArrayList;         // a list that can grow

/**
 * MainActivity = the HOME screen.
 * It owns the list of task titles and opens the other screens.
 * Layout file: activity_main.xml
 */
public class MainActivity extends Activity {   // CHANGED: extends Activity, like the course

    // The request code = a number that identifies WHICH screen we are waiting for.
    // When the answer comes back in onActivityResult, we compare it to this number.
    private static final int REQUEST_ADD_TASK = 101;

    // All the task titles.
    // It is the SAME list as TaskStore.titles (not a separate copy),
    // so every screen sees the same titles (needed for delete and edit).
    // "final" = the list is never replaced, we only add items inside it.
    private final ArrayList<String> taskList = TaskStore.titles;

    // onCreate = Android calls it automatically when this screen is created.
    // It is the place to set everything up.
    @Override
    protected void onCreate(Bundle savedInstanceState) { //Bundle savedInstanceState: a small package of saved data
        super.onCreate(savedInstanceState);            // required: lets Android do its own setup
        setContentView(R.layout.activity_main);        // connect this Java file to its XML design

        // ---------- PART 2: the round "+" button ----------
        // findViewById = find the element in the XML by its id, to control it from Java
        FloatingActionButton fabAddTask = findViewById(R.id.fabAddTask);

        // When "+" is tapped: open AddTaskActivity AND wait for its answer
        fabAddTask.setOnClickListener(v -> {
            // create an Intent to call AddTaskActivity
            Intent intent = new Intent(MainActivity.this, AddTaskActivity.class);
            // startActivityForResult = open the screen and tell this Activity to wait for the answer.
            // The 2nd argument is the request code (101): it comes back in onActivityResult.
            startActivityForResult(intent, REQUEST_ADD_TASK);
        });

        // ---------- PART 3: the "See my list" button ----------
        Button btnSeeList = findViewById(R.id.btnSeeList);

        btnSeeList.setOnClickListener(v -> {
            // A Bundle can carry an array of true/false, so we copy the
            // done/undone values from TaskStore into a boolean[] array.
            boolean[] flags = new boolean[taskList.size()];
            for (int i = 0; i < flags.length; i++) {
                // The "i < size" check avoids a crash if the two lists differ in size
                flags[i] = i < TaskStore.done.size() && TaskStore.done.get(i);
            }

            // Fill the Bundle (the envelope)
            Bundle listBundle = new Bundle();
            listBundle.putStringArrayList("TITLES", taskList);   // all the titles
            listBundle.putBooleanArray("DONE", flags);           // done/undone of each task

            // Put the Bundle in the Intent (the delivery van) and open MyListActivity
            Intent intent = new Intent(MainActivity.this, MyListActivity.class);
            intent.putExtra("LIST_BUNDLE", listBundle);
            startActivity(intent);
        });
    } // onCreate()

    // ////////////////////////////////////////////////////////////////////////////
    // local listener receiving the callbacks (answers) of the other activities.
    // Android calls onActivityResult automatically when a screen opened with
    // startActivityForResult finishes (here: when AddTaskActivity calls finish()).
    // requestCode = the number we gave at launch (101)
    // resultCode  = RESULT_OK if it went fine, RESULT_CANCELED if the user went back
    // data        = the Intent that AddTaskActivity sent back (it carries the title)
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);   // required: let Android do its own work first
        try {
            // Is it the answer to OUR request, and was it a success?
            if ((requestCode == REQUEST_ADD_TASK) && (resultCode == Activity.RESULT_OK)) {

                // Take the Bundle out of the Intent, then read the title
                // sent by AddTaskActivity (same key: "TASK_TITLE")
                Bundle myResults = data.getExtras();
                String taskTitle = myResults.getString("TASK_TITLE");

                taskList.add(taskTitle);        // save the title in the list
                TaskStore.done.add(false);      // a new task starts as "not done"

                Toast.makeText(this, "Task added: " + taskTitle, Toast.LENGTH_SHORT).show();

                // Open the list screen and give it all the titles
                Bundle bundle = new Bundle();
                bundle.putStringArrayList("TASK_LIST", taskList);

                Intent listIntent = new Intent(MainActivity.this, TaskListActivity.class);
                listIntent.putExtras(bundle); //putextras khater tableau
                startActivity(listIntent); //here it starts the ney activity which is tasklistactovity handing the bundle
            }
        } catch (Exception e) {
            // If something went wrong (for example no data came back), show a message instead of crashing
            Toast.makeText(this, "Problèmes : " + requestCode + " " + resultCode,
                    Toast.LENGTH_SHORT).show();
        }
    }// onActivityResult
}// MainActivity