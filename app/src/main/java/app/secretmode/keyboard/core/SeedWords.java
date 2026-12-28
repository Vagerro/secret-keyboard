package app.secretmode.keyboard.core;

import java.util.Arrays;
import java.util.Collection;

/** The BIP39 English list. Its first four letters identify every word. */
public final class SeedWords {
    public static final int KEY_LENGTH = 4;
    private final String[] words;

    public SeedWords(Collection<String> list) {
        words = list.toArray(new String[0]);
        Arrays.sort(words);
    }

    public boolean isWord(String s) {
        return Arrays.binarySearch(words, s) >= 0;
    }

    public boolean hasPrefix(String p) {
        int i = Arrays.binarySearch(words, p);
        if (i >= 0) return true;
        i = -i - 1;
        return i < words.length && words[i].startsWith(p);
    }

    /** The word for a full four-letter key, otherwise null: finishing earlier would surprise people. */
    public String complete(String key) {
        if (key.length() < KEY_LENGTH) return null;
        for (String w : words) if (w.startsWith(key)) return w;
        return null;
    }
}
