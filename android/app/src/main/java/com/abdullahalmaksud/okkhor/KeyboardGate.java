package com.abdullahalmaksud.okkhor;

import android.app.Dialog;
import android.content.ComponentName;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import static com.abdullahalmaksud.okkhor.Ui.*;

/** Scope the input restriction to Okkhor's own editors. Android owns IME selection. */
final class KeyboardGate {
    private final SettingsActivity app;
    private final ComponentName service;
    private final InputMethodManager manager;
    private final ArrayList<Field> fields = new ArrayList<>();
    private final ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean selfChange) { refresh(true); }
    };
    private Ui ui;
    private TextView status;
    private Dialog dialog;
    private boolean resumed, selected;

    KeyboardGate(SettingsActivity app) {
        this.app = app;
        service = new ComponentName(app, OkkhorIme.class);
        manager = app.getSystemService(InputMethodManager.class);
    }

    private boolean active() {
        String value = Settings.Secure.getString(app.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return value != null && service.equals(ComponentName.unflattenFromString(value));
    }

    void reset(Ui ui) {
        this.ui = ui;
        fields.clear();
        status = null;
        selected = active();
    }

    void resume() {
        resumed = true;
        app.getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD), false, observer);
        refresh(true);
    }

    void pause() {
        resumed = false;
        app.getContentResolver().unregisterContentObserver(observer);
        dismiss();
    }

    void refresh(boolean prompt) {
        if (!resumed) return;
        boolean lost = selected;
        selected = active();
        for (Field field : fields) field.allow(selected);
        updateStatus();
        if (selected) dismiss();
        else if (prompt || lost) show();
    }

    void bind(TextView label) {
        status = label;
        updateStatus();
    }

    private void updateStatus() {
        if (status == null) return;
        status.setText(ui.str(selected ? R.string.active : R.string.select_ime));
        ui.leadingIcon(status, selected ? R.drawable.ic_check : R.drawable.ic_keyboard);
        status.setOnClickListener(selected ? null : v -> show());
        status.setClickable(!selected);
    }

    EditText editor() {
        Field field = new Field();
        fields.add(field);
        field.allow(selected);
        return field;
    }

    private void dismiss() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private void show() {
        if (!resumed || app.isFinishing() || app.isDestroyed() || active()
                || (dialog != null && dialog.isShowing())) return;
        boolean enabled = manager.getEnabledInputMethodList().stream()
                .anyMatch(ime -> service.equals(ime.getComponent()));
        int action = enabled ? R.string.select_ime : R.string.enable_ime;
        dialog = new Dialog(app);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(app);
        LinearLayout body = ui.box(true);
        body.setPadding(ui.dp(22), ui.dp(22), ui.dp(22), ui.dp(12));
        scroll.addView(body, MATCH, WRAP);
        LinearLayout top = ui.box(false);
        var icon = ui.icon(R.drawable.ic_keyboard, null);
        icon.setBackground(ui.rounded(ui.t.alt, 15));
        top.addView(icon, ui.dp(46), ui.dp(46));
        top.addView(new View(app), new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(app.languageButton(), WRAP, ui.dp(44));
        body.addView(top);
        TextView title = ui.text(ui.str(action), 21, ui.t.ink, true);
        title.setGravity(Gravity.START);
        title.setPadding(0, ui.dp(18), 0, ui.dp(6));
        body.addView(title);
        TextView note = ui.text(ui.str(enabled ? R.string.setup_enabled : R.string.setup_disabled),
                15, ui.t.ink, false);
        note.setAlpha(.8f);
        note.setGravity(Gravity.START);
        note.setLineSpacing(ui.dp(3), 1);
        note.setPadding(0, 0, 0, ui.dp(22));
        body.addView(note);
        TextView choose = ui.text(ui.str(action), 16, Color.WHITE, true);
        ui.surface(choose, ui.t.accent, 15);
        choose.setOnClickListener(v -> {
            dismiss();
            if (enabled) manager.showInputMethodPicker();
            else {
                try { app.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
                catch (android.content.ActivityNotFoundException e) {
                    android.widget.Toast.makeText(app, ui.str(R.string.setup_missing), android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        body.addView(choose, MATCH, ui.dp(52));
        TextView later = ui.text(ui.str(R.string.later), 15, ui.t.ink, true);
        later.setOnClickListener(v -> dismiss());
        body.addView(later, MATCH, ui.dp(48));
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.45f);
        scroll.setBackground(ui.rounded(ui.t.key, 24));
        scroll.setClipToOutline(true);
        dialog.show();
        int width = app.getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(ui.dp(390), width - ui.dp(36)), WRAP);
        app.enter(scroll);
    }

    @android.annotation.SuppressLint({"ViewConstructor", "AppCompatCustomView"})
    private final class Field extends EditText {
        private boolean allowed;
        Field() {
            super(app);
            setOnClickListener(v -> { if (!allowed) show(); });
        }

        void allow(boolean value) {
            allowed = value;
            if (!value && hasFocus()) {
                manager.hideSoftInputFromWindow(getWindowToken(), 0);
                clearFocus();
            }
            setFocusable(value);
            setFocusableInTouchMode(value);
            setShowSoftInputOnFocus(value);
            setLongClickable(value);
            setCursorVisible(value);
        }

        @Override public boolean onCheckIsTextEditor() {
            return allowed && super.onCheckIsTextEditor();
        }

        @Override public InputConnection onCreateInputConnection(EditorInfo info) {
            // Also check here if Android rebinds an IME before the observer is dispatched.
            if (!allowed || !active()) return null;
            return super.onCreateInputConnection(info);
        }

        @Override public boolean dispatchKeyEvent(KeyEvent event) {
            // Okkhor commits text through InputConnection. Ignore direct hardware typing.
            int code = event.getKeyCode();
            if (event.isPrintingKey() || code == KeyEvent.KEYCODE_SPACE || code == KeyEvent.KEYCODE_ENTER
                    || code == KeyEvent.KEYCODE_NUMPAD_ENTER || event.getCharacters() != null) return true;
            return super.dispatchKeyEvent(event);
        }
    }
}
