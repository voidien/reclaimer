package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperLinks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DronesReadoutTest {
    private static final UUID DRONE = UUID.fromString("12345678-0000-0000-0000-000000000001");
    private static final UUID OWNER = UUID.fromString("abcdef01-0000-0000-0000-000000000002");
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space"));

    private static DroneIndex.Row row(UUID drone, Optional<UUID> owner, HelperLinks links) {
        return new DroneIndex.Row(drone, owner, SPACE, new Vec3(10, 80.25, -4), links, 3L);
    }

    @Test
    void aDroneReadsAsItsIdOwnerLoadedPlaceLinksAndLinkNumber() {
        HelperLinks links = new HelperLinks(Optional.of(new BlockPos(1, 2, 3)), Optional.of(new BlockPos(4, 5, 6)));
        List<String> lines = DronesReadout.lines(List.of(row(DRONE, Optional.of(OWNER), links)), 0, id -> "Ada", id -> id.equals(DRONE));
        assertEquals(List.of("Drone index: 1 drone",
                "  12345678 owner Ada, loaded, at 10.0 80.3 -4.0 in void_reclaimer:deep_space, links source 1,2,3 destination 4,5,6, link number 3"),
                lines);
    }

    @Test
    void anUnownedUnloadedDroneWithNoLinksSaysSo() {
        List<String> lines = DronesReadout.lines(List.of(row(DRONE, Optional.empty(), HelperLinks.EMPTY)), 2, id -> "Ada", id -> false);
        assertEquals(List.of("Drone index: 1 drone",
                "  12345678 owner none, not loaded, at 10.0 80.3 -4.0 in void_reclaimer:deep_space, links none, link number 3",
                "  2 rows that can't be read, kept as saved"), lines);
    }

    @Test
    void aLongIndexListsTheFirstDronesAndCountsTheRest() {
        List<DroneIndex.Row> rows = new ArrayList<>();
        for (int i = 0; i < DronesReadout.MOST + 3; i++) rows.add(row(new UUID(i, i), Optional.empty(), HelperLinks.EMPTY));
        List<String> lines = DronesReadout.lines(rows, 0, id -> "", id -> false);
        assertEquals(DronesReadout.MOST + 2, lines.size());
        assertEquals("Drone index: " + (DronesReadout.MOST + 3) + " drones", lines.get(0));
        assertEquals("  and 3 more", lines.get(lines.size() - 1));
    }
}
