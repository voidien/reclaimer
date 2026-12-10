package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.link.RelayList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The pure parts of Grid part 4 ({@link RelayGrids}): which ships' grids are listed, in what order, and the rows' caps. */
class RelayGridsTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));

    private record Seen(UUID ship, double strength) {}

    /** Each ship once by its strongest relay, the strongest first, ties by ship id, and no more than the cap. */
    @Test
    void eachShipOnceStrongestFirstAndCapped() {
        UUID a = new UUID(0, 1);
        UUID b = new UUID(0, 2);
        UUID c = new UUID(0, 3);
        List<Seen> all = List.of(new Seen(a, 0.2), new Seen(b, 0.5), new Seen(a, 0.9), new Seen(c, 0.5));
        assertEquals(List.of(new Seen(a, 0.9), new Seen(b, 0.5), new Seen(c, 0.5)), RelayGrids.strongest(all, Seen::ship, Seen::strength, 8));
        assertEquals(List.of(new Seen(a, 0.9), new Seen(b, 0.5)), RelayGrids.strongest(all, Seen::ship, Seen::strength, 2));
        List<Seen> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            many.add(new Seen(new UUID(1, i), i / 20.0));
        }
        assertEquals(RelayGrids.MOST_GRIDS, RelayGrids.strongest(many, Seen::ship, Seen::strength, RelayGrids.MOST_GRIDS).size());
    }

    /** A far grid keeps at most 64 rows and never more than the answer has left. */
    @Test
    void aFarGridsRowsAreCapped() {
        assertEquals(RelayGrids.MOST_ROWS, RelayGrids.kept(300, 500));
        assertEquals(10, RelayGrids.kept(10, 500));
        assertEquals(5, RelayGrids.kept(300, 5));
        assertEquals(0, RelayGrids.kept(300, -4));
    }

    /**
     * Rows already listed above a far grid are left out of it, the cut counts what the caps left out, a ship not loaded is a header
     * alone, and the answer's room is shared in order.
     */
    @Test
    void farGridsShareTheRoomAndSkipRowsListedAbove() {
        List<GridRow> rows = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            rows.add(GridRow.block(GlobalPos.of(SPACE, new BlockPos(i, 0, 0)), VoidReclaimer.id("relay")));
        }
        RelayList.Entry relay = new RelayList.Entry(new UUID(2, 2), BlockPos.ZERO, new Vec3(10.4, 64, -3.2), true, Optional.of(new UUID(3, 3)));
        RelayGrids.Reached via = new RelayGrids.Reached(SPACE, relay, 1.0);
        GridInfo info = new GridInfo(GridInfo.SHIP, Optional.of("Tug"), SPACE);
        RelayGrids.Grid first = new RelayGrids.Grid(via, new GridCensus.Gathered(info, rows, 3), "Tug");
        RelayGrids.Grid unloaded = new RelayGrids.Grid(via, null, RelayGrids.place(relay));
        RelayGrids.Grid second = new RelayGrids.Grid(via, new GridCensus.Gathered(info, rows.subList(50, 100), 0), "Tug");
        Set<GlobalPos> listed = new HashSet<>(List.of(rows.get(0).place()));
        List<RelayGrids.Listed> out = RelayGrids.listed(List.of(first, unloaded, second), listed, 80);
        assertEquals(64, out.get(0).rows().size());
        assertEquals(rows.get(1), out.get(0).rows().get(0), "a row the own grid lists is listed again");
        assertEquals(3 + 99 - 64, out.get(0).cut());
        assertTrue(out.get(1).rows().isEmpty() && out.get(1).cut() == 0, "a ship not loaded has rows");
        assertEquals("10, 64, -4", out.get(1).grid().name());
        // Rows 50..64 are on the first far grid; the rest of the second's 35 rows get the 16 the answer has left.
        assertEquals(16, out.get(2).rows().size());
        assertEquals(rows.get(65), out.get(2).rows().get(0), "a row a far grid above lists is listed again");
        assertEquals(35 - 16, out.get(2).cut());
    }
}
