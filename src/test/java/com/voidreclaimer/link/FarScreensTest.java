package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class FarScreensTest {
    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    private static FarScreens saveAndLoad(FarScreens screens) {
        Tag saved = FarScreens.CODEC.encodeStart(NbtOps.INSTANCE, screens).getOrThrow();
        return FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void aPlaceJoinsOnceAndLeaves() {
        FarScreens screens = FarScreens.NONE.with(at(1)).with(at(2));
        assertSame(screens, screens.with(at(1)), "a place already on the list changes nothing");
        assertEquals(List.of(at(1), at(2)), screens.places());
        assertFalse(screens.without(at(1)).has(at(1)));
        assertTrue(screens.without(at(1)).has(at(2)));
        assertSame(screens, screens.without(at(3)), "a place not on the list changes nothing");
    }

    @Test
    void theOldestGoesPastTheMost() {
        FarScreens screens = FarScreens.NONE;
        for (int x = 0; x <= FarScreens.MOST; x++) {
            screens = screens.with(at(x));
        }
        assertEquals(FarScreens.MOST, screens.places().size());
        assertFalse(screens.has(at(0)), "the oldest place went");
        assertTrue(screens.has(at(FarScreens.MOST)), "the newest place stayed");
    }

    @Test
    void theListIsSavedAndARowItCantReadIsKept() {
        FarScreens screens = FarScreens.NONE.with(at(5)).with(at(6));
        assertEquals(screens.places(), saveAndLoad(screens).places());

        ListTag saved = (ListTag) FarScreens.CODEC.encodeStart(NbtOps.INSTANCE, screens).getOrThrow();
        CompoundTag odd = new CompoundTag();
        odd.put("dimension", StringTag.valueOf("not a dimension!"));
        saved.add(odd);
        FarScreens read = FarScreens.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(screens.places(), read.places());
        assertEquals(1, read.unread().size(), "the row it couldn't read is kept");
        FarScreens again = saveAndLoad(read.with(at(7)));
        assertEquals(1, again.unread().size(), "and written back with the rest");
        assertTrue(again.has(at(7)));
    }
}
