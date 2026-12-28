package app.secretmode.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import app.secretmode.keyboard.core.Scrambler;

/** Settings only. Nothing that was typed is ever stored. */
final class Prefs {
    private final SharedPreferences p;

    Prefs(Context c) {
        p = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    boolean auto() { return p.getBoolean("auto", true); }
    void auto(boolean v) { p.edit().putBoolean("auto", v).apply(); }

    Scrambler.Mode mode() {
        int i = p.getInt("mode", 0);
        Scrambler.Mode[] all = Scrambler.Mode.values();
        return i >= 0 && i < all.length ? all[i] : Scrambler.Mode.SHIFT;
    }
    void mode(Scrambler.Mode v) { p.edit().putInt("mode", v.ordinal()).apply(); }

    boolean decoy() { return p.getBoolean("decoy", false); }
    void decoy(boolean v) { p.edit().putBoolean("decoy", v).apply(); }

    boolean russian() { return p.getBoolean("russian", false); }
    void russian(boolean v) { p.edit().putBoolean("russian", v).apply(); }

    Set<String> apps() {
        return new HashSet<>(p.getStringSet("apps", Collections.<String>emptySet()));
    }
    void apps(Set<String> v) { p.edit().putStringSet("apps", v).apply(); }
}
