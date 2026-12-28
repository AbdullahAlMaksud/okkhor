package com.abdullahalmaksud.okkhor;

import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;

import java.util.Locale;
import java.util.ArrayList;
import java.util.Set;
import static com.abdullahalmaksud.okkhor.Ui.*;
import static com.abdullahalmaksud.okkhor.Layouts.*;

final class Keyboard {
    private static final String[] ROMAN = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    // Probhat letter positions, with punctuation-key vowels on a touch row.
    private static final String[] PROBHAT_BASE = {"দূীরটএুিওপ","াসডতগহজকল","য়শচআবনম"};
    private static final String[] PROBHAT_SHIFT = {"ধঊঈড়ঠঐউইঔফ","অষঢথঘঃঝখং","যঢ়ছঋভণঙ"};
    private static final String[] ABC = {"ািীুূৃেৈোৌ", "কখগঘঙচছজঝঞ", "টঠডঢণতথদধন", "পফবভমযরলশষ", "সহ্য়ংড়ঁ"};
    private static final String[] EXTRA = {"আইঈউঊঋএঐওঔ", "অৎঃঢ়়৳ঌৠৡঁ", "ািীুূৃেৈোৌ", "পফবভমযরলশষ", "সহ্য়ংড়ঁ"};
    private static final String[] SYMBOLS = {"@#$%&-+()/", "!\"':;?*_=~", "[]{}<>\\|^"};
    private static final String[] MORE = {"৳€£¥₹¢°×÷π", "©®™✓…•±≈≠∞", "“”‘’«»—–\u0060"};
    private static final String[] NUMBERS = {"1234567890", "১২৩৪৫৬৭৮৯০"};

    final LinearLayout root;
    private final Ui ui;
    private final Theme t;
    private final OkkhorIme ime;
    private final Typing typing;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int height;
    private final KeyPreview preview;
    private boolean previewEnabled;
    private final KeyboardInsets insets;
    private int layout, action;
    private Layouts layouts;
    private boolean toolsOpen;
    private boolean shift, caps, symbols, emoji, numeric, password;
    private long lastShift;
    private EmojiPanel panel;
    private LinearLayout toolbar, shortcuts, suggestionRow, strip;
    private SpaceKey spaceBar;
    private final ArrayList<ClipboardPress> clipboardPresses = new ArrayList<>(2);
    private HorizontalScrollView candidates;
    private Set<String> words;
    private final ArrayList<Runnable> refreshKeys = new ArrayList<>();

    Keyboard(OkkhorIme ime, Ui ui, Typing typing) {
        this.ime = ime;
        this.ui = ui;
        this.typing = typing;
        t = ui.t;
        root = ui.box(true);
        root.setBackgroundColor(t.base);
        if (ui.photo) ThemePhoto.load(ime).thenAccept(image ->
                root.post(() -> ThemePhoto.background(root, image, 0)));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        insets = new KeyboardInsets(root, ui);
        preview = new KeyPreview(ui);
    }

    void start(int mode, boolean number, boolean secure, int enter) {
        insets.refresh();
        layouts = ui.layouts();
        layout = mode;
        password = secure;
        previewEnabled = !secure && ui.prefs.getBoolean("keyPreview", true);
        numeric = number;
        action = enter;
        shift = caps = symbols = emoji = false;
        words = null;
        lastShift = 0;
        redraw();
    }

    void dismissTools() {
        for (ClipboardPress press : clipboardPresses) press.cancel();
        clipboardPresses.clear();
        preview.dismiss();
        stopRepeat();
        handler.removeCallbacks(returnFromClipboard);
        if (toolsOpen) {
            root.removeAllViews();
            toolsOpen = false;
        }
    }

    private final Runnable returnFromClipboard = () -> {
        if (toolsOpen) redraw();
    };

