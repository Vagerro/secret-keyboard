package app.secretmode.keyboard;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import app.secretmode.keyboard.core.Geometry;
import app.secretmode.keyboard.core.Key;
import app.secretmode.keyboard.core.Layer;
import app.secretmode.keyboard.core.Scrambler;

/** Draws the keys and turns touches into key presses. In Secret Mode a press leaves no visible trace. */
@SuppressLint("ViewConstructor")
final class KeyboardView extends View {
    interface Listener {
        void onKey(Key.Type type, char c);
        /** Returns true if the long press was used up and the release must do nothing. */
        boolean onLongPress(Key.Type type);
    }

    private static final int MINT = 0xFFB8F5D0;
    private static final int LONG_PRESS_MS = 500, REPEAT_MS = 60, DECOY_MS = 160;

    private final Listener listener;
    private final Scrambler scrambler;
    private final Random random;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;
    private final Set<Integer> decoys = new HashSet<>();

    private List<Key> keys = Collections.emptyList();
    private Layer layer = Layer.EN;
    private boolean secret, decoyOn;
    private int shift; // 0 off, 1 next letter, 2 caps lock
    private int navInset, reportedInset;
    private int seedCount;
    private boolean rejected;

    private Key active;
    private char activeChar;
    private int activePointer = -1;
    private boolean repeated; // delete already fired while held

    private final Runnable longPress = this::handleLongPress;
    private final Runnable updateNavInset = this::updateNavInset;
    private final Runnable clearRejected = () -> { rejected = false; invalidate(); };
    private final Runnable clearDecoys = () -> { decoys.clear(); invalidate(); };

    KeyboardView(Context c, Scrambler scrambler, Random random, Listener listener) {
        super(c);
        this.scrambler = scrambler;
        this.random = random;
        this.listener = listener;
        dp = getResources().getDisplayMetrics().density;
        paint.setTextAlign(Paint.Align.CENTER);
        setContentDescription(c.getString(R.string.kb));
    }

    void show(Layer layer, boolean secret, int shift, boolean decoyOn) {
        boolean moved = layer != this.layer || secret != this.secret;
        this.layer = layer;
        this.secret = secret;
        this.shift = shift;
        this.decoyOn = decoyOn;
        // Ignore taps that arrive through another app's overlay window.
        setFilterTouchesWhenObscured(secret);
        if (moved || keys.isEmpty()) rebuild();
        post(updateNavInset);
        invalidate();
    }

    void setSeedCount(int n) {
        seedCount = n;
        invalidate();
    }

    /** The letter does not continue any seed word. */
    void flashRejected() {
        rejected = true;
        removeCallbacks(clearRejected);
        postDelayed(clearRejected, 200);
        invalidate();
    }

    void cancelTouch() {
        removeCallbacks(longPress);
        active = null;
        activePointer = -1;
        invalidate();
    }

    private void rebuild() {
        float h = getHeight() - navInset - 12 * dp;
        if (getWidth() > 0 && h > 0) keys = Geometry.build(layer, secret, getWidth(), h);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        boolean wide = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int h = Math.round((wide ? 42 : 54) * 4 * dp + 12 * dp) + navInset;
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        cancelTouch();
        rebuild();
        invalidate();
    }

