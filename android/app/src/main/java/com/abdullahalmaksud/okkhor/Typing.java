package com.abdullahalmaksud.okkhor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;

// Context rules follow docs/phonetic.js, adapted from okkhor 0.10 (MIT).
final class Typing {
    interface Assets { InputStream open(String name) throws IOException; }

    private final Map<String, String> patterns, national, afterG;
    private int longest;
    private boolean pending;

    Typing(Assets assets) throws IOException {
        patterns = load(assets, "phonetic");
        national = load(assets, "keys");
        afterG = load(assets, "afterG");
        for (String key : patterns.keySet()) longest = Math.max(longest, key.length());
    }

    private static Map<String, String> load(Assets assets, String name) throws IOException {
        Map<String, String> result = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(assets.open(name + ".tsv"), UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int split = line.indexOf('\t');
                result.put(line.substring(0, split), line.substring(split + 1));
            }
        }
        return result;
    }

    boolean isPending() { return pending; }
    void cancel() { pending = false; }
    String label(String key) {
        if (pending && afterG.containsKey(key)) return afterG.get(key);
        return national.getOrDefault(key, key);
    }

    String national(String key) {
        String value = label(key);
        if (pending) {
            pending = false;
            return afterG.containsKey(key) || key.equals("g") ? value : "্" + value;
        }
        pending = key.equals("g");
        return pending ? "" : value;
    }

    String convert(String raw) {
        StringBuilder text = new StringBuilder(raw);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 'A' && c <= 'Z' && "OIUDGJNRSTYZ".indexOf(c) < 0)
                text.setCharAt(i, Character.toLowerCase(c));
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length();) {
            int end = Math.min(text.length(), i + longest);
            while (end > i && !patterns.containsKey(text.substring(i, end))) end--;
            if (end == i) {
                result.append(text.charAt(i++));
            } else {
                char prev = i == 0 ? ' ' : text.charAt(i - 1);
                char next = end == text.length() ? ' ' : text.charAt(end);
                result.append(replace(text.substring(i, end), prev, next));
                i = end;
            }
        }
        return result.toString();
    }

    private static boolean letter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }
    private static boolean vowel(char c) { return "aeiouAEIOU".indexOf(c) >= 0; }

    private String replace(String key, char prev, char next) {
        boolean start = !letter(prev);
        boolean consonant = !start && !vowel(prev);
        if (!consonant) {
            switch (key) {
                case "OI": return "ঐ";
                case "OU": return "ঔ";
                case "O": return "ও";
                case "rri": return "ঋ";
                case "oo": case "u": return "উ";
                case "i": return "ই";
                case "ee": case "I": return "ঈ";
                case "U": return "ঊ";
                case "e": return "এ";
                case "o": return start || prev == 'o' ? "অ" : "ও";
                case "a": return start || prev == 'a' ? "আ" : "য়া";
                case "y": return start ? "ইয়" : "য়";
            }
        }
        switch (key) {
            case ".": if (Character.isDigit(next)) return "."; break;
            case "x": if (start) return "এক্স"; break;
            case "w":
                if (start && vowel(next)) return "ওয়";
                if (consonant) return "্ব";
                break;
            case "rr":
                if (!consonant && letter(next) && !vowel(next) && next != 'r') return "র্";
                if (consonant && prev != 'r') return "্রর";
                break;
            case "r":
                if (consonant && "rywxZ".indexOf(prev) < 0) return "্র";
                break;
            case "ry": case "rZ":
                if (consonant && "rywx".indexOf(prev) < 0) return "্র্য";
                break;
        }
        return patterns.get(key);
    }
}
