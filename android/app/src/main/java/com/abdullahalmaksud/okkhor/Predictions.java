package com.abdullahalmaksud.okkhor;

import android.content.SharedPreferences;
import java.util.LinkedHashSet;
import java.util.Set;

final class Predictions {
    private static final String KEY = "spellings";

    static String lookup(SharedPreferences prefs, String raw) {
        for (String entry : prefs.getString(KEY, "").split("\n"))
            if (entry.startsWith(raw + " ")) return entry.substring(raw.length() + 1);
        return "";
    }

    static void learn(SharedPreferences prefs, String raw, String selected) {
        if (!raw.matches("[A-Za-z]{2,24}") || !selected.matches("[\\u0980-\\u09FF‍‌]+")) return;
        Set<String> entries = new LinkedHashSet<>();
        entries.add(raw + " " + selected);
        for (String old : prefs.getString(KEY, "").split("\n")) {
            if (!old.isEmpty() && !old.startsWith(raw + " ")) entries.add(old);
            if (entries.size() >= 100) break;
        }
        prefs.edit().putString(KEY, String.join("\n", entries)).apply();
    }

    static void forget(SharedPreferences prefs) { prefs.edit().remove(KEY).apply(); }
}
