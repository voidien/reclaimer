package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.helper.HelperLinks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class DroneTagReadoutTest {
    @Test
    void aSavedDroneReadsAsItsNumberStackBatteryJobAndPlace() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("link_epoch", 3L);
        CompoundTag carried = new CompoundTag();
        carried.putString("id", "minecraft:cobblestone");
        carried.putInt("count", 5);
        tag.put("carried", carried);
        tag.putFloat("battery", 0.5f);
        tag.put("links", HelperLinks.CODEC.encodeStart(NbtOps.INSTANCE,
                new HelperLinks(Optional.of(new BlockPos(1, 2, 3)), Optional.of(new BlockPos(4, 5, 6)))).getOrThrow());
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(10.0));
        pos.add(DoubleTag.valueOf(80.25));
        pos.add(DoubleTag.valueOf(-4.0));
        tag.put("Pos", pos);
        assertEquals("link 3, carrying 5 minecraft:cobblestone, battery 50%, job ferry, at 10.0 80.3 -4.0", DroneTagReadout.tag(tag));
    }

    @Test
    void aTagWithoutTheFieldsReadsAsTheDroneDefaults() {
        assertEquals("link 0, carrying nothing, battery 100%, job none, at no place", DroneTagReadout.tag(new CompoundTag()));
        CompoundTag gone = new CompoundTag();
        CompoundTag carried = new CompoundTag();
        carried.putString("id", "gone_mod:part");
        gone.put("carried", carried);
        gone.put("Pos", new ListTag());
        assertEquals(Tag.TAG_COMPOUND, gone.get("carried").getId());
        assertEquals("link 0, carrying 1 gone_mod:part, battery 100%, job none, at no place", DroneTagReadout.tag(gone));
    }
}
