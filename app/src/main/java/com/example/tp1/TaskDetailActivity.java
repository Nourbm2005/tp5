package com.example.tp1; //hedhi li fiha getbundleextra

// ----- IMPORTS -----
import android.app.Activity;        // CHANGED: base class of every screen (was AppCompatActivity)
import android.app.AlertDialog;     // the "are you sure?" popup
import android.content.Intent;      // message used to open the edit screen
import android.os.Bundle;           // envelope of key -> value data
import android.widget.Button;       // the Close button
import android.widget.CheckBox;     // the done / undone box
import android.widget.TextView;     // a piece of text on screen
import android.widget.Toast;        // small popup message at the bottom

/**
 * TaskDetailActivity = the screen that shows ONE task.
 * Layout file: activity_task_detail.xml  (this is the one with NESTED layouts:
 * RelativeLayout > LinearLayout > RelativeLayout / LinearLayout).
 * The user can check or uncheck the task to mark it done or not done.
 * The user can also EDIT the title or DELETE the task from this screen.
 */
public class TaskDetailActivity extends Activity {   // CHANGED: extends Activity, like the course

    // The request code = a number that identifies the Edit request.
    // It comes back in onActivityResult so we know which screen answered.
    private static final int REQUEST_EDIT_TASK = 102;

    // These two are fields (declared here, outside onCreate) because
    // onActivityResult is another method and needs to use them too.
    private int index = -1;        // position of this task in the list, starting at 0 (-1 = "no task")
    private TextView tvTitle;      // shows the task name

