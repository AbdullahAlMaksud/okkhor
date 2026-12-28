package com.abdullahalmaksud.okkhor;

import android.content.SharedPreferences;

enum HoldShortcut {
    COPY('c', android.R.id.copy, R.string.hold_copy, "copyHold", 6),
    PASTE('v', android.R.id.paste, R.string.hold_paste, "pasteHold", 4);

    // Store half-second steps so both the settings slider and the timer use exact integers.
    static final int MIN = 1, MAX = 10, STEP_MS = 500;
    final char letter;
    final int action, title, defaultSteps;
    final String enabled, duration;

    HoldShortcut(char letter, int action, int title, String key, int defaultSteps) {
        this.letter = letter;
        this.action = action;
        this.title = title;
        this.defaultSteps = defaultSteps;
        enabled = key;
        duration = key + "Steps";
    }

    int delay(SharedPreferences prefs) {
        int steps = prefs.getInt(duration, defaultSteps);
        return STEP_MS * Math.max(MIN, Math.min(MAX, steps));
    }
}
