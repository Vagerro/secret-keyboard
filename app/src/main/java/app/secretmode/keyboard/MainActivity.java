package app.secretmode.keyboard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import app.secretmode.keyboard.core.Scrambler;

public final class MainActivity extends Activity {
    private Prefs prefs;
    private ScrollView root;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.main);
        prefs = new Prefs(this);
        root = findViewById(R.id.root);
        root.addOnLayoutChangeListener((v, l, t, rt, b, ol, ot, or, ob) -> {
            if (rt - l != or - ol || b - t != ob - ot) v.post(this::showFocusedField);
        });
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, in) -> {
                Insets b = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                v.post(this::showFocusedField);
                return in;
            });
        }
        findViewById(R.id.enable).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        findViewById(R.id.choose).setOnClickListener(v -> {
            InputMethodManager m = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (m != null) m.showInputMethodPicker();
        });
        Switch auto = findViewById(R.id.auto), decoy = findViewById(R.id.decoy);
        auto.setChecked(prefs.auto());
        decoy.setChecked(prefs.decoy());
        auto.setOnCheckedChangeListener((b, v) -> prefs.auto(v));
        int[] ids = {R.id.mode_shift, R.id.mode_full, R.id.mode_once}; // same order as Scrambler.Mode
        RadioGroup modes = findViewById(R.id.modes);
        modes.check(ids[prefs.mode().ordinal()]);
        modes.setOnCheckedChangeListener((g, id) -> {
            for (int i = 0; i < ids.length; i++) if (ids[i] == id) prefs.mode(Scrambler.Mode.values()[i]);
        });
        decoy.setOnCheckedChangeListener((b, v) -> prefs.decoy(v));
        findViewById(R.id.apps_clear).setOnClickListener(v -> {
            prefs.apps(Collections.<String>emptySet());
            showApps();
        });
    }

    /** Keeps the active field between the status bar and the keyboard, for example after rotation. */
    private void showFocusedField() {
        View f = root.findFocus();
        if (f == null || f == root) return;
        Rect r = new Rect(0, 0, f.getWidth(), f.getHeight());
        root.offsetDescendantRectToMyCoords(f, r);
        int top = root.getScrollY() + root.getPaddingTop();
        int bottom = root.getScrollY() + root.getHeight() - root.getPaddingBottom();
        if (r.top < top) root.scrollBy(0, r.top - top);
        else if (r.bottom > bottom) root.scrollBy(0, Math.min(r.bottom - bottom, r.top - top));
    }

    @Override
    protected void onResume() {
        super.onResume();
        showApps();
    }

    private void showApps() {
        Set<String> apps = new TreeSet<>(prefs.apps());
        TextView list = findViewById(R.id.apps_list);
        list.setText(apps.isEmpty() ? getString(R.string.apps_none) : String.join("\n", apps));
        findViewById(R.id.apps_clear).setVisibility(apps.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
