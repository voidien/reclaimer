package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.terraform.SpireList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SpiresReadoutTest {
    @Test
    void noTowersSaysSo() {
        assertEquals(List.of("No assembled Spire towers in loaded chunks of this level"), SpiresReadout.lines(SpireList.EMPTY, Vec3.ZERO));
    }

    @Test
    void towersAreListedNearestFirstWithSectorAndWork() {
        SpireList list = SpireList.EMPTY.with(new SpireList.Entry(new BlockPos(300, 70, 0), 5, false))
                .with(new SpireList.Entry(new BlockPos(10, 64, 0), 0, true));
        assertEquals(List.of("2 towers in loaded chunks, nearest first",
                "  10 64 0: sector 0, at work, 10 blocks away",
                "  300 70 0: sector 5, idle, 300 blocks away"), SpiresReadout.lines(list, new Vec3(0.5, 64.5, 0.5)));
    }

    @Test
    void aTowerOutsideTheSectorsSaysSo() {
        SpireList list = SpireList.EMPTY.with(new SpireList.Entry(new BlockPos(0, 0, 0), com.voidreclaimer.earth.Sectors.NONE, false));
        assertEquals("  0 0 0: outside the sectors, idle, 1 blocks away", SpiresReadout.lines(list, Vec3.ZERO).get(1));
    }

    @Test
    void oneTowerIsNotPlural() {
        SpireList list = SpireList.EMPTY.with(new SpireList.Entry(new BlockPos(0, 0, 0), 15, true));
        assertEquals("1 tower in loaded chunks, nearest first", SpiresReadout.lines(list, Vec3.ZERO).get(0));
    }
}
