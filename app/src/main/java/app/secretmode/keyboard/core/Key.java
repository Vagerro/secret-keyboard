package app.secretmode.keyboard.core;

public final class Key {
    public enum Type { CHAR, FIXED, SPACE, SHIFT, DELETE, LOCK, LAYER, LANG, ENTER }

    public final Type type;
    /** Slot number for CHAR, otherwise -1. */
    public final int slot;
    /** Character for FIXED, otherwise 0. */
    public final char fixed;
    public final float x, y, w, h;

    Key(Type type, int slot, char fixed, float x, float y, float w, float h) {
        this.type = type;
        this.slot = slot;
        this.fixed = fixed;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public boolean contains(float px, float py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }
}
