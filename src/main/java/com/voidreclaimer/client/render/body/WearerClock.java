package com.voidreclaimer.client.render.body;

import java.util.HashMap;
import java.util.Map;

import com.google.common.collect.MapMaker;

/**
 * The time a body's pose and animations run on: its wearer's age in ticks, which never runs back. A change of dimension (or a respawn) gives
 * the player a new entity with the old id and an age of 0, while a held pose and GeckoLib's controllers, both kept by id, still wait for a tick
 * of the old age; so a new entity goes on from where the last one with its id stopped.
 */
final class WearerClock {
    /** What each entity's age is counted from, by the entity itself: two entities with one id never push each other's time on. */
    private final Map<Object, Integer> offsets = new MapMaker().weakKeys().makeMap();
    /** The latest time told for an id. */
    private final Map<Integer, Integer> latest = new HashMap<>();

    int at(Object wearer, int id, int age) {
        int offset = offsets.computeIfAbsent(wearer, w -> Math.max(0, latest.getOrDefault(id, 0) - age));
        int now = age + offset;
        latest.merge(id, now, Math::max);
        return now;
    }
}
