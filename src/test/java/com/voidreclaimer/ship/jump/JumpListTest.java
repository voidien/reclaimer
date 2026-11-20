package com.voidreclaimer.ship.jump;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class JumpListTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));

    @Test
    void aPlaceIsFoundByNameIgnoringCaseTheFirstOfThatNameInTheListsOrder() {
        List<JumpList.Place> places = List.of(
                new JumpList.Place("dock", JumpList.MARK, SPACE, new Vec3(1, 0, 0)),
                new JumpList.Place("Dock", "void_reclaimer:station", SPACE, new Vec3(5, 0, 0)),
                new JumpList.Place("Beacon", "void_reclaimer:relay", SPACE, new Vec3(7, 0, 0)),
                new JumpList.Place("Home", JumpList.BACKUP_CORE.toString(), SPACE, new Vec3(9, 0, 0)));
        assertEquals(places.get(0), JumpList.named(places, "DOCK").orElseThrow(), "the mark, listed first, wins");
        assertEquals(places.get(2), JumpList.named(places, "beacon").orElseThrow(), "a known place");
        assertEquals(places.get(3), JumpList.named(places, "  home ").orElseThrow(), "a Backup Core, the name cleaned as a mark's is");
        assertTrue(JumpList.named(places, "nowhere").isEmpty());
    }
}
