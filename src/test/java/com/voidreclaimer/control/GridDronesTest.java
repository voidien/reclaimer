package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.network.GridDronesPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The pure parts of Grid part 3 ({@link GridDrones}): which links point into a grid, and the order and cap of the drones sent. */
class GridDronesTest {
    private static final BlockPos A = new BlockPos(1, 2, 3);
    private static final BlockPos B = new BlockPos(4, 5, 6);
    private static final BlockPos C = new BlockPos(7, 8, 9);

    /** Every link is listed, in kind order, and only those whose block the grid takes are marked. */
    @Test
    void everyLinkIsListedInKindOrderAndOnlyTheGridsAreMarked() {
        HelperLinks all = new HelperLinks(Optional.of(A), Optional.of(B), Optional.of(C), Optional.of(A), Optional.empty(), Optional.of(B), Optional.of(C));
        List<GridDronesPayload.Link> links = GridDrones.links(all, Set.of(B)::contains);
        assertEquals(List.of("source", "destination", "mine", "collect", "repair", "watch"), links.stream().map(GridDronesPayload.Link::kind).toList());
        assertEquals(List.of(false, true, false, false, true, false), links.stream().map(GridDronesPayload.Link::here).toList());
        assertTrue(GridDrones.linked(links));
        assertFalse(GridDrones.linked(GridDrones.links(all, pos -> false)), "a drone with no link into the grid is linked to it");
        assertEquals(List.of(), GridDrones.links(HelperLinks.EMPTY, pos -> true), "a drone with no links has some");
    }

    /** A ferry linked out of the grid at its source and into it at its destination is linked by its destination alone. */
    @Test
    void aFerryIsLinkedByTheEndInTheGrid() {
        List<GridDronesPayload.Link> links = GridDrones.links(new HelperLinks(Optional.of(A), Optional.of(B)), B::equals);
        assertEquals(List.of(new GridDronesPayload.Link("source", A, false), new GridDronesPayload.Link("destination", B, true)), links);
    }

    /** Seeded: loaded drones come first, each group keeps its order, the cap keeps the first and counts the rest. */
    @Test
    void loadedComeFirstInOrderAndTheCapCountsTheRest() {
        Random random = new Random(59);
        for (int round = 0; round < 200; round++) {
            int size = random.nextInt(40);
            int most = random.nextInt(30);
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                all.add(random.nextBoolean() ? i : -i - 1);
            }
            GridDrones.Cut<Integer> cut = GridDrones.order(all, n -> n >= 0, most);
            List<Integer> expected = new ArrayList<>(all.stream().filter(n -> n >= 0).toList());
            expected.addAll(all.stream().filter(n -> n < 0).toList());
            int kept = Math.min(most, size);
            assertEquals(expected.subList(0, kept), cut.kept(), "round " + round);
            assertEquals(size - kept, cut.cut(), "round " + round);
        }
    }
}
