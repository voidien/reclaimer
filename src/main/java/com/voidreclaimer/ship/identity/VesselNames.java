package com.voidreclaimer.ship.identity;

import java.util.List;
import java.util.function.Predicate;

/** A new vessel's name: one from the pool ({@code void_reclaimer:vessel_name_words}) that no other vessel has. Pure. */
public final class VesselNames {
    /** How far apart two numbers' places in the pool are, so vessels built one after another are not named down the list. */
    private static final int STRIDE = 23;

    private VesselNames() {}

    /** The name for vessel {@code number}; once every word is {@code taken}, "Magpie 2", then "Magpie 3". "" for an empty pool. */
    public static String pick(int number, List<String> words, Predicate<String> taken) {
        if (words.isEmpty()) {
            return "";
        }
        int from = (int) Math.floorMod((long) number * STRIDE, (long) words.size());
        for (int round = 1; ; round++) {
            for (int i = 0; i < words.size(); i++) {
                String word = words.get((from + i) % words.size());
                String name = round == 1 ? word : word + " " + round;
                if (!taken.test(name)) {
                    return name;
                }
            }
        }
    }
}
