package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class JumpTargetsTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));

    @Test
    void aPlaceIsFoundByNameIgnoringCaseAMarkBeforeAKnownPlace() {
        JumpPlaces places = JumpPlaces.EMPTY
                .withKnown(new JumpPlaces.Known(VoidReclaimer.id("station"), UUID.randomUUID(), SPACE, "Dock", new Vec3(5, 0, 0)))
                .withKnown(new JumpPlaces.Known(VoidReclaimer.id("relay"), UUID.randomUUID(), SPACE, "Beacon", new Vec3(7, 0, 0)))
                .withMark(new JumpPlaces.Mark("dock", SPACE, new Vec3(1, 0, 0)), 32).orElseThrow();
        assertEquals(new JumpPlaces.Target("dock", SPACE, new Vec3(1, 0, 0)), places.named("DOCK").orElseThrow(), "the mark wins");
        assertEquals(new JumpPlaces.Target("Beacon", SPACE, new Vec3(7, 0, 0)), places.named("beacon").orElseThrow(), "a known place at its last seen spot");
        assertTrue(places.named("nowhere").isEmpty());
    }
}
