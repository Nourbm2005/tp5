package com.example.tp1;

// ----- IMPORTS -----
import android.content.Intent;          // message used to open another screen
import android.os.Bundle;               // envelope of key -> value data
import android.widget.ArrayAdapter;     // turns a list of texts into rows
import android.widget.Button;
import android.widget.ListView;         // the scrollable list on screen
import android.widget.TextView;         // a piece of text on screen

import android.app.Activity;   // base class of every screen
import java.util.ArrayList;             // a list that can grow

/**
 * MyListActivity = the SUMMARY screen (counter + list of tasks).
 * Layout file: activity_my_list.xml
 * NEW: tapping a task opens TaskDetailActivity, where you can mark it done / not done.
 */
public class MyListActivity extends Activity {
    // Request code: lets onActivityResult know WHICH screen is answering
    private static final int REQ_FILTER = 1;

    // Current filter: 0 = all, 1 = done only, 2 = not done only
    private int currentFilter = 0;

    // For each visible row, the REAL index of the task in TaskStore.
    // Needed because with a filter, row 0 may be task number 5.
    private final ArrayList<Integer> visibleIndexes = new ArrayList<>();
    // The real task names (received once through the Bundle)
    private final ArrayList<String> titles = new ArrayList<>();
    // What the user sees: names with ✔ or ☐ in front
    private final ArrayList<String> rows = new ArrayList<>();

    private ArrayAdapter<String> adapter;   // connects "rows" to the ListView
    private TextView tvSummary;             // the counter text ("2 of 5 tasks done")

    // Android calls onCreate automatically when this screen opens
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);            // required Android setup
        setContentView(R.layout.activity_my_list);     // connect to the XML design

        tvSummary = findViewById(R.id.tvSummary);      // find the counter text
        ListView lvMyList = findViewById(R.id.lvMyList);   // find the list

        // ---------- RECEIVE THE BUNDLE ----------
        // Same key as in MainActivity: "LIST_BUNDLE"
        Bundle bundle = getIntent().getBundleExtra("LIST_BUNDLE");
        if (bundle != null) {
            ArrayList<String> received = bundle.getStringArrayList("TITLES");
            if (received != null) titles.addAll(received);   // keep the task names
        }

        // Plug the adapter into the list
        adapter = new ArrayAdapter<>(this, R.layout.item_task, R.id.tvItemTitle, rows);
        lvMyList.setAdapter(adapter);
        // ---------- FILTER BUTTON ----------
        // Open FilterActivity AND wait for its answer (REQ_FILTER comes back in onActivityResult)
        Button btnFilter = findViewById(R.id.btnFilter);
        btnFilter.setOnClickListener(v -> {
            Intent filterIntent = new Intent(MyListActivity.this, FilterActivity.class);
            startActivityForResult(filterIntent, REQ_FILTER);
        });

        // ---------- NEW: WHEN THE USER TAPS A TASK ----------
        // Runs only on a tap. "position" = tapped row, starting at 0.
        lvMyList.setOnItemClickListener((parent, view, position, id) -> {

            // CHANGED: row position -> real position in TaskStore
            int realIndex = visibleIndexes.get(position);

            Bundle taskBundle = new Bundle();
            taskBundle.putString("TASK_TITLE", titles.get(realIndex));
            taskBundle.putInt("TASK_POSITION", realIndex + 1);   // +1: humans count from 1
            taskBundle.putBoolean("TASK_DONE",
                    realIndex < TaskStore.done.size() && TaskStore.done.get(realIndex));

            Intent intent = new Intent(MyListActivity.this, TaskDetailActivity.class);
            intent.putExtra("TASK_BUNDLE", taskBundle);
            startActivity(intent);   // back to startActivity: the detail screen no longer needs to answer
        });
    }

    // onResume = runs every time this screen becomes visible,
    // including when the user comes back from TaskDetailActivity.
    // That is how the ✔ / ☐ and the counter refresh after a task is checked.
    // Android calls this when FilterActivity closes and sends its answer back
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        // Is it the answer to OUR request, and did the user choose something?
        if (requestCode == REQ_FILTER && resultCode == RESULT_OK && data != null) {
            currentFilter = data.getIntExtra("FILTER", 0);   // read the choice (default: all)
            refreshList();                                    // redraw with the new filter
        }
    }
    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    // Rebuild the rows and the counter using the CURRENT done/undone values
    private void refreshList() {
        titles.clear();
        titles.addAll(TaskStore.titles);
        rows.clear();
        visibleIndexes.clear();   // NEW: empty it too
        int doneCount = 0;        // counts ALL done tasks, even hidden ones

        for (int i = 0; i < titles.size(); i++) {
            boolean isDone = i < TaskStore.done.size() && TaskStore.done.get(i);
            if (isDone) doneCount++;

            // NEW: skip the task if it does not match the filter
            if (currentFilter == 1 && !isDone) continue;   // "done only": skip not done
            if (currentFilter == 2 && isDone) continue;    // "not done only": skip done

            rows.add((isDone ? "✔ " : "☐ ") + titles.get(i));
            visibleIndexes.add(i);   // remember the real index of this row
        }

        if (titles.isEmpty()) {
            tvSummary.setText(R.string.no_tasks_yet);
        } else {
            tvSummary.setText(doneCount + " of " + titles.size() + " tasks done");
        }

        adapter.notifyDataSetChanged();
    }
}