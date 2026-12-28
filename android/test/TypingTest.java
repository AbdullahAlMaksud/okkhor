package com.abdullahalmaksud.okkhor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.regex.Pattern;

public class TypingTest {
    private static int failures;

    private static void check(String input, String expected, String actual) {
        if (!expected.equals(actual)) {
            System.err.println(input + " expected " + expected + " got " + actual);
            failures++;
        }
    }

    private static void checkLayouts() {
        for (int mask = 1; mask <= Layouts.ALL; mask++) {
            Layouts list = new Layouts(mask, -1, -1);
            int visited = 0;
            int first = list.current;
            for (int id = 0; id < Layouts.NAMES.length; id++) {
                if ((mask & (1 << id)) == 0) {
                    if (list.select(id) != list) throw new AssertionError("Disabled layout selected");
                    continue;
                }
                if (list.current != id) throw new AssertionError("Swipe order " + mask);
                visited |= 1 << id;
                int next = list.step(id, true);
                if (list.step(next, false) != id) throw new AssertionError("Reverse swipe " + mask);
                Layouts removed = list.toggle(id);
                if (removed.current != next || (list.count() == 1 ? removed != list : removed.active(id)))
                    throw new AssertionError("Disable current " + mask);
                list = list.select(next);
                if (!list.active(list.previous) || list.previous == Layouts.ENGLISH && list.count() > 1)
                    throw new AssertionError("Bad return shortcut " + mask);
            }
            if (visited != mask || first != list.current) throw new AssertionError("Wrap " + mask);
        }
        System.out.println("Layout swipe combinations passed: " + Layouts.ALL);
    }

    private static void checkSpacing() {
        int[][] cases = {
            // navigation, mandatory gesture area, minimum, already reserved, user gap, expected
            {48, 48, 48, 0, 0, 48},   // full bleed
            {0, 0, 48, 0, 0, 48},     // gesture handle with no reported inset
            {0, 60, 48, 0, 0, 60},
            {48, 60, 48, 32, 0, 28},  // partially consumed
            {96, 0, 48, 96, 0, 0},    // three buttons
            {0, 0, 48, 96, 0, 0},     // decor already fitted
            {0, 0, 0, 0, 0, 0},       // legacy or side bar
            {48, 48, 48, 48, 20, 20},
            {48, 48, 48, -15, 20, 68}
        };
        for (int[] c : cases) {
            int result = KeyboardSpacing.bottom(c[0], c[1], c[2], c[3], c[4]);
            if (result != c[5]) throw new AssertionError("Keyboard gap " + result + " expected " + c[5]);
        }
        System.out.println("Navigation spacing cases passed: " + cases.length);
    }

    public static void main(String[] args) throws Exception {
        if (KeyboardSize.height(84, 720, 0, 6, false) != 84 ||
                KeyboardSize.height(60, 400, 0, 5, true) != 60 ||
                KeyboardSize.height(84, 640, 48, 8, false) * 8 > 640 - 128 - 48)
            throw new AssertionError("Adaptive keyboard height");
        checkSpacing();
        checkLayouts();
        Typing.Assets files = name -> Files.newInputStream(Path.of("app/build/generated/keyboard", name));
        Typing typing = new Typing(files);
        String upstream = Files.readString(Path.of("../engine/tests/upstream.rs"));
        var examples = Pattern.compile("assert_eq!\\(\\s*\"([^\"]*)\",\\s*p.convert\\(\"([^\"]*)\"\\)").matcher(upstream);
        int count = 0;
        while (examples.find()) {
            // Okkhor's double comma deliberately inserts a joinable virama.
            check(examples.group(2), examples.group(1).replace("্‌", "্"), typing.convert(examples.group(2)));
            count++;
        }
        if (count < 419) throw new AssertionError("Missing cases");
        for (String[] pair : new String[][] {
                {"gfmd", "আমি"}, {"hfQVfG", "বাংলা।"}, {"jgjjgNAjjzjZ", "ক্কক্ষর্কক্রক্য"},
                {"jdjcjxjX", "কিকেকোকৌ"}, {"gfgdgDgsgSgagcgCgxgX", "আইঈউঊঋএঐওঔ"},
                {"gg", "্"}, {"gGg-g<g>g+", "॥÷≤≥≠"}}) {
            StringBuilder value = new StringBuilder();
            for (char c : pair[0].toCharArray()) value.append(typing.national(String.valueOf(c)));
            check(pair[0], pair[1], value.toString());
        }
        typing.national("g");
        check("pending", "আ", typing.label("f"));
        typing.cancel();
        check("cancel", "া", typing.label("f"));
        Ingit ingit = new Ingit(files);
        check("bang", "[বাংলা, বাংলাদেশ, বাঙালি, বাংলার, বাংলায়]", ingit.suggest("bang").toString());
        if (!ingit.suggest("hobe").contains("হবে") || !ingit.suggest("shikkha").contains("শিক্ষা"))
            throw new AssertionError("Ingit");
        var emoji = new HashSet<String>();
        for (String line : Files.readAllLines(Path.of("app/src/main/assets/emoji.tsv"))) {
            String[] row = line.split("\t");
            for (int i = 2; i < row.length; i++) emoji.add(row[i]);
        }
        if (emoji.size() != 3953 || !emoji.contains("🇧🇩") || !emoji.contains("👩🏽‍💻"))
            throw new AssertionError("Emoji");
        var faces = new HashSet<String>();
        int ascii = 0;
        for (String line : Files.readAllLines(Path.of("app/src/main/assets/faces.tsv"))) {
            String[] row = line.split("\t");
            for (int i = 2; i < row.length; i++) {
                if (row[i].isBlank() || !faces.add(row[i])) throw new AssertionError(row[i]);
                if (row[0].equals("ASCII")) {
                    if (!row[i].matches("[ -~]+")) throw new AssertionError(row[i]);
                    ascii++;
                }
            }
        }
        if (ascii < 234 || faces.size() - ascii < 108) throw new AssertionError("Missing faces");
        System.out.println(ascii + " ASCII and " + (faces.size() - ascii) + " kaomoji passed.");
        check("আমি", "বাংলা", Phrases.after("আমি")[0]);
        check("English", "morning", Phrases.after("Good")[0]);
        check("unknown", "0", Integer.toString(Phrases.after("unknown").length));
        check("flag", "🇧🇩", Phrases.emoji("Bangla"));
        check("heart", "❤️", Phrases.emoji("ভালোবাসি"));
        if (failures > 0) throw new AssertionError(failures);
        System.out.println(count + " phonetic cases, National, Ingit and " + emoji.size() + " emoji entries passed.");
    }
}
