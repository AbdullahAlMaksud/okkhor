package com.abdullahalmaksud.okkhor;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.function.IntConsumer;
import java.util.concurrent.CompletableFuture;
import static com.abdullahalmaksud.okkhor.Ui.*;
import static com.abdullahalmaksud.okkhor.Layouts.*;

public final class SettingsActivity extends Activity {
    static final int HOME = 0, THEMES_PAGE = 1, KEYBOARD = 2, TUTORIAL = 3, ABOUT = 4,
            PRIVACY = 5, BUILDER = 6, TYPING = 7, LICENSES = 8, STORE = 9, WORDS = 10, LAYOUTS = 11, VOICE = 12;
    private static final int[] TITLES = {R.string.app_name, R.string.themes, R.string.keyboard_settings, R.string.tutorial,
            R.string.about, R.string.clipboard_privacy, R.string.builder, R.string.typing, R.string.licenses, R.string.store, R.string.dictionary, R.string.layouts, R.string.voice_keyboard};
    private static final int[] EXAMPLES = {
            R.string.phonetic_example,
            R.string.national_example,
            R.string.abc_example,
            R.string.probhat_example
    };

    private Ui u;
    private Theme t;
    private LinearLayout page;
    private KeyboardGate gate;
    private ScrollView scroll;
    private EditText sample;
    private TextView layoutBadge;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener layoutChange =
            (prefs, name) -> {
                if ("currentLayout".equals(name)) updateLayoutBadge();
            };

    private void updateLayoutBadge() {
        if (layoutBadge != null) layoutBadge.setText(u.layoutNames[u.layouts().current]);
    }
    private int screen, lesson, hue;
    private boolean customDark;
    private static final int PICK_PHOTO = 41;
    private static final class PhotoDraft {
        Bitmap image;
        boolean changed, picking;
        CompletableFuture<Bitmap> loading;
        CompletableFuture<Boolean> saving;
    }
    private PhotoDraft photo;
    private int opacity;
    private String draft = "";
    private LinearLayout preview;
    private EditText spelling;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        gate = new KeyboardGate(this);
        u = new Ui(this);
        screen = state == null ? destination() : state.getInt("screen");
        int previous = u.layouts().previous;
        lesson = state == null ? (previous < ENGLISH ? previous : PHONETIC) : state.getInt("lesson");
        if (screen == BUILDER) {
            if (getLastNonConfigurationInstance() instanceof PhotoDraft retained) {
                photo = retained;
                hue = state.getInt("hue");
                customDark = state.getBoolean("dark");
                opacity = state.getInt("opacity");
                watchPhoto();
            } else beginTheme();
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        render(false);
    }

    private int destination() {
        int target = getIntent().getIntExtra("page", HOME);
        return switch (target) {
            case PRIVACY, VOICE, LAYOUTS, KEYBOARD, TYPING, THEMES_PAGE -> target;
            default -> HOME;
        };
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        go(destination());
        gate.refresh(true);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("screen", screen);
        state.putInt("lesson", lesson);
        state.putInt("hue", hue);
        state.putBoolean("dark", customDark);
        state.putInt("opacity", opacity);
        super.onSaveInstanceState(state);
    }

    @Override public Object onRetainNonConfigurationInstance() { return photo; }

    // Legacy fallback only. API 33+ registers OnBackInvokedDispatcher in onCreate.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { back(); }

    private void back() {
        switch (screen) {
            case HOME -> finish();
            case BUILDER, STORE -> go(THEMES_PAGE);
            case LICENSES -> go(ABOUT);
            case TYPING, LAYOUTS -> go(KEYBOARD);
            case WORDS -> go(TYPING);
            default -> go(HOME);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (screen == VOICE || screen == LAYOUTS || screen == KEYBOARD) render(true);
        u.prefs.registerOnSharedPreferenceChangeListener(layoutChange);
        updateLayoutBadge();
        gate.resume();
    }

    @Override protected void onPause() {
        u.prefs.unregisterOnSharedPreferenceChangeListener(layoutChange);
        gate.pause();
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && gate != null) gate.refresh(false);
    }

    private void go(int next) {
        if (photo != null && photo.saving != null) return;
        photo = null;
        preview = null;
        if (next == BUILDER) beginTheme();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(
                getWindow().getDecorView().getWindowToken(), 0);
        screen = next;
        render(false);
    }

