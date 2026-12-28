package com.abdullahalmaksud.okkhor;

// Stable IDs also define the swipe order shown in Settings.
final class Layouts {
    static final int PHONETIC = 0, NATIONAL = 1, ALPHABET = 2, PROBHAT = 3, ENGLISH = 4, ARABIC = 5, CHAKMA = 6;
    static final String[] NAMES = {"ফোনেটিক", "জাতীয়", "বর্ণক্রম", "প্রভাত", "English", "العربية", "চাকমা"};
    static final int DEFAULT = (1 << (ENGLISH + 1)) - 1;
    static final int ALL = (1 << NAMES.length) - 1;
    final int mask, current, previous;

    Layouts(int enabled, int selected, int previous) {
        mask = (enabled & ALL) == 0 ? DEFAULT : enabled & ALL;
        current = active(selected) ? selected : Integer.numberOfTrailingZeros(mask);
        // Keep the EN shortcut reversible, including for the optional scripts.
        int other = mask & ~(1 << ENGLISH);
        this.previous = current != ENGLISH ? current :
                active(previous) && previous != ENGLISH ? previous :
                other == 0 ? ENGLISH : Integer.numberOfTrailingZeros(other);
    }

    boolean active(int id) {
        return id >= 0 && id < NAMES.length && (mask & (1 << id)) != 0;
    }

    int count() { return Integer.bitCount(mask); }

    int step(int from, boolean right) {
        int n = NAMES.length;
        for (int i = 1; i <= n; i++) {
            int id = (from + n + (right ? i : -i)) % n;
            if (active(id)) return id;
        }
        return current;
    }

    Layouts toggle(int id) {
        if (active(id) && count() == 1) return this;
        return new Layouts(mask ^ (1 << id), id == current ? step(id, true) : current, previous);
    }

    Layouts select(int id) {
        return active(id) ? new Layouts(mask, id, previous) : this;
    }
}