    /** From Android 15 the keyboard window can extend under the navigation bar. */
    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 30) {
            reportedInset = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            updateNavInset();
        }
        return super.onApplyWindowInsets(insets);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestApplyInsets();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        post(updateNavInset);
    }

    /** Some phones do not report the inset to the keyboard, so the overlap is also measured. */
    private void updateNavInset() {
        if (Build.VERSION.SDK_INT < 30 || !isAttachedToWindow()) return;
        int inset = Math.max(reportedInset, measuredOverlap());
        if (inset != navInset) {
            navInset = inset;
            requestLayout();
        }
    }

    @TargetApi(30)
    private int measuredOverlap() {
        WindowManager wm = getContext().getSystemService(WindowManager.class);
        if (wm == null || getHeight() == 0) return 0;
        WindowMetrics screen = wm.getMaximumWindowMetrics();
        int nav = screen.getWindowInsets()
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        int[] at = new int[2];
        getLocationOnScreen(at);
        // The keyboard is anchored at the bottom, so growing upwards does not change this value.
        int overlap = at[1] + getHeight() - (screen.getBounds().bottom - nav);
        return Math.max(0, Math.min(nav, overlap));
    }

    // ---- drawing

    @Override
    protected void onDraw(Canvas c) {
        boolean dark = secret || (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        c.drawColor(rejected ? 0xFF8C1D18 : secret ? 0xFF0C0C0C : dark ? 0xFF1E1E20 : 0xFFE2E3E6);
        int ink = dark ? 0xFFF2F2F2 : 0xFF111111;
        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            boolean plain = k.type == Key.Type.CHAR || k.type == Key.Type.SPACE || k.type == Key.Type.FIXED;
            int bg = dark ? (plain ? 0xFF38383C : 0xFF29292C) : (plain ? 0xFFFFFFFF : 0xFFC6C9CF);
            int fg = ink;
            if (k == active && !secret || decoys.contains(i)) bg = 0xFF85858C;
            if (k.type == Key.Type.LOCK && secret || k.type == Key.Type.SHIFT && shift > 0 && layer.letters()) {
                bg = MINT;
                fg = 0xFF0C0C0C;
            }
            rect.set(k.x + 2 * dp, k.y + 3.5f * dp + 4 * dp, k.x + k.w - 2 * dp, k.y + k.h - 3.5f * dp + 4 * dp);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(bg);
            c.drawRoundRect(rect, 7 * dp, 7 * dp, paint);
            paint.setColor(fg);
            if (k.type == Key.Type.LOCK) {
                drawLock(c);
                continue;
            }
            String s = label(k);
            boolean icon = k.type == Key.Type.ENTER || k.type == Key.Type.SHIFT && layer.letters() && layer != Layer.SEED;
            paint.setTextSize((icon ? 28 : plain ? 22 : 16) * dp);
            paint.setFakeBoldText(icon);
            c.drawText(s, rect.centerX(), rect.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }

    private void drawLock(Canvas c) {
        float x = rect.centerX(), y = rect.centerY();
        c.drawRoundRect(x - 8 * dp, y - dp, x + 8 * dp, y + 10 * dp, 2 * dp, 2 * dp, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.2f * dp);
        c.drawArc(x - 5 * dp, y - 9 * dp, x + 5 * dp, y + 5 * dp, 180, 180, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private String label(Key k) {
        switch (k.type) {
            case CHAR:
            case FIXED:
                char ch = resolve(k);
                return ch == ' ' ? "␣" : String.valueOf(ch);
            case SHIFT: return layer == Layer.SEED ? "#" + seedCount : layer == Layer.NUM ? "#+=" : layer == Layer.SYM ? "123" : shift == 2 ? "⇪" : "⇧";
            case DELETE: return "⌫";
            case LAYER: return layer.letters() ? "123" : "abc";
            case LANG: return layer == Layer.SEED ? "SEED" : layer == Layer.RU ? "RU" : "EN";
            case ENTER: return "↵";
            default: return "";
        }
    }

    private char resolve(Key k) {
        if (k.type == Key.Type.FIXED) return k.fixed;
        if (k.type != Key.Type.CHAR) return 0;
        char ch = scrambler.charAt(layer, k.slot, secret);
        return shift > 0 && layer.letters() ? Character.toUpperCase(ch) : ch;
    }

    // ---- touch

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                Key k = find(e.getX(i), e.getY(i));
                // Fix the character now: releasing the previous finger may move the letters.
                char ch = k == null ? 0 : resolve(k);
                if (active != null) release();
                if (k != null) press(k, ch, e.getPointerId(i));
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (active != null) {
                    int p = e.findPointerIndex(activePointer);
                    // Sliding off the key cancels it.
                    if (p >= 0 && !near(active, e.getX(p), e.getY(p))) cancelTouch();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (active != null && e.getPointerId(i) == activePointer) release();
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelTouch();
                return true;
            default:
                return true;
        }
    }

    private Key find(float x, float y) {
        for (Key k : keys) if (k.contains(x, y - 4 * dp)) return k;
        return null;
    }

    private boolean near(Key k, float x, float y) {
        float m = 12 * dp;
        return x >= k.x - m && x < k.x + k.w + m && y >= k.y - m && y < k.y + k.h + m;
    }

    private void press(Key k, char ch, int pointer) {
        active = k;
        activeChar = ch;
        activePointer = pointer;
        repeated = false;
        if (!secret) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        postDelayed(longPress, LONG_PRESS_MS);
        invalidate();
    }

    private void release() {
        Key k = active;
        char ch = activeChar;
        cancelTouch();
        if (repeated) return;
        listener.onKey(k.type, ch);
        if (secret && decoyOn) flashDecoys();
    }

    private void handleLongPress() {
        if (active == null) return;
        if (active.type == Key.Type.DELETE) {
            repeated = true;
            listener.onKey(Key.Type.DELETE, '\0');
            postDelayed(longPress, REPEAT_MS);
        } else if (listener.onLongPress(active.type)) {
            cancelTouch();
        }
    }

    private void flashDecoys() {
        decoys.clear();
        for (int i = 0; i < 3 && !keys.isEmpty(); i++) decoys.add(random.nextInt(keys.size()));
        removeCallbacks(clearDecoys);
        postDelayed(clearDecoys, DECOY_MS);
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelTouch();
        removeCallbacks(clearDecoys);
        removeCallbacks(clearRejected);
        removeCallbacks(updateNavInset);
        super.onDetachedFromWindow();
    }
}
