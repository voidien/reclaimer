package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class WrecksAwakeTest {
    @Test
    void aWokenWreckIsItsRegionsAndWakesOnce() {
        WrecksAwake awake = WrecksAwake.NONE.with(3, -7);
        assertTrue(awake.has(3, -7));
        assertFalse(awake.has(-7, 3));
        assertFalse(WrecksAwake.NONE.has(3, -7));
        assertSame(awake, awake.with(3, -7));
        assertEquals(List.of(RelicsCleared.key(3, -7)), awake.regions(), "the same key as a wreck gone dark");
    }

    @Test
    void itSurvivesASave() {
        WrecksAwake awake = WrecksAwake.NONE.with(3, -7).with(-1, -1);
        Tag saved = WrecksAwake.CODEC.encodeStart(NbtOps.INSTANCE, awake).getOrThrow();
        assertEquals(awake, WrecksAwake.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        assertEquals(WrecksAwake.NONE, WrecksAwake.CODEC.parse(NbtOps.INSTANCE, WrecksAwake.CODEC.encodeStart(NbtOps.INSTANCE, WrecksAwake.NONE).getOrThrow()).getOrThrow());
    }

    @Test
    void anEntryThatCannotBeReadCostsNoOtherAndIsWrittenBack() {
        ListTag saved = new ListTag();
        saved.add(StringTag.valueOf("one day's region"));
        WrecksAwake read = WrecksAwake.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().with(3, -7);
        assertTrue(read.has(3, -7));
        WrecksAwake again = WrecksAwake.CODEC.parse(NbtOps.INSTANCE, WrecksAwake.CODEC.encodeStart(NbtOps.INSTANCE, read).getOrThrow()).getOrThrow();
        assertEquals(List.of(RelicsCleared.key(3, -7)), again.regions());
        assertEquals(List.of(StringTag.valueOf("one day's region")), again.unread());
    }
}
