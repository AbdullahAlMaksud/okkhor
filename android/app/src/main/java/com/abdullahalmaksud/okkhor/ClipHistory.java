package com.abdullahalmaksud.okkhor;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

// RAM only. Never coerce URI clips into text or expose protected previews.
final class ClipHistory {
    private static final Handler timer = new Handler(Looper.getMainLooper());
    private static final List<Entry> items = new ArrayList<>();
    private static final long TTL = 600_000;
    private static final Runnable prune = ClipHistory::expire;
    private static final class Entry {
        final String text;
        final long until = SystemClock.elapsedRealtime() + TTL;
        Entry(String value) { text = value; }
    }

    static String current(ClipboardManager manager) {
        try {
            ClipData data = manager.getPrimaryClip();
            if (data == null || data.getItemCount() == 0) return null;
            var extras = data.getDescription().getExtras();
            if (extras != null && extras.getBoolean("android.content.extra.IS_SENSITIVE")) return null;
            CharSequence value = data.getItemAt(0).getText();
            return value == null || value.length() == 0 || value.length() > 2048 ? null : value.toString();
        } catch (SecurityException unavailable) {
            return null;
        }
    }

    static void remember(ClipboardManager manager) {
        String value = current(manager);
        if (value == null) return;
        items.removeIf(e -> value.equals(e.text));
        items.add(0, new Entry(value));
        if (items.size() > 10) items.remove(10);
        expire();
    }

    static List<String> recent() {
        expire();
        List<String> result = new ArrayList<>();
        for (Entry entry : items) result.add(entry.text);
        return result;
    }

    static void clear() {
        items.clear();
        timer.removeCallbacks(prune);
    }

    private static void expire() {
        timer.removeCallbacks(prune);
        long now = SystemClock.elapsedRealtime();
        items.removeIf(e -> e.until <= now);
        if (!items.isEmpty()) timer.postDelayed(prune, items.get(items.size() - 1).until - now);
    }
}
