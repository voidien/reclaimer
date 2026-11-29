package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code debug unreadable effects}'s lines: what waits on the player, and what the saved copies keep that no mod can read. */
class UnreadEffectsReadoutTest {
    private static final Set<ResourceLocation> EFFECTS = Set.of(ResourceLocation.parse("minecraft:speed"));

    private static CompoundTag effect(String id, int amplifier, int duration) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putByte("amplifier", (byte) amplifier);
        tag.putInt("duration", duration);
        return tag;
    }

    private static ListTag list(CompoundTag... effects) {
        ListTag list = new ListTag();
        list.addAll(List.of(effects));
        return list;
    }

    @Test
    void nothingWaitingAndNoCopyIsOneLine() {
        assertEquals(List.of("Dev's body has no effect waiting that no mod can read"), UnreadEffectsReadout.lines("Dev", null, List.of(), EFFECTS::contains));
        assertEquals(List.of("Dev's body has no effect waiting that no mod can read"), UnreadEffectsReadout.lines("Dev", List.of(), List.of(), EFFECTS::contains));
    }

    @Test
    void theWaitingListAndEachCopyAreReadAndOnlyTheUnreadableNamed() {
        List<UnreadEffectsReadout.Saved> saved = List.of(
                new UnreadEffectsReadout.Saved("the main body, saved while linked", list(effect("minecraft:speed", 1, 600), effect("gone_mod:glow", 0, 200))),
                new UnreadEffectsReadout.Saved("the outbox copy of shell 1a2b3c4d", list(effect("minecraft:speed", 0, -1))),
                new UnreadEffectsReadout.Saved("the outbox copy of shell 5e6f7a8b", list()));
        assertEquals(List.of("Dev's body has 1 effect no mod can read, waiting as saved for its next snapshot: gone_mod:other (can't be read: kept as saved)",
                        "  the main body, saved while linked: 2 effects, 1 no mod can read: gone_mod:glow (can't be read: kept as saved)",
                        "  the outbox copy of shell 1a2b3c4d: 1 effect, all readable",
                        "  the outbox copy of shell 5e6f7a8b: 0 effects, all readable"),
                UnreadEffectsReadout.lines("Dev", List.of(effect("gone_mod:other", 2, 100)), saved, EFFECTS::contains));
    }
}
