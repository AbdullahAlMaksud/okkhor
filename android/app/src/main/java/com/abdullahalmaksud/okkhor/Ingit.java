package com.abdullahalmaksud.okkhor;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Ingit {
    private final int[] offsets;
    private final byte[] entries;
    private final List<String[]> common = new ArrayList<>();

    Ingit(Typing.Assets assets) throws IOException {
        try (DataInputStream in = new DataInputStream(assets.open("dictionary.dat"))) {
            int count = in.readInt();
            entries = new byte[in.readInt()];
            byte[] lengths = new byte[count];
            in.readFully(lengths);
            offsets = new int[count + 1];
            for (int i = 0; i < count; i++)
                offsets[i + 1] = offsets[i] + (lengths[i] & 255);
            in.readFully(entries);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(assets.open("common.txt"), UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] pair = line.split(" ");
                pair[0] = fold(pair[0]);
                common.add(pair);
            }
        }
    }

    private String word(int start, int end) {
        char[] chars = new char[end - start];
        for (int i = start; i < end; i++) chars[i - start] = (char) (0x980 + entries[i]);
        return new String(chars);
    }

    private static String fold(String input) {
        return input.toLowerCase(Locale.ROOT).replace("chh", "ch").replace("sh", "s")
                .replace("bh", "v").replace("ph", "f").replace("ee", "i")
                .replace("oo", "u").replace("aa", "a");
    }

    private int compare(int row, int length, String key) {
        int pos = offsets[row];
        int diff = entries[pos] - length;
        for (int i = 0; diff == 0 && i < key.length(); i++)
            diff = entries[pos + i + 1] - key.charAt(i);
        return diff;
    }

    // Same ordering as ingit/src/lib.rs: exact, frequent prefixes, shortest completions.
    Set<String> suggest(String raw) {
        Set<String> result = new LinkedHashSet<>(), frequent = new LinkedHashSet<>();
        if (raw.length() < 2 || raw.length() > 24) return result;
        for (int i = 0; i < raw.length(); i++)
            if (!Character.isLetter(raw.charAt(i))) return result;
        String key = fold(raw);
        for (String[] pair : common) {
            if (pair[0].equals(key)) result.add(pair[1]);
            else if (pair[0].startsWith(key)) frequent.add(pair[1]);
        }
        int count = offsets.length - 1;
        for (int len = key.length(); len <= key.length() + 12 && result.size() < 5; len++) {
            if (len == key.length() + 1) {
                for (String word : frequent) {
                    result.add(word);
                    if (result.size() == 5) return result;
                }
            }
            int lo = 0, hi = count;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (compare(mid, len, key) < 0) lo = mid + 1;
                else hi = mid;
            }
            while (lo < count && result.size() < 5 && compare(lo, len, key) == 0) {
                result.add(word(offsets[lo] + len + 2, offsets[lo + 1]));
                lo++;
            }
        }
        return result;
    }
}
