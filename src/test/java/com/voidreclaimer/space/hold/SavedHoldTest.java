package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A held body's saved hold: it comes back from its tag whole, and a waiting body waits, takes its hold again or floats free. */
class SavedHoldTest {
    private static final UUID SHIP = new UUID(7, 11);

    private static SavedHold roundTrip(SavedHold saved) {
        CompoundTag tag = (CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        return SavedHold.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    @Test
    void aSavedHoldComesBackWhole() {
        SavedHold saved = new SavedHold(SHIP, Direction.WEST, 0.75, new Vec3(1.5, -2.25, 3.0), new Vec3(0.1, 0, -0.2), true, false, 0.0, false);
        assertEquals(saved, roundTrip(saved));
        SavedHold down = new SavedHold(SHIP, Direction.DOWN, 1.0, new Vec3(-4, 9, 0.5), Vec3.ZERO, false, true, 2.5, true);
        assertEquals(down, roundTrip(down));
    }

    @Test
    void theOptionalFieldsHaveTheirDefaults() {
        CompoundTag tag = (CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE,
                new SavedHold(SHIP, Direction.UP, 0.5, new Vec3(2, 3, 4), new Vec3(1, 1, 1), true, false, 3.0, true)).getOrThrow();
        for (String field : new String[] {"velocity", "grounded", "by_rule", "fall", "leave_posted"}) {
            tag.remove(field);
        }
        assertEquals(new SavedHold(SHIP, Direction.UP, 0.5, new Vec3(2, 3, 4), Vec3.ZERO, false, true, 0.0, false),
                SavedHold.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void aGoneShipOrAMovedBodyDropsAtOnce() {
        for (boolean loaded : new boolean[] {true, false}) {
            assertEquals(SavedHold.Step.DROP, SavedHold.step(true, loaded, false, 0));
            assertEquals(SavedHold.Step.DROP, SavedHold.step(false, loaded, true, 0));
            assertEquals(SavedHold.Step.DROP, SavedHold.step(true, loaded, true, 0));
        }
    }

    @Test
    void anUnloadedShipIsWaitedForUntilTheTimeIsUp() {
        assertEquals(SavedHold.Step.WAIT, SavedHold.step(false, false, false, 0));
        assertEquals(SavedHold.Step.WAIT, SavedHold.step(false, false, false, SavedHold.WAIT_UNLOADED - 1));
        assertEquals(SavedHold.Step.DROP, SavedHold.step(false, false, false, SavedHold.WAIT_UNLOADED));
        assertEquals(SavedHold.Step.DROP, SavedHold.step(false, false, false, SavedHold.WAIT_UNLOADED + 5));
    }

    @Test
    void aLoadedShipTakesItBackAtOnce() {
        assertEquals(SavedHold.Step.RESUME, SavedHold.step(false, true, false, 0));
        assertEquals(SavedHold.Step.RESUME, SavedHold.step(false, true, false, SavedHold.WAIT_UNLOADED - 1));
    }
}