    private void render(boolean keep) {
        if (sample != null) draft = sample.getText().toString();
        int pos = keep && scroll != null ? scroll.getScrollY() : 0;
        spelling = null;
        layoutBadge = null;
        sample = null;
        u = new Ui(this);
        gate.reset(u);
        t = u.t;
        boolean light = Color.luminance(t.base) > .5;
        int canvas = t.base;
        if (light) canvas = mix(t.base, Color.WHITE, .55f);
        getWindow().setStatusBarColor(canvas);
        getWindow().setNavigationBarColor(canvas);
        getWindow().getDecorView().setSystemUiVisibility(light ?
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        LinearLayout root = u.box(true);
        root.setGravity(Gravity.TOP);
        root.setBackgroundColor(canvas);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        if (Build.VERSION.SDK_INT >= 35) root.setOnApplyWindowInsetsListener((view, insets) -> {
            var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        page = u.box(true);
        page.setGravity(Gravity.TOP);
        int side = Math.max(u.dp(18), (getResources().getDisplayMetrics().widthPixels - u.dp(560)) / 2);
        page.setPadding(side, 0, side, u.dp(24));
        scroll.addView(page, MATCH, WRAP);
        LinearLayout header = u.box(false);
        if (screen == HOME) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.okkhor);
            header.addView(icon, u.dp(40), u.dp(40));
        } else {
            ImageView arrow = u.icon(R.drawable.ic_left, u.str(R.string.go_back));
            u.surface(arrow, t.key, 24);
            arrow.setOnClickListener(v -> back());
            header.addView(arrow, u.dp(46), u.dp(46));
        }
        TextView title = label(u.str(TITLES[screen]), screen == HOME ? 26 : 21, true);
        title.setPadding(u.dp(12), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (screen == HOME) {
            header.addView(languageButton(), WRAP, u.dp(44));
        } else {
            ImageView home = u.icon(R.drawable.ic_home, u.str(R.string.home));
            u.surface(home, t.key, 23);
            home.setOnClickListener(v -> go(HOME));
            header.addView(home, u.dp(46), u.dp(46));
        }
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        // In landscape let the header scroll out of the way of a tall keyboard.
        if (getResources().getConfiguration().screenHeightDp < 500) {
            header.setPadding(0, u.dp(10), 0, u.dp(12));
            page.addView(header, MATCH, WRAP);
        } else {
            header.setPadding(side, u.dp(16), side, u.dp(18));
            root.addView(header, MATCH, WRAP);
        }
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        switch (screen) {
            case HOME -> home();
            case THEMES_PAGE -> themes();
            case KEYBOARD -> keyboard();
            case TUTORIAL -> tutorial();
            case ABOUT -> about();
            case PRIVACY -> privacy();
            case VOICE -> voice();
            case BUILDER -> builder();
            case TYPING -> predictions();
            case LICENSES -> licenses();
            case STORE -> store();
            case WORDS -> words();
            case LAYOUTS -> layouts();
        }
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        setContentView(root);
        scroll.post(() -> scroll.scrollTo(0, pos));
        if (!keep) enter(page);
    }

    void enter(View view) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        view.setTranslationY(u.dp(9));
        view.setAlpha(.4f);
        view.animate().translationY(0).alpha(1).setDuration(185)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    TextView languageButton() {
        TextView language = u.text(u.englishUi ? "বাংলা" : "English", 14, t.ink, true);
        u.leadingIcon(language, R.drawable.ic_globe);
        language.setContentDescription(u.str(R.string.language) + " · " + language.getText());
        language.setPadding(u.dp(13), 0, u.dp(13), 0);
        u.surface(language, t.alt, 22);
        language.setOnClickListener(v -> {
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(
                    getWindow().getDecorView().getWindowToken(), 0);
            u.prefs.edit().putBoolean("englishUi", !u.englishUi).apply();
            gate.pause();
            render(false);
            gate.resume();
        });
        return language;
    }

    private static int mix(int from, int to, float amount) {
        float a = 1 - amount;
        return Color.rgb(Math.round(Color.red(from) * a + Color.red(to) * amount),
                Math.round(Color.green(from) * a + Color.green(to) * amount),
                Math.round(Color.blue(from) * a + Color.blue(to) * amount));
    }

    private TextView label(String text, int size, boolean bold) {
        TextView view = u.text(text, size, t.ink, bold);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        return view;
    }

    private void gap(int size) { page.addView(new View(this), MATCH, u.dp(size)); }

    private void section(Runnable content) {
        LinearLayout parent = page;
        LinearLayout card = u.box(true);
        card.setBackground(u.rounded(t.key, 18));
        card.setPadding(u.dp(14), u.dp(9), u.dp(14), u.dp(9));
        parent.addView(card, MATCH, WRAP);
        page = card;
        content.run();
        page = parent;
        gap(8);
    }

    private void heading(String text) {
        TextView v = label(text, 16, true);
        if (Build.VERSION.SDK_INT >= 28) v.setAccessibilityHeading(true);
        v.setPadding(u.dp(3), u.dp(12), 0, u.dp(8));
        page.addView(v);
    }

    private void note(String text) {
        TextView v = label(text, 14, false);
        v.setLineSpacing(u.dp(2), 1);
        v.setAlpha(.83f);
        v.setPadding(u.dp(4), u.dp(6), u.dp(4), u.dp(12));
        page.addView(v);
    }

    private void link(int target, String summary) {
        LinearLayout row = u.box(false);
        row.setPadding(u.dp(16), u.dp(12), u.dp(14), u.dp(12));
        u.surface(row, t.key, 15);
        int icon = switch (target) {
            case BUILDER -> R.drawable.ic_photo;
            case LAYOUTS -> R.drawable.ic_keyboard;
            case TYPING -> R.drawable.ic_sliders;
            case STORE -> R.drawable.ic_grid;
            case WORDS, LICENSES -> R.drawable.ic_book;
            case PRIVACY -> R.drawable.ic_shield;
            case VOICE -> R.drawable.ic_mic;
            default -> R.drawable.ic_info;
        };
        ImageView marker = u.icon(icon, null);
        marker.setPadding(0, 0, u.dp(12), 0);
        row.addView(marker, u.dp(36), u.dp(36));
        LinearLayout text = u.box(true);
        text.addView(label(u.str(TITLES[target]), 17, true));
        TextView sub = label(summary, 13, false);
        sub.setAlpha(.72f);
        text.addView(sub);
        row.addView(text, new LinearLayout.LayoutParams(0, WRAP, 1));
        row.addView(u.icon(R.drawable.ic_next, null), u.dp(20), u.dp(20));
        row.setOnClickListener(v -> go(target));
        page.addView(row, MATCH, WRAP);
        gap(8);
    }

    private void button(String text, Runnable click) {
        TextView v = u.text(text, 16, Color.WHITE, true);
        u.surface(v, t.accent, 14);
        v.setOnClickListener(view -> click.run());
        page.addView(v, MATCH, u.dp(50));
        gap(8);
    }

    private Switch switchView(String title, boolean checked) {
        Switch s = new Switch(this);
        s.setText(title);
        s.setTextSize(16);
        s.setTextColor(t.ink);
        s.setSwitchPadding(u.dp(12));
        s.setMinHeight(u.dp(50));
        s.setChecked(checked);
        Controls.style(s, u);
        return s;
    }

    private Switch toggle(String title, String pref, boolean initial) {
        Switch s = switchView(title, u.prefs.getBoolean(pref, initial));
        s.setOnCheckedChangeListener((v, checked) -> {
            u.prefs.edit().putBoolean(pref, checked).apply();
            if (!checked && pref.equals("history")) ClipHistory.clear();
            if (!checked && pref.equals("learning")) Predictions.forget(u.prefs);
        });
        page.addView(s);
        return s;
    }

    private void choices(String[] labels, int selected, IntConsumer apply) {
        LinearLayout row = u.box(false);
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            boolean active = i == selected;
            TextView v = u.text(labels[i], 14, active ? Color.WHITE : t.ink, true);
            v.setSelected(active);
            u.surface(v, active ? t.accent : t.key, 12);
            v.setOnClickListener(view -> { apply.accept(index); render(true); });
            u.slot(row, v, 1, 48, 2);
        }
        page.addView(row);
    }

    private void sample() {
        sample = gate.editor();
        sample.setHint(u.str(R.string.type_here));
        sample.setSaveEnabled(false);
        sample.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        sample.setText(draft);
        sample.setTextColor(t.ink);
        sample.setHintTextColor((t.ink & 0xffffff) | 0x99000000);
        sample.setTextSize(19);
        sample.setBackground(u.rounded(t.key, 16));
        sample.setPadding(u.dp(16), u.dp(14), u.dp(16), u.dp(14));
        sample.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sample.setMinLines(screen == HOME ? 1 : 2);
        sample.setMinHeight(u.dp(62));
        sample.setMaxLines(4);
        if (screen != HOME) {
            page.addView(sample, MATCH, WRAP);
            gap(12);
        }
    }

    private void home() {
        LinearLayout panel = u.box(true);
        var banner = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{t.accent, mix(t.accent, Color.BLACK, .28f)});
        banner.setCornerRadius(u.dp(22));
        panel.setBackground(banner);
        panel.setPadding(u.dp(14), u.dp(10), u.dp(14), u.dp(14));
        LinearLayout top = u.box(false);
        TextView status = u.text("", 14, Color.WHITE, true);
        status.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        status.setMinHeight(u.dp(44));
        gate.bind(status);
        top.addView(status, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView layout = u.text(u.layoutNames[u.layouts().current], 13, Color.WHITE, true);
        layoutBadge = layout;
        layout.setCompoundDrawables(null, null, u.glyph(R.drawable.ic_next, 14, Color.WHITE), null);
        layout.setCompoundDrawablePadding(u.dp(3));
        layout.setPadding(u.dp(10), 0, u.dp(6), 0);
        u.surface(layout, 0x2bffffff, 18);
        layout.setOnClickListener(v -> go(LAYOUTS));
        top.addView(layout, WRAP, u.dp(36));
        panel.addView(top);
        sample();
        LinearLayout.LayoutParams box = new LinearLayout.LayoutParams(MATCH, WRAP);
        box.topMargin = u.dp(8);
        panel.addView(sample, box);
        page.addView(panel, MATCH, WRAP);
        gap(9);
        heading(u.str(R.string.preferences));
        tiles(KEYBOARD, THEMES_PAGE);
        tiles(VOICE, PRIVACY);
        tiles(TUTORIAL, ABOUT);
    }

    private void tiles(int first, int second) {
        LinearLayout row = u.box(false);
        row.setGravity(Gravity.TOP);
        tile(row, first);
        row.addView(new View(this), u.dp(10), 1);
        tile(row, second);
        page.addView(row, MATCH, WRAP);
        gap(10);
    }

    private void tile(LinearLayout row, int id) {
        int title = TITLES[id], subtitle, icon, tint;
        switch (id) {
            case KEYBOARD -> {
                title = R.string.keyboard; subtitle = R.string.keyboard_summary;
                icon = R.drawable.ic_keyboard; tint = 0xff008476;
            }
            case THEMES_PAGE -> {
                subtitle = R.string.themes_summary; icon = R.drawable.ic_palette; tint = 0xff8256c7;
            }
            case VOICE -> {
                title = R.string.voice_tile; subtitle = R.string.voice_summary;
                icon = R.drawable.ic_mic; tint = 0xff326dcc;
            }
            case PRIVACY -> {
                title = R.string.privacy; subtitle = R.string.privacy_summary;
                icon = R.drawable.ic_shield; tint = 0xffb66319;
            }
            case TUTORIAL -> {
                subtitle = R.string.tutorial_summary; icon = R.drawable.ic_book; tint = 0xffba4a7c;
            }
            default -> {
                title = R.string.about_tile; subtitle = R.string.about_summary;
                icon = R.drawable.ic_info; tint = 0xff487086;
            }
        }
        LinearLayout card = u.box(true);
        card.setGravity(Gravity.TOP);
        card.setPadding(u.dp(14), u.dp(13), u.dp(14), u.dp(13));
        card.setMinimumHeight(u.dp(116));
        u.surface(card, t.key, 19);
        LinearLayout line = u.box(false);
        boolean dark = Color.luminance(t.key) < .45;
        ImageView badge = u.icon(icon, null);
        badge.setColorFilter(dark ? mix(tint, Color.WHITE, .58f) : tint);
        badge.setBackground(u.rounded(mix(t.key, tint, dark ? .30f : .12f), 12));
        line.addView(badge, u.dp(36), u.dp(36));
        line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        ImageView arrow = u.icon(R.drawable.ic_diagonal, null);
        arrow.setAlpha(.46f);
        line.addView(arrow, u.dp(18), u.dp(18));
        card.addView(line);
        TextView name = label(u.str(title), 17, true);
        name.setPadding(0, u.dp(8), 0, 0);
        card.addView(name);
        TextView detail = label(u.str(subtitle), 13, false);
        detail.setAlpha(.70f);
        card.addView(detail);
        card.setOnClickListener(v -> go(id));
        row.addView(card, new LinearLayout.LayoutParams(0, WRAP, 1));
    }

    private void layouts() {
        Layouts list = u.layouts();
        note(u.str(R.string.swipe_tip));
        for (int i = 0; i < u.layoutNames.length; i++) {
            int id = i;
            boolean active = list.active(i);
            String name = i == ARABIC ? u.str(R.string.arabic_name) : u.layoutNames[i];
            LinearLayout row = u.box(false);
            row.setPadding(u.dp(16), 0, u.dp(12), 0);
            u.surface(row, t.key, 14);
            TextView title = label(name, 17, i == list.current);
            if (active) {
                title.setOnClickListener(v -> {
                    u.save(list.select(id));
                    render(true);
                });
            } else title.setAlpha(.65f);
            row.addView(title, new LinearLayout.LayoutParams(0, MATCH, 1));
            if (i == list.current) {
                TextView current = label(u.str(R.string.selected), 13, false);
                current.setAlpha(.75f);
                row.addView(current);
            }
            Switch s = switchView("", active);
            s.setContentDescription(name);
            s.setEnabled(!active || list.count() > 1);
            s.setOnCheckedChangeListener((v, checked) -> {
                u.save(list.toggle(id));
                render(true);
            });
            if (!active) title.setOnClickListener(v -> s.performClick());
            row.addView(s, u.dp(56), WRAP);
            page.addView(row, MATCH, WRAP);
            gap(6);
        }
        note(u.str(R.string.layout_tip));
        toggle(u.str(R.string.swipe), "swipe", true);
        toggle(u.str(R.string.language_key), "languageKey", true);
    }

    private void keyboard() {
        Layouts list = u.layouts();
        java.util.StringJoiner names = new java.util.StringJoiner(" · ");
        for (int i = 0; i < u.layoutNames.length; i++) if (list.active(i)) names.add(u.layoutNames[i]);
        link(LAYOUTS, names.toString());
        heading(u.str(R.string.number_row));
        choices(new String[]{u.str(R.string.off), u.str(R.string.small), u.str(R.string.large)}, u.numberSize(), index ->
                u.prefs.edit().putInt("numberSize", index).apply());
        heading(u.str(R.string.height));
        section(() -> {
            slider(u.str(R.string.portrait), "portrait", 40, KeyboardSize.PORTRAIT_MAX, 53);
            slider(u.str(R.string.landscape), "landscape", 30, KeyboardSize.LANDSCAPE_MAX, 36);
            slider(u.str(R.string.bottom_gap), "bottomGap", 0, 48, 0);
        });
        heading(u.str(R.string.feedback));
        section(() -> {
            toggle(u.str(R.string.preview_key), "keyPreview", true);
            toggle(u.str(R.string.vibration), "haptic", false);
            toggle(u.str(R.string.sound), "sound", false);
            toggle(u.str(R.string.cursor), "cursor", true);
        });
        link(TYPING, u.str(R.string.typing_summary));
        heading(u.str(R.string.hold_actions));
        for (HoldShortcut shortcut : HoldShortcut.values()) {
            section(() -> {
                Switch control = switchView(u.str(shortcut.title), u.prefs.getBoolean(shortcut.enabled, true));
                page.addView(control);
                LinearLayout options = u.box(true);
                LinearLayout card = page;
                page.addView(options);
                page = options;
                slider(u.str(R.string.hold_duration), shortcut.duration,
                        HoldShortcut.MIN, HoldShortcut.MAX, shortcut.defaultSteps, true);
                page = card;
                options.setVisibility(control.isChecked() ? View.VISIBLE : View.GONE);
                control.setOnCheckedChangeListener((v, checked) -> {
                    u.prefs.edit().putBoolean(shortcut.enabled, checked).apply();
                    options.setVisibility(checked ? View.VISIBLE : View.GONE);
                });
            });
        }
        note(u.str(R.string.hold_help));
    }

    private void slider(String title, String key, int min, int max, int initial) {
        slider(title, key, min, max, initial, false);
    }

    private void slider(String title, String key, int min, int max, int initial, boolean halfSeconds) {
        boolean draftSetting = key.equals("hue") || key.equals("opacity");
        int start = key.equals("hue") ? hue : key.equals("opacity") ? opacity : u.prefs.getInt(key, initial);
        LinearLayout header = u.box(false);
        header.addView(label(title, 15, false), new LinearLayout.LayoutParams(0, WRAP, 1));
        var numbers = java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag(u.englishUi ? "en" : "bn-BD"));
        double unit = halfSeconds ? HoldShortcut.STEP_MS / 1000.0 : 1;
        TextView value = u.text(numbers.format(start * unit), 14, t.ink, true);
        value.setBackground(u.rounded(t.alt, 12));
        header.addView(value, u.dp(46), u.dp(27));
        page.addView(header);
        SeekBar bar = new Controls.Slider(u, key.equals("hue"));
        bar.setContentDescription(title);
        bar.setMax(max);
        bar.setMin(min);
        bar.setProgress(start);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean dragging;
            public void onProgressChanged(SeekBar v, int n, boolean user) {
                value.setText(numbers.format(n * unit));
                if (user && !dragging && !draftSetting) u.prefs.edit().putInt(key, n).apply();
                if (key.equals("hue")) { hue = n; preview(); }
                if (key.equals("opacity")) { opacity = n; preview(); }
            }
            public void onStartTrackingTouch(SeekBar v) { dragging = true; }
            public void onStopTrackingTouch(SeekBar v) {
                dragging = false;
                if (!draftSetting) u.prefs.edit().putInt(key, v.getProgress()).apply();
            }
        });
        page.addView(bar, MATCH, u.dp(48));
    }

    private void predictions() {
        link(WORDS, u.str(R.string.dictionary_summary));
        section(() -> {
            toggle(u.str(R.string.dictionary_suggestions), "dictionary", true);
            toggle(u.str(R.string.next_word), "next", true);
            toggle(u.str(R.string.suggest_emoji), "emoji", true);
            toggle(u.str(R.string.learning), "learning", false);
        });
        note(u.str(R.string.learning_tip));
        button(u.str(R.string.forget), () -> {
            Predictions.forget(u.prefs);
            toast(u.str(R.string.forgot));
        });
    }

    private EditText entry(String hint, boolean roman) {
        EditText field = gate.editor();
        field.setHint(hint);
        field.setHintTextColor(t.ink & 0xffffff | 0x99000000);
        field.setTextColor(t.ink);
        field.setBackground(u.rounded(t.key, 12));
        field.setPadding(u.dp(14), 0, u.dp(14), 0);
        field.setSaveEnabled(false);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setSingleLine();
        if (roman) field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        page.addView(field, MATCH, u.dp(52));
        gap(10);
        return field;
    }

    private void words() {
        note(u.str(R.string.shortcut_tip));
        EditText key = entry(u.str(R.string.shortcut_hint), true);
        spelling = entry(u.str(R.string.word_hint), false);
        button(u.str(R.string.add_word), () -> {
            String alias = key.getText().toString().trim();
            String word = spelling.getText().toString().trim();
            if (!alias.matches("[a-zA-Z]{1,24}") || word.isEmpty() || word.length() > 60) {
                toast(u.str(R.string.invalid_word));
                return;
            }
            u.prefs.edit().putString("alias." + alias, word).apply();
            go(WORDS);
        });
        TextView contact = u.text(u.str(R.string.contact), 15, t.ink, true);
        u.surface(contact, t.alt, 12);
        contact.setOnClickListener(v -> {
            try {
                startActivityForResult(new Intent(Intent.ACTION_PICK,
                        android.provider.ContactsContract.Contacts.CONTENT_URI), 9);
            } catch (android.content.ActivityNotFoundException unavailable) {
                toast(u.str(R.string.no_contacts));
            }
        });
        page.addView(contact, MATCH, u.dp(48));
        note(u.str(R.string.contact_tip));
        for (String name : new java.util.TreeSet<>(u.prefs.getAll().keySet())) {
            if (!name.startsWith("alias.")) continue;
            LinearLayout row = u.box(false);
            TextView text = label(name.substring(6) + "   →   " + u.prefs.getString(name, ""), 16, true);
            row.addView(text, new LinearLayout.LayoutParams(0, WRAP, 1));
            ImageView remove = u.icon(R.drawable.ic_close, u.strings.getString(R.string.remove_word, name.substring(6)));
            remove.setOnClickListener(v -> {
                u.prefs.edit().remove(name).apply();
                page.removeView(row);
            });
            row.addView(remove, u.dp(48), u.dp(48));
            page.addView(row);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK_PHOTO && screen == BUILDER) {
            photo.picking = true;
            photo.loading = ThemePhoto.pick(this, data.getData());
            watchPhoto();
            render(true);
            return;
        }
        if (request != 9 || screen != WORDS || spelling == null) return;
        var uri = data.getData();
        if (!android.provider.ContactsContract.AUTHORITY.equals(uri.getAuthority())) return;
        try (var cursor = getContentResolver().query(uri,
                new String[]{android.provider.ContactsContract.Contacts.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) spelling.setText(cursor.getString(0));
        } catch (SecurityException | IllegalArgumentException unavailable) {
            toast(u.str(R.string.unreadable_name));
        }
    }

    private void toast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void voice() {
        heading(u.str(R.string.voice_typing));
        note(u.str(R.string.voice_tip));
        if (!Dictation.available(this)) {
            note(u.str(R.string.no_recognizer));
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            button(u.str(R.string.allow_mic), () ->
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1));
        } else note(u.str(R.string.has_mic));
        section(() -> {
            toggle(u.str(R.string.continuous), "continuous", false);
            note(u.str(R.string.duration));
        });
    }

    private void privacy() {
        heading(u.str(R.string.clipboard));
        section(() -> {
            toggle(u.str(R.string.history), "history", false);
            note(u.str(R.string.history_tip));
        });
        button(u.str(R.string.clear_history), () -> {
            ClipHistory.clear();
            toast(u.str(R.string.cleared));
        });
        note(u.str(R.string.clipboard_tip));
    }

    private void themes() {
        link(BUILDER, u.str(R.string.photo_colors));
        link(STORE, u.str(R.string.local_collection));
        Switch shadow = switchView(u.str(R.string.shadows), u.keyShadows());
        shadow.setOnCheckedChangeListener((v, enabled) -> {
            u.prefs.edit().putBoolean("keyShadow", enabled).apply();
            render(true);
        });
        page.addView(shadow);
        heading(u.str(R.string.my_theme));
        java.util.List<Integer> all = new java.util.ArrayList<>();
        for (int i = 0; i < THEMES.length; i++) all.add(i);
        if (u.prefs.contains("hue")) all.add(0, THEMES.length);
        for (int i = 0; i < CATALOG.length; i++)
            if (u.prefs.getBoolean("saved" + i, false)) all.add(THEMES.length + 1 + i);
        for (int i = 0; i < all.size(); i += 2) {
            LinearLayout row = u.box(false);
            for (int j = i; j < i + 2; j++) {
                if (j >= all.size()) {
                    u.slot(row, new View(this), 1, 108, 3);
                    break;
                }
                int index = all.get(j);
                boolean selected = u.prefs.getInt("theme", 0) == index;
                Theme theme = index < THEMES.length ? THEMES[index] : index == THEMES.length ?
                        Ui.custom(u.prefs.getInt("hue", 180), u.prefs.getBoolean("dark", false)) :
                        CATALOG[index - THEMES.length - 1];
                boolean picture = index == THEMES.length && u.prefs.getBoolean("photo", false);
                LinearLayout card = miniature(theme, selected, picture);
                if (picture) ThemePhoto.load(this).thenAccept(image ->
                        card.post(() -> ThemePhoto.background(card, image, u.dp(16))));
                card.setOnClickListener(v -> {
                    u.prefs.edit().putInt("theme", index).apply();
                    render(true);
                });
                u.slot(row, card, 1, 108, 3);
            }
            page.addView(row);
        }
        gap(12);
        heading(u.str(R.string.key_corners));
        choices(new String[]{u.str(R.string.square), u.str(R.string.regular), u.str(R.string.round)}, u.prefs.getInt("shape", 1),
                n -> u.prefs.edit().putInt("shape", n).apply());
    }

    private void store() {
        note(u.str(R.string.gallery_tip));
        for (int i = 0; i < CATALOG.length; i++) {
            int index = i;
            int id = THEMES.length + 1 + i;
            boolean active = u.prefs.getInt("theme", 0) == id;
            boolean saved = u.prefs.getBoolean("saved" + i, false);
            LinearLayout line = u.box(false);
            LinearLayout card = miniature(CATALOG[i], active, false);
            card.setOnClickListener(v -> {
                u.prefs.edit().putBoolean("saved" + index, true).putInt("theme", id).apply();
                render(true);
            });
            u.slot(line, card, 2, 98, 3);
            TextView action = u.text(saved ? u.str(R.string.remove) : u.str(R.string.add), 15, t.ink, true);
            if (!saved) {
                u.leadingIcon(action, R.drawable.ic_add);
                action.setPadding(u.dp(8), 0, u.dp(8), 0);
            }
            u.surface(action, t.key, 14);
            action.setOnClickListener(v -> {
                if (!saved) card.performClick();
                else {
                    var prefs = u.prefs.edit().remove("saved" + index);
                    if (active) prefs.putInt("theme", 0);
                    prefs.apply();
                    render(true);
                }
            });
            u.slot(line, action, 1, 48, 3);
            page.addView(line);
        }
    }

    private LinearLayout miniature(Theme theme, boolean selected, boolean picture) {
        LinearLayout card = u.box(true);
        var bg = u.rounded(theme.base, 16);
        bg.setStroke(u.dp(selected ? 2 : 1), selected ? theme.accent : 0x30888888);
        card.setBackground(bg);
        card.setPadding(u.dp(9), u.dp(7), u.dp(9), u.dp(7));
        card.setSelected(selected);
        card.setContentDescription(u.str(theme.name));
        for (int r = 0; r < 3; r++) {
            LinearLayout keys = u.box(false);
            for (int c = 0; c < (r == 2 ? 3 : 7); c++) {
                View key = new View(this);
                int color = r != 2 || c == 1 ? theme.key : c == 0 ? theme.alt : theme.accent;
                key.setBackground(u.keyFace(color, u.radius() / 3,
                        picture ? u.prefs.getInt("opacity", 68) : 100));
                u.slot(keys, key, r == 2 && c == 1 ? 3 : 1, 15, 1);
            }
            card.addView(keys);
        }
        TextView name = u.text(u.str(theme.name), 15, theme.ink, true);
        if (picture) {
            name.setBackground(u.rounded(theme.base, 8));
            name.setPadding(u.dp(6), 0, u.dp(6), 0);
        }
        if (selected) u.leadingIcon(name, R.drawable.ic_check);
        card.addView(name, WRAP, WRAP);
        return card;
    }

    private void beginTheme() {
        hue = u.prefs.getInt("hue", 180);
        customDark = u.prefs.getBoolean("dark", false);
        opacity = u.prefs.getInt("opacity", 68);
        photo = new PhotoDraft();
        if (u.prefs.getBoolean("photo", false)) {
            photo.loading = ThemePhoto.load(this);
            watchPhoto();
        }
    }

    private void choosePhoto() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try {
            startActivityForResult(picker, PICK_PHOTO);
        } catch (android.content.ActivityNotFoundException e) {
            toast(u.str(R.string.no_picker));
        }
    }

    private void watchPhoto() {
        PhotoDraft draftPhoto = photo;
        var main = new android.os.Handler(getMainLooper());
        if (photo.loading != null) photo.loading.whenComplete((bitmap, error) -> main.post(() -> {
            if (isDestroyed() || isFinishing() || draftPhoto != photo) return;
            photo.loading = null;
            if (bitmap == null) toast(u.str(R.string.photo_error));
            else {
                photo.changed |= photo.picking;
                photo.image = bitmap;
            }
            render(true);
        }));
        if (photo.saving != null) photo.saving.whenComplete((saved, error) -> main.post(() -> {
            if (isDestroyed() || isFinishing() || draftPhoto != photo) return;
            photo.saving = null;
            if (Boolean.TRUE.equals(saved)) applyTheme();
            else {
                toast(u.str(R.string.save_error));
                render(true);
            }
        }));
    }

    private void applyTheme() {
        u.prefs.edit().putInt("theme", THEMES.length).putInt("hue", hue)
                .putBoolean("dark", customDark).putInt("opacity", opacity)
                .putBoolean("photo", photo.image != null).apply();
        go(THEMES_PAGE);
    }

    private void builder() {
        preview = u.box(true);
        preview.setPadding(u.dp(8), u.dp(8), u.dp(8), u.dp(8));
        page.addView(preview, MATCH, u.dp(154));
        if (photo.image != null) {
            preview.setBackground(u.rounded(Ui.custom(hue, customDark).base, 16));
            ThemePhoto.background(preview, photo.image, u.dp(16));
        }
        for (String letters : new String[]{"qwertyui", "asdfghj", "zxcvbn"}) {
            LinearLayout row = u.box(false);
            int inset = u.dp((8 - letters.length()) * 15);
            row.setPadding(inset, 0, inset, 0);
            for (int i = 0; i < letters.length(); i++) {
                TextView key = u.keyText(letters.substring(i, i + 1), 16, t.ink, false);
                key.setClickable(true);
                key.setSoundEffectsEnabled(false);
                u.slot(row, key, 1, 40, 2);
            }
            preview.addView(row);
        }
        preview();
        gap(12);
        if (photo.loading != null || photo.saving != null) {
            note(photo.loading != null ? u.str(R.string.loading_photo) : u.str(R.string.saving_theme));
            return;
        }
        LinearLayout actions = u.box(false);
        TextView pick = u.text(photo.image == null ? u.str(R.string.choose_photo) : u.str(R.string.change_photo), 16, t.ink, true);
        u.leadingIcon(pick, R.drawable.ic_photo);
        pick.setPadding(u.dp(16), 0, u.dp(16), 0);
        u.surface(pick, t.key, 14);
        pick.setOnClickListener(v -> choosePhoto());
        u.slot(actions, pick, 1, 48, 2);
        if (photo.image != null) {
            TextView remove = u.text(u.str(R.string.remove_photo), 15, t.ink, true);
            u.surface(remove, t.alt, 14);
            remove.setOnClickListener(v -> {
                photo.image = null;
                photo.changed = true;
                render(true);
            });
            u.slot(actions, remove, .65f, 48, 2);
        }
        page.addView(actions);
        gap(12);
        if (photo.image != null) slider(u.str(R.string.opacity), "opacity", 50, 95, 68);
        slider(u.str(R.string.hue), "hue", 0, 359, 180);
        choices(new String[]{u.str(R.string.light), u.str(R.string.dark)}, customDark ? 1 : 0, i -> customDark = i == 1);
        gap(20);
        button(u.str(R.string.apply_theme), () -> {
            if (!photo.changed) { applyTheme(); return; }
            photo.saving = ThemePhoto.save(this, photo.image);
            watchPhoto();
            render(true);
        });
    }

    private void preview() {
        Theme theme = Ui.custom(hue, customDark);
        if (photo.image == null) preview.setBackground(u.rounded(theme.base, 16));
        int alpha = photo.image == null ? 100 : opacity;
        for (int r = 0; r < preview.getChildCount(); r++) {
            LinearLayout row = (LinearLayout) preview.getChildAt(r);
            for (int i = 0; i < row.getChildCount(); i++) {
                TextView key = (TextView) row.getChildAt(i);
                key.setTextColor(theme.ink);
                key.setBackground(u.keyFace(theme.key, u.radius(), alpha));
            }
        }
    }

    private void tutorial() {
        heading(u.str(R.string.step_enable));
        note(u.str(R.string.setup_tip));
        heading(u.str(R.string.step_practice));
        choices(java.util.Arrays.copyOf(u.layoutNames, ENGLISH), lesson, i -> {
            lesson = i;
            Layouts list = u.layouts();
            if (list.active(i)) u.save(list.select(i));
        });
        note(u.str(EXAMPLES[lesson]));
        if (!u.layouts().active(lesson)) {
            button(u.strings.getString(R.string.enable_layout, u.layoutNames[lesson]), () -> {
                u.save(u.layouts().toggle(lesson).select(lesson));
                render(true);
            });
        }
        sample();
        heading(u.str(R.string.step_layouts));
        note(u.str(R.string.layout_help));
        heading(u.str(R.string.step_emoji));
        note(u.str(R.string.emoji_tip));
        heading(u.str(R.string.step_tools));
        note(u.str(R.string.tools_tip));
        link(VOICE, u.str(R.string.voice_setup));
        link(PRIVACY, u.str(R.string.clipboard_history));
    }

    private void about() {
        String version;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            version = "";
        }
        heading(u.str(R.string.app_name) + "  ·  " + version);
        note(u.str(R.string.app_description));
        heading(u.str(R.string.your_data));
        note(u.str(R.string.privacy_details));
        note(u.str(R.string.voice_privacy));
        link(LICENSES, u.str(R.string.license_summary));
    }

    private void licenses() {
        for (String name : new String[]{"okkhor", "upodesh", "jatiya", "unicode"}) {
            heading(name);
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    getAssets().open("LICENSE-" + name + ".txt"), java.nio.charset.StandardCharsets.UTF_8))) {
                StringBuilder text = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) text.append(line).append('\n');
                note(text.toString());
            } catch (IOException e) {
                note(u.str(R.string.license_error));
            }
        }
    }
}
