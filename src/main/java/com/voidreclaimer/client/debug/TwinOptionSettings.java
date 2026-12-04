package com.voidreclaimer.client.debug;

import javax.annotation.Nullable;

/**
 * The twin options of {@code /vrphoto twinoption} ({@link TwinOptions}): how a vanilla twin is dressed beyond its states, and the words that
 * set them. Plain data and parsing, so the unit tests read it as it is.
 */
public final class TwinOptionSettings {
    /** The merchant twin's nine trades are numbered from 0. */
    public static final int LAST_TRADE = 8;
    /** The anvil's name box takes this many characters, as vanilla's does. */
    public static final int NAME_LENGTH = 50;
    public static final int NO_TRADE = -1;

    /** Every option as the game has it: nothing dressed. */
    public static final Settings DEFAULT = new Settings(false, NO_TRADE, null, false);

    /**
     * {@code filled}: the twins' player inventory holds made-up stacks, not the player's real (maybe empty) one; {@code trade}: the merchant's chosen trade, or
     * {@link #NO_TRADE}; {@code anvilName}: the text in the anvil's name box; {@code mapArt}: the cartography twin's made-up map has a picture.
     */
    public record Settings(boolean filled, int trade, @Nullable String anvilName, boolean mapArt) {
        /** What is set, in words; the first of them the word that sets it. */
        public String describe() {
            StringBuilder text = new StringBuilder();
            add(text, filled, "inventory filled");
            add(text, trade != NO_TRADE, "trade " + trade);
            add(text, anvilName != null, "anvilname \"" + anvilName + "\"");
            add(text, mapArt, "map art");
            return text.length() == 0 ? "no twin option set: every twin as the game has it" : "twin options: " + text;
        }

        private static void add(StringBuilder text, boolean on, String words) {
            if (on) {
                text.append(text.length() == 0 ? "" : ", ").append(words);
            }
        }
    }

    /** What a line of words did: the settings after it, a line to tell the player, and whether the words made sense. */
    public record Result(Settings settings, String message, boolean ok) {}

    private TwinOptionSettings() {}

    /** The words an option's name may be followed by, for the command's suggestions and its error line. */
    public static final String USAGE = "inventory filled|real, trade 0.." + LAST_TRADE + "|none, anvilname TEXT|none, map art|bare, reset";

    /** Applies one line ({@code inventory filled}, {@code reset}, or nothing to just read what is set) to {@code now}. */
    public static Result parse(Settings now, @Nullable String line) {
        String text = line == null ? "" : line.strip();
        if (text.isEmpty()) {
            return new Result(now, now.describe(), true);
        }
        String[] words = text.split("\\s+", 2);
        String name = words[0].toLowerCase(java.util.Locale.ROOT);
        String value = words.length > 1 ? words[1].strip() : "";
        String word = value.toLowerCase(java.util.Locale.ROOT);
        Settings next = switch (name) {
            case "reset" -> value.isEmpty() ? DEFAULT : null;
            case "inventory" -> word.equals("filled") || word.equals("real")
                    ? new Settings(word.equals("filled"), now.trade(), now.anvilName(), now.mapArt()) : null;
            case "trade" -> trade(now, word);
            case "anvilname" -> value.isEmpty() ? null : new Settings(now.filled(), now.trade(),
                    word.equals("none") ? null : value.substring(0, Math.min(NAME_LENGTH, value.length())), now.mapArt());
            case "map" -> word.equals("art") || word.equals("bare")
                    ? new Settings(now.filled(), now.trade(), now.anvilName(), word.equals("art")) : null;
            default -> null;
        };
        if (next == null) {
            return new Result(now, "Not understood: \"" + text + "\". Words: " + USAGE, false);
        }
        return new Result(next, next.describe(), true);
    }

    @Nullable
    private static Settings trade(Settings now, String word) {
        int trade;
        if (word.equals("none")) {
            trade = NO_TRADE;
        } else {
            try {
                trade = Integer.parseInt(word);
            } catch (NumberFormatException error) {
                return null;
            }
            if (trade < 0 || trade > LAST_TRADE) {
                return null;
            }
        }
        return new Settings(now.filled(), trade, now.anvilName(), now.mapArt());
    }

    /** The first row of a list of {@code rows} the merchant's seven-row window must scroll to so that {@code trade} shows. */
    public static int scrollFor(int trade, int rows) {
        int most = Math.max(0, rows - 7);
        return Math.max(0, Math.min(most, trade - 6));
    }

    /** A map's side in pixels. */
    public static final int MAP_SIZE = 128;
    private static final byte WATER = 12 * 4 + 1;
    private static final byte SAND = 2 * 4 + 1;
    private static final byte GRASS = 1 * 4 + 1;
    private static final byte STONE = 11 * 4 + 1;
    private static final byte SNOW = 8 * 4 + 1;

    /**
     * The made-up map's picture: an island in water, sand on its rim, grass inland, a stone hill with a snow cap, in the map colour ids a
     * real map holds (base colour times four, plus the normal shade). Row by row, {@link #MAP_SIZE} squared bytes.
     */
    public static byte[] mapColours() {
        byte[] colours = new byte[MAP_SIZE * MAP_SIZE];
        for (int y = 0; y < MAP_SIZE; y++) {
            for (int x = 0; x < MAP_SIZE; x++) {
                // A wobbling coast: the radius changes with the angle, so the island is no circle.
                double dx = x - 62.0;
                double dy = y - 66.0;
                double distance = Math.sqrt(dx * dx + dy * dy);
                double coast = 46 + 7 * Math.sin(Math.atan2(dy, dx) * 3);
                double hill = Math.sqrt((x - 70.0) * (x - 70.0) + (y - 56.0) * (y - 56.0));
                byte colour = WATER;
                if (distance < coast) {
                    colour = distance > coast - 5 ? SAND : GRASS;
                }
                if (hill < 17) {
                    colour = hill < 7 ? SNOW : STONE;
                }
                colours[y * MAP_SIZE + x] = colour;
            }
        }
        return colours;
    }
}