    // Android calls onCreate automatically when this screen opens
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);             // required Android setup
        setContentView(R.layout.activity_task_detail);  // connect to the XML design

        // Find every element of the XML by its id
        tvTitle = findViewById(R.id.tvDetailTitle);             // shows the task name (field, see above)
        TextView tvNumber = findViewById(R.id.tvDetailNumber);  // shows "#3"
        TextView tvStatus = findViewById(R.id.tvStatus);        // shows "Done ✔" or "Not done"
        CheckBox cbDone = findViewById(R.id.cbDone);            // the box to check
        Button btnClose = findViewById(R.id.btnClose);          // the Close button
        Button btnEdit = findViewById(R.id.btnEdit);            // the Edit button
        Button btnDelete = findViewById(R.id.btnDelete);        // the Delete button

        // ---------- RECEIVE THE BUNDLE ----------
        // getIntent() = the Intent (delivery van) that opened this screen
        // getBundleExtra("TASK_BUNDLE") = take the Bundle (envelope) out of it
        // The key must match the one used in TaskListActivity.
        Bundle bundle = getIntent().getBundleExtra("TASK_BUNDLE");

        // Check the Bundle really arrived, otherwise the app could crash
        if (bundle != null) {
            // Read the values. The 2nd argument is a default, used if the key is missing.
            tvTitle.setText(bundle.getString("TASK_TITLE", "No title"));

            int position = bundle.getInt("TASK_POSITION", 0);   // starts at 1
            tvNumber.setText("#" + position);
            index = position - 1;                               // back to a list index (starts at 0)

            boolean done = bundle.getBoolean("TASK_DONE", false);
            cbDone.setChecked(done);   // tick the box if the task is already done
            tvStatus.setText(done ? R.string.status_done : R.string.status_not_done);
        } else {
            index = -1;   // -1 = "no task", so nothing will be saved later
        }

        // ---------- WHEN THE USER CHECKS OR UNCHECKS THE BOX ----------
        // This code is only registered now. It runs every time the box changes.
        cbDone.setOnCheckedChangeListener((buttonView, isChecked) -> {
            // Save the new state in TaskStore so other screens can see it
            // (the checks avoid a crash if the index is not valid)
            if (index >= 0 && index < TaskStore.done.size()) {
                TaskStore.done.set(index, isChecked);
            }
            // Update the status text on screen
            tvStatus.setText(isChecked ? R.string.status_done : R.string.status_not_done);
            // NEW: tell MyListActivity "something changed, please sort".
            // The answer is only delivered when this screen closes (Close button or Back),
            // and calling setResult several times is fine: the last call wins.
            setResult(RESULT_OK);
        });

        // ---------- EDIT BUTTON ----------
        // When Edit is tapped: open AddTaskActivity with the current title to pre-fill the box
        btnEdit.setOnClickListener(v -> {
            // No valid task = nothing to edit, so STOP here
            if (index < 0 || index >= TaskStore.titles.size()) return;

            // create an Intent to call AddTaskActivity
            Intent editIntent = new Intent(TaskDetailActivity.this, AddTaskActivity.class);

            // Put the current title in a Bundle (the envelope), then attach it to the Intent
            Bundle editData = new Bundle();
            editData.putString("EDIT_TITLE", TaskStore.titles.get(index));
            editIntent.putExtras(editData);

            // Open the screen AND wait for its answer. 102 comes back in onActivityResult.
            startActivityForResult(editIntent, REQUEST_EDIT_TASK);
        });

        // ---------- DELETE BUTTON ----------
        btnDelete.setOnClickListener(v -> {
            // No valid task = nothing to delete, so STOP here
            if (index < 0 || index >= TaskStore.titles.size()) return;

            // Ask "are you sure?" before deleting, because it cannot be undone
            new AlertDialog.Builder(TaskDetailActivity.this)
                    .setTitle(R.string.delete_dialog_title)       // the popup title
                    .setMessage(R.string.delete_dialog_message)   // the popup text
                    .setPositiveButton(R.string.delete_button, (dialog, which) -> {
                        // Remove the task from BOTH lists, at the same position,
                        // so titles and done/undone values stay matched
                        TaskStore.titles.remove(index);
                        if (index < TaskStore.done.size()) {
                            TaskStore.done.remove(index);
                        }
                        Toast.makeText(this, "Task deleted", Toast.LENGTH_SHORT).show();
                        finish();   // close this screen: the task no longer exists
                    })
                    .setNegativeButton(R.string.cancel_button, null)   // Cancel: do nothing, close the popup
                    .show();
        });

        // ---------- CLOSE BUTTON ----------
        // finish() closes this screen and goes back to the list.
        // The list then runs onResume() and refreshes its check marks.
        btnClose.setOnClickListener(v -> finish());
    } // onCreate()

    // ////////////////////////////////////////////////////////////////////////////
    // local listener receiving the callbacks (answers) of the other activities.
    // Android calls onActivityResult automatically when AddTaskActivity (opened for editing) finishes.
    // requestCode = the number we gave at launch (102)
    // resultCode  = RESULT_OK if the user saved, RESULT_CANCELED if the user went back
    // data        = the Intent that AddTaskActivity sent back (it carries the new title)
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);   // required: let Android do its own work first
        try {
            // Is it the answer to OUR edit request, and was it a success?
            if ((requestCode == REQUEST_EDIT_TASK) && (resultCode == Activity.RESULT_OK)) {

                // Take the Bundle out of the Intent, then read the new title (key: "TASK_TITLE")
                Bundle myResults = data.getExtras();
                String newTitle = myResults.getString("TASK_TITLE");

                // Replace the old title in the REAL list (the check avoids a crash)
                if (newTitle != null && index >= 0 && index < TaskStore.titles.size()) {
                    TaskStore.titles.set(index, newTitle);   // set = replace the item at this position
                    tvTitle.setText(newTitle);               // show the new title on this screen too
                    Toast.makeText(this, "Task updated", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            // If something went wrong (for example no data came back), show a message instead of crashing
            Toast.makeText(this, "Problèmes : " + requestCode + " " + resultCode,
                    Toast.LENGTH_SHORT).show();
        }
    }// onActivityResult
}// TaskDetailActivity