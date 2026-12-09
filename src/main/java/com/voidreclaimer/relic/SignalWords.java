package com.voidreclaimer.relic;

/**
 * A wreck signal's broken words (relic-signal-words; the owner's Keep on row n1208k-lore-signal-fragments): each signal kind carries a short
 * fragment, its lang line marking with {@code *} the words heard from any distance. The rest of its letters come through one by one as the
 * body closes in, each at its own closeness, the same every time, so the words fill in steadily; a letter not yet heard is {@link #HIDDEN}.
 * Spaces and punctuation always come through, so the shape of the words is there from the start. Pure, so it is unit-tested; shared by the
 * Signal Map's HUD and {@code /void_reclaimer debug signalwords}.
 */
public final class SignalWords {
    /** What a letter not yet heard shows as. */
    public static final char HIDDEN = '-';
    /** What marks the words heard from any distance, round them, in the lang line. */
    public static final char HEARD_FAR = '*';

    private SignalWords() {}

    /** The lang key of a signal kind's marked fragment. */
    public static String key(net.minecraft.resources.ResourceLocation signal) {
        return "hud.void_reclaimer.signal_words." + signal.getNamespace() + "." + signal.getPath();
    }

    /** How close the body is, 0 at {@code range} blocks or past it to 1 on top of the wreck. */
    public static double closeness(double distance, double range) {
        if (!(range > 0)) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - distance / range));
    }

    /** The fragment {@code marked} as heard at {@code closeness}: its marks taken out, and the letters not yet heard hidden. */
    public static String heard(String marked, double closeness) {
        StringBuilder out = new StringBuilder(marked.length());
        boolean far = false;
        int letter = 0;
        for (int i = 0; i < marked.length(); i++) {
            char c = marked.charAt(i);
            if (c == HEARD_FAR) {
                far = !far;
                continue;
            }
            if (!Character.isLetterOrDigit(c)) {
                out.append(c);
                continue;
            }
            out.append(far || threshold(letter) < closeness ? c : HIDDEN);
            letter++;
        }
        return out.toString();
    }

    /** The closeness, 0 to 1, at which the {@code index}-th letter comes through. */
    static double threshold(int index) {
        long h = (index + 1) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }
}
