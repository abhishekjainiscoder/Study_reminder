package com.example.studyreminder;

import android.app.Activity;
import android.app.NotificationManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class AlarmActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(64, 64, 64, 64);
        root.setBackgroundColor(Color.rgb(26, 35, 126));
        root.setFitsSystemWindows(true);

        TextView title = new TextView(this);
        title.setText("📚\nTime to study!");
        title.setTextSize(40);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 80);
        root.addView(title);

        Button ok = new Button(this);
        ok.setText("Start studying");
        ok.setOnClickListener(v -> close());
        root.addView(ok, -1, -2);

        Button snooze = new Button(this);
        snooze.setText("Snooze 5 minutes");
        snooze.setOnClickListener(v -> {
            Scheduler.setAt(this, Scheduler.SNOOZE, System.currentTimeMillis() + 5 * 60 * 1000);
            close();
        });
        root.addView(snooze, -1, -2);
        setContentView(root);
    }

    private void close() {
        getSystemService(NotificationManager.class).cancel(1);
        finishAndRemoveTask();
    }
}
