package app.secretmode.keyboard.core;

import java.util.ArrayList;
import java.util.List;

/** Places keys. Slot positions never depend on which characters are in them. */
public final class Geometry {
    private Geometry() {}

    public static List<Key> build(Layer layer, boolean secret, float width, float height) {
        List<Key> out = new ArrayList<>();
        float h = height / 4;
        if (layer == Layer.PIN) return pin(out, width / 4, h);

        int columns = 0;
        for (String r : layer.rows) columns = Math.max(columns, r.length());
        float u = width / columns;
        int slot = 0;
        for (int r = 0; r < 3; r++) {
            int n = layer.rows[r].length();
            float side = (width - n * u) / 2;
            if (r == 2) out.add(new Key(Key.Type.SHIFT, -1, '\0', 0, r * h, side, h));
            for (int i = 0; i < n; i++) {
                out.add(new Key(Key.Type.CHAR, slot++, '\0', side + i * u, r * h, u, h));
            }
            if (r == 2) out.add(new Key(Key.Type.DELETE, -1, '\0', width - side, r * h, side, h));
        }

        float y = 3 * h, k = width / 10;
        out.add(new Key(Key.Type.LOCK, -1, '\0', 0, y, 1.5f * k, h));
        out.add(new Key(Key.Type.LAYER, -1, '\0', 1.5f * k, y, 1.3f * k, h));
        out.add(new Key(Key.Type.LANG, -1, '\0', 2.8f * k, y, 1.2f * k, h));
        float x = 4 * k, w = 4.5f * k;
        if (secret) {
            int n = layer.extra.length();
            for (int i = 0; i < n; i++) {
                out.add(new Key(Key.Type.CHAR, slot++, '\0', x + i * w / n, y, w / n, h));
            }
        } else {
            out.add(new Key(Key.Type.SPACE, -1, '\0', x, y, w - k, h));
            out.add(new Key(Key.Type.FIXED, -1, '.', x + w - k, y, k, h));
        }
        out.add(new Key(Key.Type.ENTER, -1, '\0', 8.5f * k, y, 1.5f * k, h));
        return out;
    }

    private static List<Key> pin(List<Key> out, float u, float h) {
        for (int i = 0; i < 9; i++) {
            out.add(new Key(Key.Type.CHAR, i, '\0', i % 3 * u, i / 3 * h, u, h));
        }
        out.add(new Key(Key.Type.DELETE, -1, '\0', 3 * u, 0, u, h));
        out.add(new Key(Key.Type.FIXED, -1, '.', 3 * u, h, u, h));
        out.add(new Key(Key.Type.LAYER, -1, '\0', 3 * u, 2 * h, u, h));
        out.add(new Key(Key.Type.LOCK, -1, '\0', 0, 3 * h, u, h));
        out.add(new Key(Key.Type.CHAR, 9, '\0', u, 3 * h, u, h));
        out.add(new Key(Key.Type.ENTER, -1, '\0', 2 * u, 3 * h, 2 * u, h));
        return out;
    }
}