    private void toolsHeader(String title, Runnable back) {
        dismissTools();
        ime.finish();
        toolsOpen = true;
        root.removeAllViews();
        toolbar = null;
        LinearLayout bar = row();
        if (ui.photo) bar.setBackgroundColor(t.base);
        iconKey(bar, R.drawable.ic_left, ui.str(R.string.go_back), 1, true, back);
        ui.slot(bar, ui.text(title, 17, t.ink, true), 4, height - 4, 2);
        iconKey(bar, R.drawable.ic_close, ui.str(R.string.close), 1, true, () -> { ime.stopVoice(); redraw(); });
    }

    private void tools() {
        toolsHeader(ui.str(R.string.tools), this::redraw);
        LinearLayout top = row();
        key(top, ui.str(R.string.voice), 1, false, ime::startVoice);
        key(top, ui.str(R.string.numpad), 1, false, () -> { numeric = true; redraw(); });
        key(top, ui.str(R.string.stickers), 1, false, this::stickers);
        key(top, ui.str(R.string.settings), 1, false, ime::settings);
        LinearLayout middle = row();
        if (layout == PHONETIC) addPhoneticKeys(middle, false);
        else {
            for (String ch : layout >= ENGLISH ? new String[]{"@", "#", "/"} : new String[]{"ক্ষ", "জ্ঞ", "্য"})
                key(middle, ch, 1, false, () -> { ime.commit(ch); afterLetter(); redraw(); });
        }
        LinearLayout line = row();
        int shown = 0;
        for (int i = 0; i < ui.layoutNames.length; i++) {
            if (!layouts.active(i)) continue;
            if (shown++ == 4) line = row();
            int target = i;
            key(line, ui.layoutNames[i], 1, layout == i, () -> ime.changeLayout(target));
        }
        if (shown <= 4) line = row();
        if (shown < 7)
            key(line, ui.str(R.string.layout), 1, true, () -> ime.settings(SettingsActivity.LAYOUTS));
        key(line, ui.str(R.string.other_ime), 1.4f, true, ime::picker);
    }

    void listening() {
        Runnable done = () -> { ime.stopVoice(); redraw(); };
        toolsHeader(ui.str(R.string.listening), done);
        TextView prompt = ui.text(ui.strings.getString(R.string.speak, ui.layoutNames[layout]), 19, t.ink, true);
        if (ui.photo) prompt.setBackgroundColor(t.base);
        root.addView(prompt, MATCH, ui.dp(height * 3));
        key(row(), ui.str(R.string.stop), 1, true, done);
    }

    private void editing() {
        toolsHeader(ui.str(R.string.edit), this::redraw);
        LinearLayout first = row();
        key(first, ui.str(R.string.select_all), 1, false, () -> ime.edit(android.R.id.selectAll));
        key(first, ui.str(R.string.copy), 1, false, () -> ime.edit(android.R.id.copy));
        key(first, ui.str(R.string.cut), 1, false, () -> ime.edit(android.R.id.cut));
        key(first, ui.str(R.string.paste), 1, false, () -> ime.edit(android.R.id.paste));
        LinearLayout second = row();
        key(second, ui.str(R.string.undo), 1, false, () -> ime.edit(android.R.id.undo));
        iconKey(second, R.drawable.ic_up, ui.str(R.string.up), 1, false, () -> ime.move(KeyEvent.KEYCODE_DPAD_UP));
        key(second, ui.str(R.string.redo), 1, false, () -> ime.edit(android.R.id.redo));
        LinearLayout arrow = row();
        iconKey(arrow, R.drawable.ic_left, ui.str(R.string.left), 1, false, () -> ime.cursor(false));
        iconKey(arrow, R.drawable.ic_down, ui.str(R.string.down), 1, false, () -> ime.move(KeyEvent.KEYCODE_DPAD_DOWN));
        iconKey(arrow, R.drawable.ic_right, ui.str(R.string.right), 1, false, () -> ime.cursor(true));
        LinearLayout ends = row();
        key(ends, ui.str(R.string.start), 1, true, () -> ime.move(KeyEvent.KEYCODE_MOVE_HOME));
        key(ends, ui.str(R.string.end), 1, true, () -> ime.move(KeyEvent.KEYCODE_MOVE_END));
        erase(ends);
    }

