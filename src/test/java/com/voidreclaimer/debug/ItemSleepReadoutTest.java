package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.space.ItemSleep;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ItemSleepReadoutTest {
    @Test
    void theLinesTotalTheItemsAndSumWhatKeepsThemAwake() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put(ItemSleepReadout.ASLEEP, 290);
        counts.put(ItemSleepReadout.WAITING, 3);
        counts.put(ItemSleepReadout.MOVING, 10);
        counts.put(ItemSleepReadout.HELD, 1);
        counts.put(ItemSleepReadout.DUE, 2);
        counts.put(ItemSleep.KEPT_NEAR_SHIP, 6);
        counts.put(ItemSleep.KEPT_BY_TAG, 4);
        counts.put(ItemSleep.KEPT_NOT_ZERO_G, 1);
        assertEquals(List.of("Item sleep in void_reclaimer:deep_space: 317 loose items loaded",
                "  290 asleep, 3 still inside the wait, 10 moving, 1 held in a frame",
                "  11 still past the wait but kept awake: 6 near a ship, 4 by the stays_awake tag, 1 not zero-G; 2 about to sleep"),
                ItemSleepReadout.lines("void_reclaimer:deep_space", counts));
    }
}
