package com.example.studyreminder;

import android.app.Activity;
import android.app.NotificationManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class AlarmActivity extends Activity {
    private int shown;

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("screen", shown);
    }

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
        // Two screens that take turns.
        int screen = b != null ? b.getInt("screen")
                : Scheduler.prefs(this).getInt("screen", 0);
        if (b == null) Scheduler.prefs(this).edit().putInt("screen", 1 - screen).apply();
        shown = screen;
        String[] emoji = {"🚗", "🔬"};
        String[] message = {"Pehle padhai,\nphir Jaguar!", "Study hard,\nfuture scientist!"};
        int[][] colors = {{0xFF004D40, 0xFF000000}, {0xFF311B92, 0xFF0D47A1}};
        root.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, colors[screen]));
        root.setFitsSystemWindows(true);

        TextView icon = new TextView(this);
        icon.setText(emoji[screen]);
        icon.setTextSize(96);
        icon.setGravity(Gravity.CENTER);
        root.addView(icon, -1, -2);

        TextView title = new TextView(this);
        title.setText(message[screen]);
        title.setTextSize(36);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 48, 0, 96);
        root.addView(title, -1, -2);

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
