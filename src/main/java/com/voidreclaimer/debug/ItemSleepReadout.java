package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.space.ItemRest;
import com.voidreclaimer.space.ItemSleep;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * {@code /void_reclaimer debug itemsleep} (item sleep's census, after the review's idea n1216f-idea-debug-itemsleep): read only, the loose
 * items loaded in the caller's level counted by where each stands in its sleep ({@code space/ItemSleep}): asleep, moving, held in a frame,
 * still but inside the wait, or still past the wait and kept awake, by what keeps it (its tag, a ship near, no zero-G), or due to sleep at
 * its next full tick. It shows where a base's items really are, which the bench, with every ship gone, does not.
 */
public final class ItemSleepReadout {
    public static final String ASLEEP = "asleep";
    public static final String MOVING = "moving";
    public static final String HELD = "held";
    public static final String WAITING = "waiting";
    /** Still past the wait and nothing keeps it awake: it sleeps from its next full tick. */
    public static final String DUE = "about to sleep";

    private ItemSleepReadout() {}

    /** Where {@code item} stands in its sleep: one of the states above, or what keeps it awake ({@link ItemSleep#keptAwakeBy}). */
    public static String state(ItemEntity item) {
        ItemSleep.Clock clock = ItemSleep.clock(item);
        if (clock.asleep()) {
            return ASLEEP;
        }
        if (!ItemRest.still(item.getDeltaMovement())) {
            return MOVING;
        }
        if (Holds.isHeld(item)) {
            return HELD;
        }
        if (clock.still() <= Config.ITEM_SLEEP_AFTER_TICKS.get()) {
            return WAITING;
        }
        String kept = ItemSleep.keptAwakeBy(item);
        return kept == null ? DUE : kept;
    }

    /** How many of {@code items} stand in each state, every state listed, the ones that keep an item awake last. */
    public static Map<String, Integer> counts(Iterable<ItemEntity> items) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String state : List.of(ASLEEP, WAITING, MOVING, HELD, DUE, ItemSleep.KEPT_NEAR_SHIP, ItemSleep.KEPT_BY_TAG, ItemSleep.KEPT_NOT_ZERO_G)) {
            counts.put(state, 0);
        }
        for (ItemEntity item : items) {
            counts.merge(state(item), 1, Integer::sum);
        }
        return counts;
    }

    /** The readout's lines for the loose items loaded in {@code level}. */
    public static List<String> lines(ServerLevel level) {
        List<ItemEntity> items = new ArrayList<>();
        level.getEntities(EntityTypeTest.forClass(ItemEntity.class), item -> true, items);
        return lines(level.dimension().location().toString(), counts(items));
    }

    /** The lines for {@code counts} in the level called {@code dimension}. */
    public static List<String> lines(String dimension, Map<String, Integer> counts) {
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        int kept = counts.get(ItemSleep.KEPT_NEAR_SHIP) + counts.get(ItemSleep.KEPT_BY_TAG) + counts.get(ItemSleep.KEPT_NOT_ZERO_G);
        return List.of("Item sleep in " + dimension + ": " + total + " loose items loaded",
                "  " + counts.get(ASLEEP) + " asleep, " + counts.get(WAITING) + " still inside the wait, " + counts.get(MOVING) + " moving, "
                        + counts.get(HELD) + " held in a frame",
                "  " + kept + " still past the wait but kept awake: " + counts.get(ItemSleep.KEPT_NEAR_SHIP) + " " + ItemSleep.KEPT_NEAR_SHIP + ", "
                        + counts.get(ItemSleep.KEPT_BY_TAG) + " by " + ItemSleep.KEPT_BY_TAG + ", " + counts.get(ItemSleep.KEPT_NOT_ZERO_G) + " "
                        + ItemSleep.KEPT_NOT_ZERO_G + "; " + counts.get(DUE) + " " + DUE);
    }
}
