package com.example.tp1;

import android.app.Activity;        // base class of every screen
import android.content.Intent;      // carries the answer back
import android.os.Bundle;           // envelope of key -> value data
import android.widget.Button;       // the three choice buttons

/**
 * FilterActivity = the screen where the user chooses the filter.
 * Layout file: activity_filter.xml
 * It sends the choice back to MyListActivity with setResult.
 */
public class FilterActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_filter);

        Button btnAll = findViewById(R.id.btnAll);
        Button btnDone = findViewById(R.id.btnDone);
        Button btnNotDone = findViewById(R.id.btnNotDone);

        // 0 = all, 1 = done only, 2 = not done only
        btnAll.setOnClickListener(v -> sendAnswer(0));
        btnDone.setOnClickListener(v -> sendAnswer(1));
        btnNotDone.setOnClickListener(v -> sendAnswer(2));
    }

    // Put the choice in an Intent, set the result to OK, and close this screen
    private void sendAnswer(int filter) {
        Intent answer = new Intent();
        Bundle result = new Bundle();
        result.putInt("FILTER", filter);
        answer.putExtras(result);
        setResult(RESULT_OK, answer);   // the answer MyListActivity is waiting for
        finish();
    }
}