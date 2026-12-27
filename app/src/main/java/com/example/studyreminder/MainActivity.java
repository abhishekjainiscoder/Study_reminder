package com.example.studyreminder;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.DateFormat;
import java.util.Date;

public class MainActivity extends Activity {
    private LinearLayout root;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);

        status = text("");
        status.setTextSize(20);

        text("Study hours: from (0-23)");
        NumberPicker start = picker("start", 8);
        text("Until (same as 'from' = all day)");
        NumberPicker end = picker("end", 22);

        button("Start hourly reminders", () -> {
            Scheduler.prefs(this).edit().putInt("start", start.getValue())
                    .putInt("end", end.getValue()).apply();
            Scheduler.schedule(this, System.currentTimeMillis() + Scheduler.HOUR);
            refresh();
        });
        button("Stop reminders", () -> {
            Scheduler.stop(this);
            refresh();
        });
        button("Test popup in 10 seconds", () -> {
            Scheduler.setAt(this, Scheduler.TEST, System.currentTimeMillis() + 10_000);
            Toast.makeText(this, "Lock the phone or switch apps", Toast.LENGTH_LONG).show();
        });

        text("Allow these once so the popup can appear:");
        button("1. Display over other apps", () -> open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        if (Build.VERSION.SDK_INT >= 34
                && !getSystemService(NotificationManager.class).canUseFullScreenIntent()) {
            button("2. Full-screen notifications",
                    () -> open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        long next = Scheduler.prefs(this).getLong("next", 0);
        status.setText(next == 0 ? "Reminders are OFF" : "Next reminder: "
                + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(next)));
    }

    private void open(String action) {
        startActivity(new Intent(action, Uri.parse("package:" + getPackageName())));
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setPadding(0, 24, 0, 8);
        root.addView(t);
        return t;
    }

    private NumberPicker picker(String key, int fallback) {
        NumberPicker n = new NumberPicker(this);
        n.setMinValue(0);
        n.setMaxValue(23);
        n.setValue(Scheduler.prefs(this).getInt(key, fallback));
        root.addView(n);
        return n;
    }

    private void button(String label, Runnable action) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setOnClickListener(v -> action.run());
        root.addView(btn);
    }
}