    private void clipboard() {
        toolsHeader(ui.str(R.string.clipboard), this::redraw);
        android.widget.ScrollView scroll = new android.widget.ScrollView(ime);
        LinearLayout list = ui.box(true);
        scroll.addView(list, MATCH, WRAP);
        root.addView(scroll, MATCH, ui.dp(height * 3));
        for (String clip : ime.clips()) {
            TextView item = ui.text(clip, 16, t.ink, false);
            item.setMaxLines(2);
            item.setEllipsize(android.text.TextUtils.TruncateAt.END);
            item.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5));
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            ui.surface(item, t.key, 10);
            item.setOnClickListener(v -> { ime.commit(clip); redraw(); });
            var params = new LinearLayout.LayoutParams(MATCH, ui.dp(height));
            params.bottomMargin = ui.dp(4);
            list.addView(item, params);
        }
        if (list.getChildCount() == 0)
            list.addView(ui.text(ui.str(R.string.empty_clips), 15, t.ink, false), MATCH, ui.dp(height * 3));
        LinearLayout buttons = row();
        key(buttons, ui.str(R.string.clear_clips), 1, true, () -> { ClipHistory.clear(); clipboard(); });
        key(buttons, ui.str(R.string.privacy), 1, true, ime::privacy);
        handler.postDelayed(returnFromClipboard, 60_000);
    }

    private void stickers() {
        toolsHeader(ui.str(R.string.stickers), this::tools);
        for (int r = 0; r < 3; r++) {
            LinearLayout line = ui.box(false);
            for (int c = 0; c < 4; c++) {
                int id = 4 * r + c;
                android.widget.ImageView image = new android.widget.ImageView(ime);
                image.setImageBitmap(StickerProvider.draw(id, 180));
                image.setContentDescription(StickerProvider.TEXT[id]);
                image.setOnClickListener(v -> ime.sticker(id));
                ui.slot(line, image, 1, height * 4 / 3 - 4, 2);
            }
            root.addView(line);
        }
    }

    private static final String[] AR = {"ضصثقفغعهخحج","شسيبلاتنمكط","ئءؤرلاىةوزظ","دذإأآهء"};
    private static final String[] AR_ALT = {"ًٌٍَُِّْـ،؛","أإآٱؤئءةى؟!","ضصثقفغعهخحج","دذإأآهء"};

    private static String chakma(int start, int length) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < length; i++) result.appendCodePoint(0x11100 + start + i);
        return result.toString();
    }

    private static final String[] CCP = {
        chakma(0x27, 10), chakma(7, 10), chakma(17, 10), chakma(27, 10),
        chakma(37, 2) + chakma(0x33, 2) + chakma(0, 3)
    };
    private static final String[] CCP_ALT = {
        chakma(3, 4) + chakma(0x31, 2) + chakma(0x44, 4),
        chakma(0x36, 10), chakma(17, 10), chakma(27, 10),
        chakma(0x40, 4) + chakma(0, 3)
    };

    private void languageRows(String[] base, String[] upper) {
        for (int i = 0; i < base.length; i++) {
            boolean last = i == base.length - 1;
            LinearLayout line = row();
            if (last) shiftKey(line);
            int[] low = base[i].codePoints().toArray(), high = upper[i].codePoints().toArray();
            for (int col = 0; col < low.length; col++) {
                String normal = new String(Character.toChars(low[col]));
                String shifted = new String(Character.toChars(high[col]));
                TextView button = key(line, normal, 1, false, () -> {
                    ime.letter(shift ? shifted : normal);
                    afterLetter();
                });
                refreshKeys.add(() -> button.setText(shift ? shifted : normal));
            }
            if (last) erase(line);
        }
    }

    void redraw() {
        dismissTools();
        spaceBar = null;
        int letters = switch (layout) {
            case CHAKMA, ALPHABET -> 5;
            case ARABIC, NATIONAL, PROBHAT -> 4;
            default -> 3;
        };
        int rows = numeric || emoji || symbols ? 5 :
                letters + 1 + (password ? 0 : 1) + (ui.numberSize() > 0 ? 1 : 0);
        height = ui.height(rows);
        refreshKeys.clear();
        root.removeAllViews();
        toolbar = null;
        if (emoji) {
            if (panel == null) panel = new EmojiPanel(ui, ime::commit);
            panel.attach(root, height * 4);
            bottom();
            return;
        }
        if (numeric) {
            for (String row : new String[]{"123-", "456+", "789/", "*0.#"}) {
                LinearLayout line = row();
                literals(line, row);
            }
            LinearLayout line = row();
            key(line, "ABC", 1, true, () -> { numeric = false; redraw(); });
            erase(line);
            enter(line);
            return;
        }
        toolbar = ui.box(false);
        toolbar.setPadding(0, ui.dp(6), 0, 0);
        if (ui.photo) toolbar.setBackgroundColor((t.base & 0xffffff) | 0xcc000000);
        if (!password && !symbols) root.addView(toolbar, MATCH, ui.dp(height));
        shortcuts = ui.box(false);
        candidates = new HorizontalScrollView(ime);
        candidates.setHorizontalScrollBarEnabled(false);
        toolbar.addView(shortcuts, MATCH, MATCH);
        suggestionRow = ui.box(false);
        suggestionRow.addView(candidates, new LinearLayout.LayoutParams(0, MATCH, 1));
        toolbar.addView(suggestionRow, MATCH, MATCH);
        if (!password && !symbols) toolbar();
        else strip = null;
        if (words != null) suggestions(words);
        else clearSuggestions();

        if (!symbols && ui.numberSize() > 0) {
            int numberHeight = ui.numberSize() == 2 ? height : Math.max(30, height - 12);
            LinearLayout line = ui.box(false);
            root.addView(line, MATCH, ui.dp(numberHeight));
            String digits = digits();
            for (int i = 0; i < digits.length(); i++) {
                String digit = digits.substring(i, i + 1);
                TextView button = ui.keyText(digit, 16, t.ink, true);
                previewOnPress(button);
                button.setOnClickListener(v -> ime.commit(digit));
                ui.keySurface(button, t.alt);
                ui.slot(line, button, 1, numberHeight - 4, 2);
            }
        }
        if (symbols) {
            literalRow(digits());
            String[] block = shift ? MORE : SYMBOLS;
            literalRow(block[0]);
            literalRow(block[1]);
            LinearLayout line = row();
            key(line, shift ? "1/2" : "2/2", 1.5f, true, () -> { shift = !shift; redraw(); });
            literals(line, block[2]);
            erase(line);
        } else if (layout == ARABIC) {
            languageRows(AR, AR_ALT);
        } else if (layout == CHAKMA) {
            languageRows(CCP, CCP_ALT);
        } else if (layout == ALPHABET) {
            for (int i = 0; i < 4; i++) letterRow(row(), ABC[i], EXTRA[i]);
            LinearLayout line = row();
            shiftKey(line);
            letterRow(line, ABC[4], EXTRA[4]);
            erase(line);
        } else {
            if (layout == PROBHAT) {
                letterRow(row(), "েৈোৌৃ্ৎঞঁ়", "েৈোৌৃ্ৎঞঁ়");
            } else if (layout == NATIONAL) {
                LinearLayout line = row();
                for (String value : new String[]{"অ","আ","ই","উ","এ","ও","ৎ","ঃ","ঁ","ঢ়"})
                    key(line, value, 1, false, () -> { ime.commit(value); afterLetter(); });
            }
            for (int i = 0; i < ROMAN.length; i++) {
                LinearLayout line = row();
                if (i == 1) line.setPadding(ui.dp(12), 0, ui.dp(12), 0);
                if (i == 2) shiftKey(line);
                if (layout == PROBHAT) letterRow(line, PROBHAT_BASE[i], PROBHAT_SHIFT[i]);
                else letterRow(line, ROMAN[i], ROMAN[i].toUpperCase(Locale.ROOT));
                if (i == 2) erase(line);
            }
        }
        bottom();
    }

    private String digits() {
        return layout == ARABIC ? "١٢٣٤٥٦٧٨٩٠" : NUMBERS[layout >= ENGLISH ? 0 : 1];
    }

    private LinearLayout row() {
        LinearLayout line = ui.box(false);
        root.addView(line, MATCH, ui.dp(height));
        return line;
    }

    private void toolbar() {
        iconKey(shortcuts, R.drawable.ic_more, ui.str(R.string.tools), 1, true, this::tools);
        iconKey(shortcuts, R.drawable.ic_clipboard, ui.str(R.string.clipboard), 1, true, this::clipboard);
        iconKey(shortcuts, R.drawable.ic_edit, ui.str(R.string.edit), 1, true, this::editing);
        iconKey(shortcuts, R.drawable.ic_palette, ui.str(R.string.themes), 1, true, () -> ime.settings(SettingsActivity.THEMES_PAGE));
        iconKey(shortcuts, R.drawable.ic_sliders, ui.str(R.string.typing), 1, true, () -> ime.settings(SettingsActivity.TYPING));
        iconKey(shortcuts, R.drawable.ic_settings, ui.str(R.string.keyboard_settings), 1, true, () -> ime.settings(SettingsActivity.KEYBOARD));
        if (layout <= ENGLISH) {
            // Allocate suggestion views once per keyboard, then update text in place.
            strip = ui.box(false);
            candidates.addView(strip, WRAP, MATCH);
            for (int i = 0; i < 7; i++) {
                TextView word = ui.text("", 17, t.ink, i == 0);
                word.setSingleLine();
                word.setPadding(ui.dp(13), 0, ui.dp(13), 0);
                ui.surface(word, i == 0 ? t.alt : t.base, 9);
                word.setOnClickListener(v -> ime.pick(word.getText().toString()));
                strip.addView(word, WRAP, ui.dp(height - 10));
            }
            if (layout == PHONETIC) addPhoneticKeys(strip, true);
            ImageView close = ui.icon(R.drawable.ic_close, ui.str(R.string.dismiss));
            ui.surface(close, Color.TRANSPARENT, ui.radius());
            close.setOnClickListener(v -> ime.finish());
            // Only the words and phonetic shortcuts scroll. Keep the close target at the right edge.
            suggestionRow.addView(close, ui.dp(44), MATCH);
        } else strip = null;
    }

    private void addPhoneticKeys(LinearLayout line, boolean fixed) {
        for (String ch : new String[]{",,", "^", "\u0060"}) {
            String label = ch.equals(",,") ? "্" : ch;
            if (!fixed) key(line, label, 1, false, () -> { redraw(); ime.letter(ch); });
            else {
                TextView button = ui.text(label, 18, t.ink, true);
                button.setOnClickListener(v -> ime.letter(ch));
                line.addView(button, ui.dp(44), MATCH);
            }
        }
    }

    boolean canSuggest() {
        return !toolsOpen && !emoji && !symbols && !numeric && strip != null;
    }

    void clearSuggestions() {
        if (words == null && toolbar != null && suggestionRow.getVisibility() == View.GONE) return;
        words = null;
        if (toolbar == null) return;
        shortcuts.setVisibility(View.VISIBLE);
        suggestionRow.setVisibility(View.GONE);
        if (strip != null)
            for (int i = 0; i < 7; i++) ((TextView) strip.getChildAt(i)).setText("");
    }

    void suggestions(Set<String> values) {
        if (values.isEmpty()) {
            clearSuggestions();
            return;
        }
        words = values;
        if (toolbar == null || !canSuggest()) { words = null; return; }
        shortcuts.setVisibility(View.GONE);
        suggestionRow.setVisibility(View.VISIBLE);
        int i = 0;
        for (String value : values) {
            if (i == 7) break;
            TextView word = (TextView) strip.getChildAt(i++);
            word.setText(value);
            word.setVisibility(View.VISIBLE);
        }
        while (i < 7) strip.getChildAt(i++).setVisibility(View.GONE);
        candidates.scrollTo(0, 0);
    }

    private void literalRow(String chars) { literals(row(), chars); }

    private void literals(LinearLayout line, String chars) {
        for (int i = 0; i < chars.length(); i++) {
            String ch = chars.substring(i, i + 1);
            key(line, ch, 1, false, () -> ime.commit(ch));
        }
    }

    // Keep touch targets attached while Shift and the National dead key change labels.
    private void letterRow(LinearLayout line, String lower, String upper) {
        for (int i = 0; i < lower.length(); i++) {
            final int column = i;
            TextView button = key(line, "", 1, false, () -> {
                ime.letter(String.valueOf((shift ? upper : lower).charAt(column)));
                afterLetter();
            });
            if (layout == PHONETIC || layout == ENGLISH) {
                char letter = lower.charAt(column);
                if (letter == HoldShortcut.COPY.letter) bindShortcut(button, HoldShortcut.COPY);
                if (letter == HoldShortcut.PASTE.letter) bindShortcut(button, HoldShortcut.PASTE);
            }
            Runnable update = () -> {
                String ch = String.valueOf((shift ? upper : lower).charAt(column));
                String value = layout == NATIONAL ? typing.label(ch) : ch;
                if (!value.contentEquals(button.getText())) button.setText(value);
                if (layout == NATIONAL && lower.charAt(column) == 'g')
                    ui.keySurface(button, typing.isPending() ? t.alt : t.key);
            };
            refreshKeys.add(update);
            update.run();
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void bindShortcut(TextView button, HoldShortcut shortcut) {
        if (!ui.prefs.getBoolean(shortcut.enabled, true)) return;
        ClipboardPress press = new ClipboardPress(button, shortcut);
        clipboardPresses.add(press);
        button.setOnTouchListener(press);
    }

    // Use the editor's native copy/paste actions. Nothing is read into the IME for a shortcut.
    private final class ClipboardPress implements View.OnTouchListener, Runnable {
        private final TextView button;
        private final HoldShortcut shortcut;
        private final int slop = ViewConfiguration.get(ime).getScaledTouchSlop();
        private long deadline;
        private boolean pending;

        ClipboardPress(TextView button, HoldShortcut shortcut) {
            this.button = button;
            this.shortcut = shortcut;
        }

        void cancel() {
            pending = false;
            handler.removeCallbacks(this);
            button.setPressed(false);
        }

        @Override public void run() {
            if (!pending || !button.isPressed() || !button.isAttachedToWindow()
                    || !ime.isInputViewShown()) return;
            pending = false;
            preview.dismiss();
            if (ui.prefs.getBoolean("haptic", false))
                button.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            ime.edit(shortcut.action);
        }

        @Override public boolean onTouch(View view, MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                cancel();
                pending = true;
                button.setPressed(true);
                if (previewEnabled) preview.onTouch(button, event);
                deadline = event.getEventTime() + shortcut.delay(ui.prefs);
                handler.postAtTime(this, deadline);
            } else if (action == MotionEvent.ACTION_CANCEL || event.getX() < -slop
                    || event.getX() >= button.getWidth() + slop || event.getY() < -slop
                    || event.getY() >= button.getHeight() + slop) {
                if (pending) preview.dismiss();
                cancel();
            } else if (action == MotionEvent.ACTION_UP) {
                boolean tap = pending && event.getEventTime() < deadline;
                if (tap && previewEnabled) preview.onTouch(button, event);
                if (pending && !tap) run();
                cancel();
                if (tap) view.performClick();
            }
            return true;
        }
    }

    void refresh() {
        for (Runnable update : refreshKeys) update.run();
    }

    private void afterLetter() {
        if (shift && !caps) { shift = false; refresh(); }
    }

    private void shiftKey(LinearLayout line) {
        ImageView button = iconKey(line, caps ? R.drawable.ic_caps : R.drawable.ic_shift, ui.str(R.string.shift), 1.45f, true, () -> {
            long now = android.os.SystemClock.uptimeMillis();
            if (shift && !caps && now - lastShift < 400) caps = true;
            else { shift = !shift; caps = false; }
            lastShift = now;
            refresh();
        });
        refreshKeys.add(() -> {
            button.setImageResource(caps ? R.drawable.ic_caps : R.drawable.ic_shift);
            button.setContentDescription(caps ? ui.str(R.string.caps_lock) : ui.str(R.string.shift));
            ui.keySurface(button, shift ? t.accent : t.alt);
            button.setColorFilter(shift ? Color.WHITE : t.ink);
        });
    }

    private void bottom() {
        LinearLayout line = row();
        if (emoji) {
            key(line, layout == ENGLISH ? "ABC" : "কখগ", 1.5f, true, () -> { emoji = false; redraw(); });
            space(line, 3);
            erase(line);
            enter(line);
            return;
        }
        key(line, symbols ? layout == ENGLISH ? "ABC" : "কখগ" : "?123", 1.6f, true, () -> {
            ime.finish();
            symbols = !symbols;
            shift = caps = false;
            redraw();
        });
        boolean languageKey = !password && layouts.count() > 1 && ui.prefs.getBoolean("languageKey", true);
        if (!password) {
            iconKey(line, R.drawable.ic_smile, ui.str(R.string.emoji), 1.1f, true, () -> {
                ime.finish();
                emoji = true;
                redraw();
            });
            if (languageKey) {
                int target = layouts.active(ENGLISH) ? (layout == ENGLISH ? layouts.previous : ENGLISH)
                        : layouts.step(layout, true);
                iconKey(line, R.drawable.ic_globe, ui.strings.getString(R.string.switch_language, ui.layoutNames[target]),
                        1.25f, true, () -> ime.changeLayout(target));
            }
        }
        key(line, ",", 0.9f, false, () -> ime.commit(","));
        space(line, languageKey || password ? 3.1f : 4.35f);
        String end = symbols || layout == ENGLISH || layout == ARABIC ? "." : layout == CHAKMA ? "𑅀" : "।";
        key(line, end, 0.9f, false, () -> ime.commit(end));
        enter(line);
    }

    // Keep accessible click and long-click actions for non-touch input.
    // SpaceGesture dispatches the same actions via performClick / performLongClick.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void space(LinearLayout line, float weight) {
        boolean swipe = !password && layouts.count() > 1 && ui.prefs.getBoolean("swipe", true);
        spaceBar = new SpaceKey(ui, layouts, layout, swipe);
        bindKey(line, spaceBar, weight, false, () -> ime.commit(" "));
        spaceBar.setOnLongClickListener(v -> { ime.picker(); return true; });
        if (!password) spaceBar.setOnTouchListener(new SpaceGesture(swipe));
    }

    private final class SpaceGesture implements View.OnTouchListener {
        private final boolean swipe;
        private final int threshold = ui.dp(26);
        private final int slop = ViewConfiguration.get(ime).getScaledTouchSlop();
        private float origin, originY;
        private boolean moved, sliding;

        SpaceGesture(boolean swipe) {
            this.swipe = swipe;
        }

        @Override public boolean onTouch(View view, MotionEvent event) {
            SpaceKey key = (SpaceKey) view;
            float dx = event.getX() - origin;
            float dy = event.getY() - originY;
            boolean lateral = Math.abs(dx) > Math.abs(dy);
            boolean horizontal = lateral && Math.abs(dx) >= threshold;
            // Halfway across the strip is the existing layout-switch threshold.
            float progress = Math.max(-1f, Math.min(1f, dx / (2f * threshold)));
            boolean held = event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    origin = event.getX();
                    originY = event.getY();
                    moved = sliding = false;
                    key.drag(0);
                    key.setPressed(true);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!held && swipe && lateral && Math.abs(dx) > slop) sliding = true;
                    if (sliding) {
                        key.drag(progress);
                    } else if (held && ui.prefs.getBoolean("cursor", true) && Math.abs(dx) >= ui.dp(12)) {
                        int count = (int) (dx / ui.dp(12));
                        for (int i = 0; i < Math.abs(count); i++) ime.cursor(count > 0);
                        origin += count * ui.dp(12);
                        moved = true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    key.setPressed(false);
                    if (moved) break;
                    if (horizontal && (sliding || !held)) {
                        if (!swipe) break;
                        float remaining = key.remaining(dx > 0);
                        ime.changeLayout(layouts.step(layout, dx > 0));
                        // The new layout is immediately usable. Finish the slide on its new spacebar.
                        if (spaceBar == key) key.cancelDrag();
                        else if (spaceBar != null) spaceBar.settle(remaining);
                    } else if (sliding) {
                        key.cancelDrag();
                    } else if (Math.abs(dy) < threshold) {
                        if (held) view.performLongClick();
                        else view.performClick();
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                    key.setPressed(false);
                    key.cancelDrag();
                    break;
            }
            return true;
        }
    }

    private void enter(LinearLayout line) {
        int icon = switch (action) {
            case EditorInfo.IME_ACTION_SEARCH -> R.drawable.ic_search;
            case EditorInfo.IME_ACTION_DONE -> R.drawable.ic_check;
            case EditorInfo.IME_ACTION_SEND -> R.drawable.ic_send;
            case EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> R.drawable.ic_right;
            default -> R.drawable.ic_enter;
        };
        ImageView button = iconKey(line, icon, ui.str(R.string.enter), 1.5f, true, ime::enter);
        ui.keySurface(button, t.accent);
        button.setColorFilter(Color.WHITE);
    }

    private View held;
    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (held == null || !held.isPressed() || !held.isAttachedToWindow()) {
                held = null;
                return;
            }
            ime.delete();
            handler.postDelayed(this, 65);
        }
    };

    void stopRepeat() {
        held = null;
        handler.removeCallbacks(repeat);
    }

    private void erase(LinearLayout line) {
        ImageView key = iconKey(line, R.drawable.ic_erase, ui.str(R.string.backspace), 1.45f, true, ime::delete);
        key.setOnLongClickListener(v -> {
            held = v;
            handler.post(repeat);
            return true;
        });
    }

    private ImageView iconKey(LinearLayout row, int icon, String label, float weight, boolean special, Runnable action) {
        ImageView v = row == shortcuts ? ui.icon(icon, label) : ui.keyIcon(icon, label);
        bindKey(row, v, weight, special, action);
        return v;
    }

    // The observer always returns false so TextView keeps normal click and accessibility handling.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void previewOnPress(TextView key) {
        if (previewEnabled) key.setOnTouchListener(preview);
    }

    private TextView key(LinearLayout row, String label, float weight, boolean special, Runnable action) {
        TextView v = ui.keyText(label, 19, t.ink, special);
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, label.length() >= 3 ? 15 : special ? 20 : 21);
        v.setMaxLines(1);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER);
        v.setAutoSizeTextTypeUniformWithConfiguration(11, label.length() >= 3 ? 15 : 21, 1, TypedValue.COMPLEX_UNIT_DIP);
        if (!special && !toolsOpen) previewOnPress(v);
        bindKey(row, v, weight, special, action);
        return v;
    }

    private void bindKey(LinearLayout row, View v, float weight, boolean special, Runnable action) {
        if (row == shortcuts) ui.surface(v, ui.photo ? 0 : t.base, ui.radius());
        else ui.keySurface(v, special ? t.alt : t.key);
        v.setSoundEffectsEnabled(ui.prefs.getBoolean("sound", false));
        v.setOnClickListener(view -> {
            if (ui.prefs.getBoolean("haptic", false))
                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            action.run();
        });
        ui.slot(row, v, weight, height - (row == shortcuts ? 10 : 6), 2);
    }
}
