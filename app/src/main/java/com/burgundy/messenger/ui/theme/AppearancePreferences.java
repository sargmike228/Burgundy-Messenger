package com.burgundy.messenger.ui.theme;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Persists and applies the user's appearance preference for the whole app. */
public final class AppearancePreferences {
    private static final String PREFERENCES = "appearance";
    private static final String KEY_MODE = "theme_mode";

    public enum Mode {
        SYSTEM("system", "Системная", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
        LIGHT("light", "Светлая", AppCompatDelegate.MODE_NIGHT_NO),
        DARK("dark", "Тёмная", AppCompatDelegate.MODE_NIGHT_YES);

        public final String key;
        public final String label;
        final int appCompatValue;

        Mode(String key, String label, int appCompatValue) {
            this.key = key;
            this.label = label;
            this.appCompatValue = appCompatValue;
        }
    }

    private AppearancePreferences() { }

    public static Mode getMode(Context context) {
        String saved = preferences(context).getString(KEY_MODE, Mode.SYSTEM.key);
        for (Mode mode : Mode.values()) {
            if (mode.key.equals(saved)) return mode;
        }
        return Mode.SYSTEM;
    }

    public static void applySavedMode(Context context) {
        AppCompatDelegate.setDefaultNightMode(getMode(context).appCompatValue);
    }

    public static void setMode(Context context, Mode mode) {
        Mode selected = mode == null ? Mode.SYSTEM : mode;
        preferences(context).edit().putString(KEY_MODE, selected.key).apply();
        AppCompatDelegate.setDefaultNightMode(selected.appCompatValue);
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
