package app.secretmode.keyboard.core;

import static org.junit.Assert.*;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;

public class CoreTest {
    private static String read(Scrambler s, Layer l, boolean secret) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.chars(secret).length(); i++) b.append(s.charAt(l, i, secret));
        return b.toString();
    }

    private static String sorted(String s) {
        char[] c = s.toCharArray();
        Arrays.sort(c);
        return new String(c);
    }

    @Test public void noDuplicatesInsideLayer() {
        for (Layer l : Layer.values()) {
            assertEquals(l.name(), l.chars(true).length(), l.chars(true).chars().distinct().count());
        }
    }

    @Test public void everyAsciiCharCanBeTypedInSecretMode() {
        StringBuilder all = new StringBuilder();
        for (Layer l : Layer.values()) all.append(l.chars(true)).append(l.chars(true).toUpperCase());
        for (char c = ' '; c <= '~'; c++) assertTrue("missing " + c, all.indexOf(String.valueOf(c)) >= 0);
    }

    @Test public void normalModeIsStandard() {
        for (Layer l : Layer.values()) assertEquals(l.chars(false), read(new Scrambler(new SecureRandom()), l, false));
    }

    @Test public void secretLayoutKeepsAllCharsAndIsStableUntilCommit() {
        Scrambler s = new Scrambler(new SecureRandom());
        for (Layer l : Layer.values()) {
            String a = read(s, l, true);
            assertEquals(sorted(l.chars(true)), sorted(a));
            assertEquals(a, read(s, l, true));
        }
    }

    @Test public void reshufflesAfterEachCommitUnlessOncePerField() {
        Scrambler s = new Scrambler(new SecureRandom());
        s.setMode(Scrambler.Mode.FULL);
        String a = read(s, Layer.EN, true);
        s.onCharCommitted();
        String b = read(s, Layer.EN, true);
        assertNotEquals(a, b);
        s.setMode(Scrambler.Mode.ONCE);
        s.onCharCommitted();
        assertEquals(b, read(s, Layer.EN, true));
        s.reset();
        assertNotEquals(b, read(s, Layer.EN, true));
    }

    /** A slot must say nothing about the character: each letter lands in each slot equally often. */
    @Test public void slotsAreUniform() {
        for (Scrambler.Mode m : new Scrambler.Mode[]{Scrambler.Mode.SHIFT, Scrambler.Mode.FULL}) checkUniform(m);
    }

    private static void checkUniform(Scrambler.Mode m) {
        Scrambler s = new Scrambler(new SecureRandom());
        s.setMode(m);
        String base = Layer.EN.chars(true);
        int n = base.length(), runs = 58000;
        int[][] hits = new int[n][n];
        for (int r = 0; r < runs; r++) {
            for (int i = 0; i < n; i++) hits[i][base.indexOf(s.charAt(Layer.EN, i, true))]++;
            s.onCharCommitted();
        }
        double e = runs / (double) n; // 2000, sigma about 44
        for (int[] row : hits) for (int h : row) assertEquals(e, h, 6 * Math.sqrt(e));
    }

    @Test public void shiftModeIsAlphabetFromSomeLetter() {
        for (Layer l : Layer.values()) {
            assertEquals(l.name(), sorted(l.chars(true)), sorted(l.ordered()));
            String got = read(new Scrambler(new SecureRandom()), l, true);
            assertTrue((l.ordered() + l.ordered()).contains(got));
        }
    }

    private static List<String> bip39() throws Exception {
        return Files.readAllLines(Paths.get("src/main/res/raw/bip39_english.txt"));
    }

    @Test public void fourLettersIdentifyEverySeedWord() throws Exception {
        List<String> list = bip39();
        assertEquals(2048, list.size());
        SeedWords w = new SeedWords(list);
        for (String s : list) {
            for (int i = 1; i <= s.length(); i++) assertTrue(w.hasPrefix(s.substring(0, i)));
            assertTrue(w.isWord(s));
            if (s.length() >= 4) assertEquals(s, w.complete(s.substring(0, 4)));
            else assertNull(w.complete(s));
        }
        assertFalse(w.hasPrefix("xx"));
        assertFalse(w.isWord("rive"));
        assertFalse(w.isWord(""));
    }

    @Test public void keysFillTheBoardWithoutOverlap() {
        for (Layer l : Layer.values()) for (boolean secret : new boolean[]{false, true}) {
            List<Key> keys = Geometry.build(l, secret, 1080, 800);
            long slots = keys.stream().filter(k -> k.type == Key.Type.CHAR).count();
            assertEquals(l.chars(secret).length(), slots);
            for (Key a : keys) {
                assertTrue(l + " key too narrow", a.w >= 80);
                assertTrue(a.x >= -.01 && a.y >= -.01 && a.x + a.w <= 1080.01 && a.y + a.h <= 800.01);
                for (Key b : keys) if (a != b) {
                    boolean apart = a.x + a.w <= b.x + .01 || b.x + b.w <= a.x + .01
                            || a.y + a.h <= b.y + .01 || b.y + b.h <= a.y + .01;
                    assertTrue(l + " overlap", apart);
                }
            }
        }
    }

    @Test public void secretModeHasNoFixedSpace() {
        for (Layer l : Layer.values()) {
            for (Key k : Geometry.build(l, true, 1080, 800)) assertNotEquals(Key.Type.SPACE, k.type);
        }
    }

    @Test public void manualModeSurvivesFieldChange() {
        SecretState s = new SecretState();
        s.onNewField(false);
        assertFalse(s.isOn());
        s.toggle();
        s.onNewField(false);
        assertTrue(s.isOn());
        s.toggle();
        s.onNewField(false);
        assertFalse(s.isOn());
    }

    @Test public void turningOffInPasswordFieldLastsForThatFieldOnly() {
        SecretState s = new SecretState();
        s.onNewField(true);
        assertTrue(s.isOn());
        s.toggle();
        assertFalse(s.isOn());
        s.onNewField(true);
        assertTrue(s.isOn());
        s.onNewField(false);
        assertFalse(s.isOn());
    }
}
