package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** {@code debug unreadable plant}'s entry shapes, slots and chat line (n1201d-debug-unreadable-plant). */
class UnreadablePlantTest {
    @Test
    void aListOfStacksGetsTheStackWithItsSlot() {
        CompoundTag item = UnreadReadout.unreadableItem(false);
        CompoundTag entry = UnreadablePlant.entryFor(saved -> saved, item, 3).orElseThrow();
        assertEquals("gone_mod:item", entry.getString("id"));
        assertEquals(1, entry.getInt("count"));
        assertTrue(entry.contains("Slot", Tag.TAG_BYTE), "the slot as a container saves it");
        assertEquals(3, entry.getByte("Slot"));
        assertEquals(false, entry.contains("item"));
    }

    @Test
    void aListKeepingTheStackBesideItsSlotGetsThatShape() {
        CompoundTag item = UnreadReadout.unreadableItem(true);
        CompoundTag entry = UnreadablePlant.entryFor(saved -> saved.getCompound("item"), item, 2).orElseThrow();
        assertEquals(2, entry.getInt("slot"));
        assertEquals(item, entry.getCompound("item"));
        assertEquals(false, entry.contains("Slot"));
    }

    @Test
    void aListOfAnotherShapeIsRefused() {
        assertEquals(Optional.empty(), UnreadablePlant.entryFor(saved -> saved.getCompound("stack"), UnreadReadout.unreadableItem(false), 0));
    }

    @Test
    void theSlotIsOnePastTheHighestKept() {
        assertEquals(0, UnreadablePlant.nextSlot(List.of()));
        CompoundTag flat = new CompoundTag();
        flat.putByte("Slot", (byte) 4);
        CompoundTag wrapped = new CompoundTag();
        wrapped.putInt("slot", 7);
        assertEquals(5, UnreadablePlant.nextSlot(List.of(flat)));
        assertEquals(8, UnreadablePlant.nextSlot(List.of(flat, wrapped)));
        assertEquals(0, UnreadablePlant.nextSlot(List.of(new CompoundTag())));
    }

    @Test
    void theLineNamesWhatWasPlantedAndWhatIsKept() {
        assertEquals("Planted 1 gone_mod:item, an item no mod registers in void_reclaimer:heater at 1, 2, 3, under fuel: it keeps 2 there it can't read now",
                UnreadablePlant.line("void_reclaimer:heater at 1, 2, 3", "fuel", false, 2));
        assertEquals("Planted a minecraft:stick with a component no mod registers (gone_mod:mark) in void_reclaimer:relic_locker at 0, 0, 0, under Items:"
                        + " it keeps 1 there it can't read now",
                UnreadablePlant.line("void_reclaimer:relic_locker at 0, 0, 0", "Items", true, 1));
    }
}
