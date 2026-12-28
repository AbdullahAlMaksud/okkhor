package com.abdullahalmaksud.okkhor;

import android.content.Context;
import static com.abdullahalmaksud.okkhor.Layouts.*;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

class Ui {
    static final int MATCH = -1, WRAP = -2;
    static final Theme[] THEMES = {
        new Theme(R.string.olive, 0xffe3f0eb, 0xffffffff, 0xffc7e2da, 0xff103f38, 0xff00796b),
        new Theme(R.string.night, 0xff111b25, 0xff23313e, 0xff32485a, 0xffedf5ff, 0xff197485),
        new Theme(R.string.kash, 0xffe9edf2, 0xffffffff, 0xffd5dee9, 0xff1e3046, 0xff345c93),
        new Theme(R.string.shiuli, 0xffffefdf, 0xfffffcf7, 0xfff8d5b8, 0xff52280f, 0xffa74515),
        new Theme(R.string.aparajita, 0xffeae6fb, 0xfffcfaff, 0xffd8cff3, 0xff372863, 0xff6444ad),
        new Theme(R.string.rose, 0xff311c2a, 0xff4a293c, 0xff653b50, 0xffffedf5, 0xffaa3864),
        new Theme(R.string.ink, 0xff000000, 0xff171717, 0xff303030, 0xfffafafa, 0xff3c609b),
        new Theme(R.string.ocean, 0xffe0f0fa, 0xfff8fdff, 0xffbccfe8, 0xff112d4c, 0xff0062a4)
    };

    static final Theme[] CATALOG = {
        new Theme(R.string.boishakh, 0xfffae0db, 0xfffff9ed, 0xffffbfb7, 0xff5d141a, 0xffb52d32),
        new Theme(R.string.rain, 0xff112331, 0xff23394b, 0xff304e65, 0xffe8f8ff, 0xff116e9b),
        new Theme(R.string.autumn, 0xffddedff, 0xfff9fbff, 0xffbed9f7, 0xff132c48, 0xff1958b5),
        new Theme(R.string.hemanta, 0xfff5ebca, 0xfffffcf2, 0xffebd8a0, 0xff443514, 0xff815522),
        new Theme(R.string.winter, 0xffedf0f0, 0xffffffff, 0xffd1dadd, 0xff2e3a3f, 0xff415666),
        new Theme(R.string.spring, 0xfff3f3d4, 0xfffcffed, 0xffd2e6ab, 0xff274820, 0xff467726),
        new Theme(R.string.dusk, 0xff281c3c, 0xff3c295b, 0xff583977, 0xfffaf2ff, 0xff8552ab),
        new Theme(R.string.sundarbans, 0xff102820, 0xff1d4031, 0xff285540, 0xffe9fff2, 0xff227350)
    };

    static class Theme {
        final int name;
        final int base, key, alt, ink, accent;
        Theme(int name, int base, int key, int alt, int ink, int accent) {
            this.name = name;
            this.base = base;
            this.key = key;
            this.alt = alt;
            this.ink = ink;
            this.accent = accent;
        }
    }

    final Context context;
    final SharedPreferences prefs;
    final Theme t;
    final boolean englishUi;
    final android.content.res.Resources strings;
    final String[] layoutNames;

    String str(int id) { return strings.getString(id); }
    final boolean photo;
    final int keyOpacity;

    Ui(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences("keyboard", Context.MODE_PRIVATE);
        englishUi = prefs.getBoolean("englishUi", false);
        var config = new android.content.res.Configuration(context.getResources().getConfiguration());
        config.setLocale(java.util.Locale.forLanguageTag(englishUi ? "en" : "bn-BD"));
        strings = context.createConfigurationContext(config).getResources();
        layoutNames = new String[]{str(R.string.phonetic), str(R.string.national), str(R.string.alphabet),
                str(R.string.probhat), "English", "العربية", str(R.string.chakma)};
        t = selectedTheme();
        photo = prefs.getInt("theme", 0) == THEMES.length && prefs.getBoolean("photo", false);
        keyOpacity = photo ? prefs.getInt("opacity", 68) : 100;
    }

