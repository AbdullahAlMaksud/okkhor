package com.abdullahalmaksud.okkhor;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

import static com.abdullahalmaksud.okkhor.Layouts.*;

public final class OkkhorIme extends InputMethodService {
    private final StringBuilder raw = new StringBuilder();
    private Typing typing;
    private Ingit dictionary;
    private boolean loading;
    private Keyboard keyboard;
    private boolean privateField, numeric, englishField;
    private int action, layout;
    private Ui ui;
    private long lastEdit;
    private Dictation voice;
    private boolean noLearn;
    private android.content.ClipboardManager clipboard;
    private final android.content.ClipboardManager.OnPrimaryClipChangedListener copied = () -> {
        if (!privateField && !noLearn && isInputViewShown() && ui.prefs.getBoolean("history", false))
            ClipHistory.remember(clipboard);
    };
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable endComposition = this::finish;

    @Override public void onCreate() {
        super.onCreate();
        clipboard = getSystemService(android.content.ClipboardManager.class);
        try {
            typing = new Typing(getAssets()::open);
        } catch (IOException missing) {
            throw new IllegalStateException(missing);
        }
    }

    private void loadDictionary() {
        if (!ui.prefs.getBoolean("dictionary", true) || loading || dictionary != null) return;
        loading = true;
        new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try {
                Ingit ingit = new Ingit(getAssets()::open);
                main.post(() -> {
                    dictionary = ingit;
                    if (keyboard != null && raw.length() > 0) showSuggestions();
                });
            } catch (IOException ignored) {
                // Literal phonetic output is always available.
            }
        }, "Ingit").start();
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    @Override public View onCreateInputView() {
        ui = new Ui(this);
        keyboard = new Keyboard(this, ui, typing);
        return keyboard.root;
    }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        super.onStartInput(info, restarting);
        releaseTools();
        clear();
        noLearn = (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
                || (info.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0;
        int kind = info.inputType & InputType.TYPE_MASK_CLASS;
        int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
        numeric = kind == InputType.TYPE_CLASS_NUMBER || kind == InputType.TYPE_CLASS_PHONE
                || kind == InputType.TYPE_CLASS_DATETIME;
        privateField = kind == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                || kind == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        englishField = privateField || numeric || (info.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII) != 0
                || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_URI;
        action = (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 ?
                info.imeOptions & EditorInfo.IME_MASK_ACTION : EditorInfo.IME_ACTION_NONE;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (keyboard == null || ui.t != ui.selectedTheme() || ui.englishUi != ui.prefs.getBoolean("englishUi", false))
            setInputView(onCreateInputView());
        Layouts layouts = ui.layouts();
        boolean asciiOnly = privateField || numeric || (info.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII) != 0;
        layout = asciiOnly || englishField && layouts.active(ENGLISH) ? ENGLISH : layouts.current;
        if (layout == PHONETIC && !noLearn) loadDictionary();
        keyboard.start(layout, numeric, privateField, action);
        watchClipboard();
    }

    @Override public void onFinishInputView(boolean finishing) {
        releaseTools();
        finish();
        super.onFinishInputView(finishing);
    }

    @Override public void onFinishInput() {
        releaseTools();
        clear();
        super.onFinishInput();
    }

    @Override public void onUpdateSelection(int oldStart, int oldEnd, int start, int end,
                                            int composingStart, int composingEnd) {
        super.onUpdateSelection(oldStart, oldEnd, start, end, composingStart, composingEnd);
        main.removeCallbacks(endComposition);
        if (raw.length() > 0 && (start != composingEnd || end != composingEnd)) {
            // The editor can report the previous space after the next key was
            // pressed. Give the new composing range time to supersede that report.
            if (composingEnd < 0 && start == end && SystemClock.uptimeMillis() - lastEdit < 100)
                main.postDelayed(endComposition, 100);
            else finish();
        } else if (typing.isPending() && (oldStart != start || oldEnd != end)
                && SystemClock.uptimeMillis() - lastEdit > 100) {
            typing.cancel();
            keyboard.refresh();
        }
    }

    void changeLayout(int next) {
        Layouts layouts = ui.layouts();
        if (privateField || !layouts.active(next)) return;
        finish();
        layout = next;
        if (layout == PHONETIC && !noLearn) loadDictionary();
        if (!englishField) ui.save(layouts.select(next));
        keyboard.start(layout, false, privateField, action);
    }

    private void watchClipboard() {
        if (!privateField && !noLearn && ui.prefs.getBoolean("history", false)) {
            ClipHistory.remember(clipboard);
            clipboard.addPrimaryClipChangedListener(copied);
        }
    }

    private void releaseTools() {
        if (clipboard != null) clipboard.removePrimaryClipChangedListener(copied);
        stopVoice();
        if (keyboard != null) keyboard.dismissTools();
    }

    @Override public void onDestroy() {
        releaseTools();
        main.removeCallbacks(endComposition);
        super.onDestroy();
    }

    void privacy() { settings(SettingsActivity.PRIVACY); }

    void startVoice() {
        if (privateField || voice != null) return;
        if (!Dictation.available(this) || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            settings(SettingsActivity.VOICE);
            return;
        }
        finish();
        keyboard.listening();
        String language = switch (layout) {
            case ENGLISH -> "en-US";
            case ARABIC -> "ar-SA";
            case CHAKMA -> "ccp-BD";
            default -> "bn-BD";
        };
        voice = new Dictation(ui, ui.prefs.getBoolean("continuous", false),
                value -> { if (!privateField && isInputViewShown()) commit(value); },
                message -> {
                    stopVoice();
                    keyboard.redraw();
                    if (!message.isEmpty()) notifyUser(message);
                });
        voice.start(this, language);
    }

    void stopVoice() {
        if (voice != null) voice.stop();
        voice = null;
    }

    void notifyUser(String text) {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_SHORT).show();
    }

    java.util.List<String> clips() {
        java.util.List<String> list = new java.util.ArrayList<>();
        if (privateField || noLearn) return list;
        String current = ClipHistory.current(clipboard);
        if (current != null) list.add(current);
        if (ui.prefs.getBoolean("history", false)) {
            for (String value : ClipHistory.recent()) if (!list.contains(value)) list.add(value);
        }
        return list;
    }

    void edit(int id) {
        InputConnection ic = getCurrentInputConnection();
        // Forward only explicit copy/paste requests in password fields. The editor
        // decides whether to allow them, without exposing the selection to Okkhor.
        if (ic == null || (privateField && id != android.R.id.copy && id != android.R.id.paste)) return;
        finish();
        if (!ic.performContextMenuAction(id)) notifyUser(ui.str(R.string.command_error));
    }

    void move(int key) {
        finish();
        sendDownUpKeyEvents(key);
    }

    void sticker(int index) {
        if (privateField) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String[] types = getCurrentInputEditorInfo().contentMimeTypes;
        if (types != null) {
            for (String type : types) {
                if (!android.content.ClipDescription.compareMimeTypes("image/png", type)) continue;
                var description = new android.content.ClipDescription(StickerProvider.TEXT[index], new String[]{"image/png"});
                var image = new android.view.inputmethod.InputContentInfo(StickerProvider.uri(index), description, null);
                try {
                    if (ic.commitContent(image, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)) return;
                } catch (SecurityException ignored) { }
                break;
            }
        }
        notifyUser(ui.str(R.string.sticker_error));
        commit(StickerProvider.TEXT[index]);
    }

    private boolean canLearn() {
        return !privateField && !noLearn && !englishField && ui.prefs.getBoolean("learning", false);
    }

    private String literal(String input) {
        if (canLearn()) {
            String saved = Predictions.lookup(ui.prefs, input);
            if (!saved.isEmpty()) return saved;
        }
        return typing.convert(input);
    }

    private void nextWords(InputConnection ic) {
        if (privateField || noLearn || englishField || layout > ENGLISH || !ui.prefs.getBoolean("next", true)) return;
        CharSequence text = ic.getTextBeforeCursor(48, 0);
        if (text == null) return;
        String before = text.toString().trim();
        int boundary = Math.max(before.lastIndexOf(' '), before.lastIndexOf('\n'));
        String previous = before.substring(boundary + 1);
        Set<String> matches = new LinkedHashSet<>();
        if (ui.prefs.getBoolean("emoji", true)) {
            String icon = Phrases.emoji(previous);
            if (!icon.isEmpty()) matches.add(icon);
        }
        java.util.Collections.addAll(matches, Phrases.after(previous));
        if (!matches.isEmpty()) keyboard.suggestions(matches);
    }

    void settings() { settings(SettingsActivity.HOME); }

    void settings(int page) {
        finish();
        startActivity(new Intent(this, SettingsActivity.class)
                .putExtra("page", page)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }

    void cursor(boolean right) {
        finish();
        sendDownUpKeyEvents(right ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT);
    }

    void picker() {
        finish();
        getSystemService(InputMethodManager.class).showInputMethodPicker();
    }

    private void clear() {
        main.removeCallbacks(endComposition);
        for (int i = 0; i < raw.length(); i++) raw.setCharAt(i, (char) 0);
        raw.setLength(0);
        boolean pending = typing.isPending();
        typing.cancel();
        if (keyboard != null) {
            if (pending) keyboard.refresh();
            keyboard.clearSuggestions();
        }
    }

    void finish() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            if (raw.length() != 0) ic.finishComposingText();
            if (typing.isPending()) ic.commitText("্", 1);
        }
        clear();
    }

    void commit(String value) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        try {
            finish();
            ic.commitText(value, 1);
        } finally {
            ic.endBatchEdit();
        }
        if (" ".equals(value) && keyboard != null && keyboard.canSuggest()) nextWords(ic);
    }

    void pick(String value) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (raw.length() == 0) {
            commit(value + " ");
            return;
        }
        if (canLearn() && !value.equals(ui.prefs.getString("alias." + raw, "")))
            Predictions.learn(ui.prefs, raw.toString(), value);
        ic.commitText(value, 1);
        clear();
    }

    void letter(String key) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (raw.length() == 0) keyboard.clearSuggestions();
        if (layout == NATIONAL) {
            lastEdit = SystemClock.uptimeMillis();
            boolean before = typing.isPending();
            String value = typing.national(key);
            if (!value.isEmpty()) ic.commitText(value, 1);
            if (typing.isPending() != before) keyboard.refresh();
        } else if (layout == PHONETIC) {
            if (raw.length() + key.length() > 64) finish();
            raw.append(key);
            compose(ic);
        } else ic.commitText(key, 1);
    }

    private void compose(InputConnection ic) {
        main.removeCallbacks(endComposition);
        lastEdit = SystemClock.uptimeMillis();
        String value = literal(raw.toString());
        if (value.isEmpty()) {
            ic.commitText("", 1);
            clear();
        } else {
            ic.setComposingText(value, 1);
            showSuggestions();
        }
    }

    private void showSuggestions() {
        String input = raw.toString();
        Set<String> choices = new LinkedHashSet<>();
        choices.add(literal(input));
        if (!noLearn && !englishField) {
            String alias = ui.prefs.getString("alias." + input, "");
            if (!alias.isEmpty()) choices.add(alias);
        }
        if (ui.prefs.getBoolean("emoji", true) && !noLearn) {
            String icon = Phrases.emoji(input);
            if (!icon.isEmpty()) choices.add(icon);
        }
        choices.add(typing.convert(input));
        choices.add(input);
        if (dictionary != null && !noLearn && ui.prefs.getBoolean("dictionary", true))
            choices.addAll(dictionary.suggest(input));
        keyboard.suggestions(choices);
    }

    void delete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (typing.isPending()) {
            typing.cancel();
            keyboard.refresh();
        } else if (raw.length() > 0) {
            int len = raw.length();
            raw.setLength(len - (len >= 2 && raw.substring(len - 2).equals(",,") ? 2 : 1));
            compose(ic);
        } else {
            keyboard.clearSuggestions();
            // Let the editor handle selections, combining marks and emoji clusters.
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        }
    }

    void enter() {
        finish();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED
                || !ic.performEditorAction(action)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }
}
