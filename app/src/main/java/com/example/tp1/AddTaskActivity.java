package com.example.tp1;

// ----- IMPORTS -----
import android.app.Activity;        // CHANGED: base class of every screen (was AppCompatActivity)
import android.content.Intent;      // used to send the answer back
import android.os.Bundle;           // data saved between screen recreations (used by onCreate)
import android.widget.Button;       // the Save button
import android.widget.EditText;     // the box where the user types
import android.widget.TextView;     // a piece of text on screen (the screen title)
import android.widget.Toast;        // small popup message

/**
 * AddTaskActivity = the screen where the user types a new task.
 * Layout file: activity_add_task.xml
 * It does NOT save the task itself: it sends the title BACK to MainActivity.
 * It is also reused to EDIT a task. In that case the caller sends the
 * current title under the key "EDIT_TITLE" and the box is pre-filled with it.
 */
public class AddTaskActivity extends Activity {   // CHANGED: extends Activity, like the course

    // Android calls onCreate automatically when this screen opens
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);            // required Android setup
        setContentView(R.layout.activity_add_task);    // connect to the XML design

        // Find the elements of the XML by their ids
        EditText etTaskTitle = findViewById(R.id.etTaskTitle);   // the text box
        Button btnSaveTask = findViewById(R.id.btnSaveTask);     // the Save button
        TextView tvAddTaskTitle = findViewById(R.id.tvAddTaskTitle);   // the screen title at the top

        // ---------- EDIT MODE ----------
        // If someone sent "EDIT_TITLE", we are editing. If nothing was sent, getStringExtra
        // returns null and the screen works exactly as before (adding a new task).
        String editTitle = getIntent().getStringExtra("EDIT_TITLE");
        if (editTitle != null) {
            etTaskTitle.setText(editTitle);                  // pre-fill the box with the old title
            etTaskTitle.setSelection(editTitle.length());    // put the cursor at the end of the text
            tvAddTaskTitle.setText(R.string.edit_task_title);   // change the screen title to "Modifier la tâche"
        }

        // The code inside runs ONLY when the user taps Save
        btnSaveTask.setOnClickListener(v -> {

            // Read the text and remove spaces at the start and the end
            String taskTitle = etTaskTitle.getText().toString().trim();

            // If nothing was typed: warn the user and STOP (return = leave this code)
            if (taskTitle.isEmpty()) {
                Toast.makeText(this, "Please enter a task title", Toast.LENGTH_SHORT).show();
                return;
            }

            // Prepare the answer: a new Intent that only carries data back
            Bundle bundle = new Bundle();
            bundle.putString("TASK_TITLE", taskTitle);   // title goes INTO the bundle

            Intent resultIntent = new Intent();
            resultIntent.putExtras(bundle);              // bundle goes INTO the intent
            // By using putExtra(), you can pass some information to the activity you are intending to start

            // Say "everything went fine" and attach the answer
            setResult(RESULT_OK, resultIntent);

            // Close this screen. Android goes back to MainActivity,
            // and onActivityResult there receives resultIntent.
            finish();
        });
    }
}