    static Theme custom(int hue, boolean dark) {
        return new Theme(R.string.my_theme, color(hue, .09f, dark ? .12f : .96f),
                color(hue, .05f, dark ? .21f : 1f), color(hue, .19f, dark ? .32f : .88f),
                dark ? Color.WHITE : color(hue, .6f, .22f), color(hue, .84f, .50f));
    }

    private static int color(int hue, float saturation, float value) {
        return Color.HSVToColor(new float[]{hue, saturation, value});
    }

    Theme selectedTheme() {
        int index = prefs.getInt("theme", 0);
        if (index > THEMES.length && index <= THEMES.length + CATALOG.length)
            return CATALOG[index - THEMES.length - 1];
        return index == THEMES.length ?
                custom(prefs.getInt("hue", 180), prefs.getBoolean("dark", false)) : THEMES[index];
    }

    Layouts layouts() {
        // Older versions stored a Bengali layout, a separate English flag and two add-ons.
        int mask = prefs.getInt("activeLayouts", -1);
        if (mask == -1) {
            mask = Layouts.DEFAULT;
            if (prefs.getBoolean("arabic", false)) mask |= 1 << ARABIC;
            if (prefs.getBoolean("chakma", false)) mask |= 1 << CHAKMA;
            int old = prefs.getInt("layout", PHONETIC);
            return new Layouts(mask, prefs.getBoolean("english", false) ? ENGLISH : old, old);
        }
        return new Layouts(mask, prefs.getInt("currentLayout", PHONETIC),
                prefs.getInt("lastScript", PHONETIC));
    }

    void save(Layouts layouts) {
        prefs.edit().putInt("activeLayouts", layouts.mask)
                .putInt("currentLayout", layouts.current).putInt("lastScript", layouts.previous).apply();
    }

    int numberSize() {
        return prefs.getInt("numberSize", prefs.getBoolean("numbers", false) ? 1 : 0);
    }

    int radius() {
        return switch (prefs.getInt("shape", 1)) { case 0 -> 2; case 2 -> 22; default -> 8; };
    }

    int height(int rows) {
        var cfg = context.getResources().getConfiguration();
        boolean wide = cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int requested = prefs.getInt(wide ? "landscape" : "portrait", wide ? 36 : 53);
        return KeyboardSize.height(requested, cfg.screenHeightDp, prefs.getInt("bottomGap", 0), rows, wide);
    }

    int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    LinearLayout box(boolean vertical) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        return box;
    }

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    void surface(View view, int color, int radius) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x42808080),
                rounded(color, radius), rounded(0xffffffff, radius)));
    }

    boolean keyShadows() {
        return prefs.getBoolean("keyShadow", true);
    }

    Drawable keyFace(int color, int radius, int opacity) {
        return new KeyFace(color, dp(radius), opacity, keyShadows() ? dp(2) : 0);
    }

    void keySurface(View view, int color) {
        view.setBackground(keyFace(color, radius(), color == t.accent ? 100 : keyOpacity));
    }

    ImageView icon(int resource, String description) {
        return styleIcon(new ImageView(context), resource, description);
    }

    ImageView keyIcon(int resource, String description) {
        return styleIcon(new KeyFace.Icon(context), resource, description);
    }

    private ImageView styleIcon(ImageView view, int resource, String description) {
        view.setImageResource(resource);
        view.setImageTintList(ColorStateList.valueOf(t.ink));
        view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        view.setContentDescription(description);
        return view;
    }

    Drawable glyph(int resource, int size, int color) {
        Drawable drawable = context.getDrawable(resource).mutate();
        drawable.setTint(color);
        drawable.setBounds(0, 0, dp(size), dp(size));
        return drawable;
    }

    void leadingIcon(TextView text, int resource) {
        text.setCompoundDrawables(glyph(resource, 18, text.getCurrentTextColor()), null, null, null);
        text.setCompoundDrawablePadding(dp(6));
    }

    TextView text(String value, int size, int color, boolean bold) {
        return styleText(new TextView(context), value, size, color, bold);
    }

    TextView keyText(String value, int size, int color, boolean bold) {
        return styleText(new KeyFace.Letter(context), value, size, color, bold);
    }

    private TextView styleText(TextView v, String value, int size, int color, boolean bold) {
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    void slot(LinearLayout row, View view, float weight, int height, int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(height), weight);
        p.setMargins(dp(margin), dp(margin), dp(margin), dp(margin));
        row.addView(view, p);
    }
}
