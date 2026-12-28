package app.secretmode.keyboard.core;

/** A set of keys in standard order. {@code extra} fills the space bar area in Secret Mode. */
public enum Layer {
    EN(new String[]{"qwertyuiop", "asdfghjkl", "zxcvbnm"}, " .,"),
    RU(new String[]{"йцукенгшщзхъ", "фывапролджэ", "ячсмитьбюё"}, " .,"),
    /** Seed phrase words; the space confirms a three-letter word. */
    SEED(new String[]{"qwertyuiop", "asdfghjkl", "zxcvbnm"}, " "),
    NUM(new String[]{"1234567890", "@#$%&-+()/", ".,!?'\":"}, " =_"),
    SYM(new String[]{"~`|^_=<>{}", "[]\\€£₽№§°±", "*;…—«»•"}, " -+"),
    PIN(new String[]{"123", "456", "789", "0"}, "");

    public final String[] rows;
    public final String extra;

    Layer(String[] rows, String extra) {
        this.rows = rows;
        this.extra = extra;
    }

    /** Characters in reading order: the alphabet for letters, then the extras. */
    public String ordered() {
        String s = String.join("", rows);
        if (this == EN || this == SEED) s = "abcdefghijklmnopqrstuvwxyz";
        if (this == RU) s = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
        return s + extra;
    }

    public boolean letters() {
        return this == EN || this == RU || this == SEED;
    }

    /** Characters by slot. In Secret Mode the space joins them, so word lengths are hidden too. */
    public String chars(boolean secret) {
        return String.join("", rows) + (secret ? extra : "");
    }
}
