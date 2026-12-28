package com.abdullahalmaksud.okkhor;

import java.util.Locale;

final class Phrases {
    // Small, deterministic phrase table. The preceding word comes from the editor at a space.
    static String[] after(String word) {
        String next = switch (word.toLowerCase(Locale.ROOT)) {
            case "আমি" -> "বাংলা ভালো আছি এখন তোমাকে";
            case "তুমি", "আপনি" -> "কেমন কি কোথায় এখন";
            case "আমার" -> "নাম মনে জন্য কাছে";
            case "আমরা" -> "সবাই এখন একসাথে";
            case "বাংলা" -> "লিখি ভাষা গান আমার";
            case "কেমন" -> "আছো আছেন আছ";
            case "ভালো", "ভাল" -> "আছি হবে লাগে থেকো";
            case "খুব" -> "ভালো সুন্দর খুশি";
            case "আজ" -> "আমি কি সকালে";
            case "শুভ" -> "সকাল রাত্রি জন্মদিন নববর্ষ";
            case "ধন্যবাদ" -> "আপনাকে তোমাকে সবাইকে";
            case "কি" -> "করো করছেন হবে";
            case "একটা" -> "কথা কাজ ছবি";
            case "i" -> "am will love have";
            case "you" -> "are can have";
            case "how" -> "are is much";
            case "are" -> "you we they";
            case "good" -> "morning evening night luck";
            case "thank" -> "you";
            case "see" -> "you the";
            case "happy" -> "birthday anniversary";
            case "hello", "hi" -> "there everyone";
            default -> "";
        };
        return next.isEmpty() ? new String[0] : next.split(" ");
    }

    static String emoji(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "হাসি", "হাহা", "hasi", "haha", "lol", "laugh" -> "😂";
            case "happy", "smile", "খুশি", "khushi" -> "😊";
            case "love", "heart", "ভালোবাসা", "ভালোবাসি", "valobashi", "bhalobashi" -> "❤️";
            case "thanks", "ধন্যবাদ", "dhonnobad" -> "🙏";
            case "bangla", "bangladesh", "বাংলাদেশ", "বাংলা" -> "🇧🇩";
            case "fire", "agun", "আগুন" -> "🔥";
            case "birthday", "জন্মদিন" -> "🎂";
            case "ফুল", "ful", "flower" -> "🌸";
            case "rain", "brishti", "বৃষ্টি" -> "🌧️";
            case "ok", "okay", "ঠিক", "yes" -> "👍";
            case "hi", "hello", "bye", "হ্যালো" -> "👋";
            case "sad", "দুঃখ", "কষ্ট" -> "😢";
            case "cat", "বিড়াল" -> "🐱";
            case "coffee", "চা", "tea" -> "☕";
            default -> "";
        };
    }

}
