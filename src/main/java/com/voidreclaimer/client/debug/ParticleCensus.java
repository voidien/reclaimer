package com.voidreclaimer.client.debug;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What particles are alive, by class, most first: a particle's class names the mod that made it, which a screenshot can't. */
public final class ParticleCensus {
    private ParticleCensus() {}

    /** One line for each name in {@code names}, with how many times it came up, most first. */
    public static List<String> tally(Collection<String> names) {
        Map<String, Integer> counts = new TreeMap<>();
        for (String name : names) {
            counts.merge(name, 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()));
        List<String> lines = new ArrayList<>();
        sorted.forEach(entry -> lines.add(entry.getValue() + " " + entry.getKey()));
        return lines;
    }
}
