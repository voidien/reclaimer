package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The names a script reads for a drone's job (CC track, item 8): the kind of job its links make, from the links alone. */
class DroneJobsTest {
    private static final BlockPos A = new BlockPos(1, 2, 3);
    private static final BlockPos B = new BlockPos(4, 5, 6);

    @Test
    void noLinksIsNoJob() {
        assertEquals("none", DroneJobs.job(HelperLinks.EMPTY));
    }

    @Test
    void aSourceOrADestinationIsAFerryEvenWhenIncomplete() {
        assertEquals("ferry", DroneJobs.job(new HelperLinks(Optional.of(A), Optional.of(B))));
        assertEquals("ferry", DroneJobs.job(HelperLinks.EMPTY.withSource(A)));
        assertEquals("ferry", DroneJobs.job(HelperLinks.EMPTY.withDestination(B)));
    }

    @Test
    void aMinePointIsAMiner() {
        assertEquals("mine", DroneJobs.job(HelperLinks.EMPTY.withMine(A).withDestination(B)));
    }

    @Test
    void aCollectPointIsACollectorAndOutranksTheRest() {
        assertEquals("collect", DroneJobs.job(HelperLinks.EMPTY.withCollect(A)));
        assertEquals("collect", DroneJobs.job(HelperLinks.EMPTY.withCollect(A).withDestination(B)));
    }

    @Test
    void aCollectorsDustTankIsItsDestinationAndKeepsItsPoint() {
        HelperLinks links = HelperLinks.EMPTY.withCollect(A).withDestination(B);
        assertEquals(Optional.of(A), links.collect());
        assertEquals(Optional.of(B), links.destination());
        assertEquals("collect", DroneJobs.job(links));
    }

    @Test
    void aRepairPadIsARepairer() {
        assertEquals("repair", DroneJobs.job(HelperLinks.EMPTY.withRepair(new net.minecraft.core.BlockPos(1, 2, 3))));
    }

    @Test
    void aWatchPadIsAWatcher() {
        assertEquals("watch", DroneJobs.job(HelperLinks.EMPTY.withWatch(new net.minecraft.core.BlockPos(1, 2, 3))));
    }
}
