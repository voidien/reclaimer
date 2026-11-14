package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * What a level keeps of its black holes comes back as it was saved, a row of a kind from a mod that is gone included (CLAUDE.md, "Extensibility",
 * rule 9), whether it was found too (black holes Phase 3); a row saved before finding came reads as not found.
 */
class BlackHoleRowsTest {
    @Test
    void rowsComeBackAsTheyWereSavedEvenOfAKindThatIsGone() {
        BlackHoles.Data data = new BlackHoles.Data();
        BlackHoles.Row ours = new BlackHoles.Row(3, -2, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "medium"), 1.25, true);
        BlackHoles.Row gone = new BlackHoles.Row(-40_000, 7, ResourceLocation.fromNamespaceAndPath("gone_mod", "hole"), 0.5, false);
        data.rows.put(BlackHoleField.key(3, -2), ours);
        data.rows.put(BlackHoleField.key(-40_000, 7), gone);
        BlackHoles.Data back = BlackHoles.Data.load(data.save(new CompoundTag(), null), null);
        assertEquals(data.rows, back.rows);
    }

    @Test
    void aBareKindIsOurs() {
        CompoundTag tag = new CompoundTag();
        net.minecraft.nbt.ListTag holes = new net.minecraft.nbt.ListTag();
        CompoundTag row = new CompoundTag();
        row.putInt("region_x", 1);
        row.putInt("region_z", 2);
        row.putString("kind", "small");
        row.putDouble("mass", 1.0);
        holes.add(row);
        tag.put("holes", holes);
        assertEquals(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "small"), BlackHoles.Data.load(tag, null).rows.get(BlackHoleField.key(1, 2)).kind());
    }

    @Test
    void aRowFromBeforeFindingIsNotFound() {
        CompoundTag tag = new CompoundTag();
        net.minecraft.nbt.ListTag holes = new net.minecraft.nbt.ListTag();
        CompoundTag row = new CompoundTag();
        row.putInt("region_x", 4);
        row.putInt("region_z", 5);
        row.putString("kind", "void_reclaimer:large");
        row.putDouble("mass", 1.0);
        holes.add(row);
        tag.put("holes", holes);
        BlackHoles.Row back = BlackHoles.Data.load(tag, null).rows.get(BlackHoleField.key(4, 5));
        assertEquals(false, back.found());
        assertEquals(true, back.withFound(true).found());
        assertEquals(back, back.withFound(true).withFound(false));
    }

    @Test
    void regionKeysDontCollide() {
        assertEquals(false, BlackHoleField.key(1, -1) == BlackHoleField.key(-1, 1));
        assertEquals(false, BlackHoleField.key(0, -1) == BlackHoleField.key(-1, -1));
    }
}
