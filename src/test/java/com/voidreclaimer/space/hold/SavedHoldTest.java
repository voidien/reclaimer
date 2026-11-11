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
    void anExactUpComesBackAndAnOldSaveStandsAlongItsFace() {
        Vec3 exact = new Vec3(0.3, 0.9, -0.2).normalize();
        SavedHold saved = new SavedHold(SHIP, Direction.UP, 0.5, new Vec3(2, 3, 4), Vec3.ZERO, true, true, 0.0, false, exact);
        assertEquals(saved, roundTrip(saved));
        assertEquals(exact, roundTrip(saved).exactUp());
        CompoundTag old = (CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        old.remove("exact_up");
        assertEquals(new Vec3(0, 1, 0), SavedHold.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().exactUp(), "a save from before 3.2");
        CompoundTag garbled = (CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        garbled.putString("exact_up", "sideways");
        assertEquals(new Vec3(0, 1, 0), SavedHold.CODEC.parse(NbtOps.INSTANCE, garbled).getOrThrow().exactUp(), "an unreadable one");
        assertEquals(new Vec3(-1, 0, 0), new SavedHold(SHIP, Direction.WEST, 0.5, Vec3.ZERO, Vec3.ZERO, false, true, 0.0, false, Vec3.ZERO).exactUp());
        assertEquals(new Vec3(-1, 0, 0), new SavedHold(SHIP, Direction.WEST, 0.5, Vec3.ZERO, Vec3.ZERO, false, true, 0.0, false,
                new Vec3(Double.NaN, 0, 0)).exactUp());
        assertEquals(0.0, new SavedHold(SHIP, Direction.UP, 0.5, Vec3.ZERO, Vec3.ZERO, false, true, 0.0, false,
                new Vec3(0, 3, 4)).exactUp().distanceTo(new Vec3(0, 0.6, 0.8)), 1.0E-12, "made unit long");
    }

    @Test
    void aBigBodysYawComesBackAndAnOldSaveHasNone() {
        SavedHold saved = new SavedHold(SHIP, Direction.UP, 0.5, new Vec3(2, 3, 4), Vec3.ZERO, true, true, 0.0, false, new Vec3(0, 1, 0), -72.5f);
        assertEquals(-72.5f, roundTrip(saved).yaw());
        assertEquals(saved, roundTrip(saved));
        CompoundTag old = (CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        old.remove("yaw");
        org.junit.jupiter.api.Assertions.assertTrue(Float.isNaN(SavedHold.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().yaw()), "a save from before 6.1b");
        CompoundTag garbled = (CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        garbled.putString("yaw", "north");
        org.junit.jupiter.api.Assertions.assertTrue(Float.isNaN(SavedHold.CODEC.parse(NbtOps.INSTANCE, garbled).getOrThrow().yaw()), "an unreadable one");
        org.junit.jupiter.api.Assertions.assertTrue(Float.isNaN(new SavedHold(SHIP, Direction.UP, 0.5, Vec3.ZERO, Vec3.ZERO, true, true, 0.0, false,
                new Vec3(0, 1, 0), Float.POSITIVE_INFINITY).yaw()), "one that is no number of degrees");
        SavedHold small = new SavedHold(SHIP, Direction.UP, 0.5, new Vec3(2, 3, 4), Vec3.ZERO, true, true, 0.0, false);
        org.junit.jupiter.api.Assertions.assertFalse(((CompoundTag) SavedHold.CODEC.encodeStart(NbtOps.INSTANCE, small).getOrThrow()).contains("yaw"),
                "a body of one box writes none");
        org.junit.jupiter.api.Assertions.assertTrue(Float.isNaN(roundTrip(small).yaw()), "a body of one box");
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
