package app.secretmode.keyboard.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/** Decides which character stands in which slot. Give it a SecureRandom in production. */
public final class Scrambler {
    private final Random random;
    private final Map<Layer, char[]> current = new EnumMap<>(Layer.class);
    /**
     * SHIFT: alphabetical order from a random starting point, new after each character. The starting
     * point is uniform, so a tap position alone says as little as in FULL, but letters are easy to find.
     * FULL: random order, new after each character. ONCE: random order, kept for the whole field.
     */
    public enum Mode { SHIFT, FULL, ONCE }

    private Mode mode = Mode.SHIFT;

    public Scrambler(Random random) {
        this.random = random;
    }

    public void setMode(Mode m) {
        mode = m;
    }

    /** New field, or Secret Mode was switched: forget every layout. */
    public void reset() {
        current.clear();
    }

    /** Call after each committed character. */
    public void onCharCommitted() {
        if (mode != Mode.ONCE) current.clear();
    }

    public char charAt(Layer layer, int slot, boolean secret) {
        if (!secret) return layer.chars(false).charAt(slot);
        char[] c = current.get(layer);
        if (c == null && mode == Mode.SHIFT) {
            String s = layer.ordered();
            int start = random.nextInt(s.length()); // may repeat: excluding the last one would leak
            c = (s.substring(start) + s.substring(0, start)).toCharArray();
            current.put(layer, c);
        } else if (c == null) {
            c = layer.chars(true).toCharArray();
            for (int i = c.length - 1; i > 0; i--) { // Fisher-Yates, unbiased
                int j = random.nextInt(i + 1);
                char t = c[i];
                c[i] = c[j];
                c[j] = t;
            }
            current.put(layer, c);
        }
        return c[slot];
    }
}
