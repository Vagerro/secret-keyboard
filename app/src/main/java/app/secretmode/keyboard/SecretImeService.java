package app.secretmode.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import app.secretmode.keyboard.core.Key;
import app.secretmode.keyboard.core.Layer;
import app.secretmode.keyboard.core.Scrambler;
import app.secretmode.keyboard.core.SecretState;
import app.secretmode.keyboard.core.SeedWords;

public final class SecretImeService extends InputMethodService implements KeyboardView.Listener {
    private final SecureRandom random = new SecureRandom();
    private final Scrambler scrambler = new Scrambler(random);
    private final SecretState state = new SecretState();
    private Prefs prefs;
    private KeyboardView view;
    private Layer layer = Layer.EN;
    private int shift;
    private String pkg = "";

    // Seed phrase input
    private boolean seed;
    private SeedWords words;
    private String prefix = "";
    private int seedCount;

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
    }

    @Override
    public View onCreateInputView() {
        view = new KeyboardView(this, scrambler, random, this);
        refresh();
        return view;
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false; // the full-screen editor would show the typed text in large print
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (!restarting) {
            pkg = info.packageName == null ? "" : info.packageName;
            state.onNewField(isAuto(info));
            scrambler.setMode(prefs.mode());
            scrambler.reset();
            layer = firstLayer(info.inputType);
            shift = 0;
            prefix = "";
            seedCount = 0;
        }
        autoCaps();
        refresh();
    }

    @Override
    public void onFinishInputView(boolean finishing) {
        super.onFinishInputView(finishing);
        if (view != null) view.cancelTouch();
        scrambler.reset();
    }

    private boolean isAuto(EditorInfo info) {
        return prefs.apps().contains(pkg) || prefs.auto() && isPassword(info.inputType);
    }

    static boolean isPassword(int type) {
        int cls = type & InputType.TYPE_MASK_CLASS, v = type & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_TEXT) {
            return v == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                    || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
        }
        return cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    }

    private Layer firstLayer(int type) {
        int cls = type & InputType.TYPE_MASK_CLASS;
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                || cls == InputType.TYPE_CLASS_DATETIME) return Layer.PIN;
        return letters();
    }

    private Layer letters() {
        if (seed && state.isOn()) return Layer.SEED;
        return prefs.russian() ? Layer.RU : Layer.EN;
    }

    private void refresh() {
        Window w = getWindow() == null ? null : getWindow().getWindow();
        if (w != null) {
            // Hides the keyboard, not the app being typed into, from screenshots and recordings.
            w.setFlags(state.isOn() ? WindowManager.LayoutParams.FLAG_SECURE : 0,
                    WindowManager.LayoutParams.FLAG_SECURE);
            if (Build.VERSION.SDK_INT >= 30 && w.getInsetsController() != null) {
                boolean night = (getResources().getConfiguration().uiMode
                        & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
                int light = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                w.getInsetsController().setSystemBarsAppearance(state.isOn() || night ? 0 : light, light);
            }
        }
        if (view != null) view.setSeedCount(seedCount);
        if (view != null) view.show(layer, state.isOn(), shift, prefs.decoy());
    }

    private void autoCaps() {
        if (state.isOn() || shift == 2) return;
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        boolean caps = ic != null && ei != null && ei.inputType != InputType.TYPE_NULL
                && ic.getCursorCapsMode(ei.inputType) != 0;
        shift = caps ? 1 : 0;
    }

    @Override
    public void onKey(Key.Type type, char c) {
        switch (type) {
            case CHAR:
            case FIXED:
                commit(c);
                break;
            case SPACE:
                commit(' ');
                break;
            case DELETE:
                if (layer == Layer.SEED && seedDelete()) break;
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); // also deletes a selection
                autoCaps();
                break;
            case ENTER:
                if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
                autoCaps();
                break;
            case SHIFT:
                if (layer == Layer.SEED) break;
                if (layer == Layer.NUM) layer = Layer.SYM;
                else if (layer == Layer.SYM) layer = Layer.NUM;
                else shift = (shift + 1) % 3;
                break;
            case LAYER:
                layer = layer.letters() ? Layer.NUM : letters();
                break;
            case LANG:
                nextLanguage();
                layer = letters();
                break;
            case LOCK:
                toggleSecret();
                break;
        }
        refresh();
    }

    @Override
    public boolean onLongPress(Key.Type type) {
        switch (type) {
            case SPACE:
                toggleSecret();
                refresh();
                return true;
            case LOCK:
                toggleApp();
                refresh();
                return true;
            case LANG:
                InputMethodManager m = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (m != null) m.showInputMethodPicker();
                return true;
            default:
                return false;
        }
    }

    /** EN, then seed words (only in Secret Mode), then RU. */
    private void nextLanguage() {
        prefix = "";
        if (seed && state.isOn()) {
            seed = false;
            prefs.russian(true);
        } else if (state.isOn() && !prefs.russian()) {
            seed = true;
        } else {
            prefs.russian(!prefs.russian());
        }
    }

    private SeedWords words() {
        if (words == null) {
            List<String> list = new ArrayList<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    getResources().openRawResource(R.raw.bip39_english), StandardCharsets.US_ASCII))) {
                for (String s; (s = r.readLine()) != null; ) if (!s.isEmpty()) list.add(s);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            words = new SeedWords(list);
        }
        return words;
    }

    private void seedKey(char c) {
        InputConnection ic = getCurrentInputConnection();
        scrambler.onCharCommitted(); // also after a refused letter
        if (ic == null) return;
        checkPrefix(ic);
        String word = null;
        if (c == ' ') {
            if (words().isWord(prefix)) word = prefix;
        } else if (words().hasPrefix(prefix + c)) {
            prefix += c;
            ic.commitText(String.valueOf(c), 1);
            word = words().complete(prefix);
            if (word == null) return;
        }
        if (word == null) {
            if (view != null) view.flashRejected();
            return;
        }
        ic.commitText(word.substring(prefix.length()) + " ", 1);
        prefix = "";
        seedCount++;
    }

    /** Forgets the started word if the cursor was moved away from it. */
    private void checkPrefix(InputConnection ic) {
        if (prefix.isEmpty()) return;
        CharSequence before = ic.getTextBeforeCursor(prefix.length(), 0);
        if (before != null && !prefix.contentEquals(before)) prefix = "";
    }

    /** Between words deletes the whole last word. Returns false if an ordinary delete is needed. */
    private boolean seedDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        checkPrefix(ic);
        if (!prefix.isEmpty()) {
            prefix = prefix.substring(0, prefix.length() - 1);
            return false;
        }
        CharSequence before = ic.getTextBeforeCursor(10, 0);
        if (before == null || before.length() < 2 || before.charAt(before.length() - 1) != ' ') return false;
        String s = before.subSequence(0, before.length() - 1).toString();
        String last = s.substring(s.lastIndexOf(' ') + 1);
        if (!words().isWord(last)) return false;
        ic.deleteSurroundingText(last.length() + 1, 0);
        if (seedCount > 0) seedCount--;
        return true;
    }

    private void commit(char c) {
        if (layer == Layer.SEED) {
            seedKey(c);
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(String.valueOf(c), 1);
        scrambler.onCharCommitted();
        if (shift == 1) shift = 0;
        autoCaps();
    }

    private void toggleSecret() {
        state.toggle();
        scrambler.reset();
        if (shift == 1) shift = 0;
        prefix = "";
        if (!state.isOn()) seed = false;
        if (layer.letters()) layer = letters();
    }

    private void toggleApp() {
        if (pkg.isEmpty()) return;
        Set<String> apps = prefs.apps();
        boolean added = apps.add(pkg);
        if (!added) apps.remove(pkg);
        prefs.apps(apps);
        EditorInfo ei = getCurrentInputEditorInfo();
        state.setAuto(added || ei != null && isAuto(ei));
        scrambler.reset();
        Toast.makeText(this, added ? R.string.app_added : R.string.app_removed, Toast.LENGTH_SHORT).show();
    }
}
