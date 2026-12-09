package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.terraform.SpireClaims;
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

    @Test
    void noClaimsSaysSo() {
        assertEquals(List.of("No sector is held by a Spire's pulse in this level"), SpiresReadout.claimLines(null, SpireList.EMPTY));
        assertEquals(List.of("No sector is held by a Spire's pulse in this level"), SpiresReadout.claimLines(SpireClaims.EMPTY, SpireList.EMPTY));
    }

    @Test
    void claimsAreListedBySectorWithTheirTower() {
        SpireClaims claims = SpireClaims.EMPTY.with(9, new BlockPos(300, 70, 0)).with(2, new BlockPos(10, 64, 0)).with(4, new BlockPos(-5, 80, 600));
        SpireList list = SpireList.EMPTY.with(new SpireList.Entry(new BlockPos(10, 64, 0), 2, true))
                .with(new SpireList.Entry(new BlockPos(300, 70, 0), 9, false));
        assertEquals(List.of("3 sectors held by a Spire's pulse",
                "  sector 2: the Spire at 10 64 0, at work",
                "  sector 4: the Spire at -5 80 600, its tower not in loaded chunks",
                "  sector 9: the Spire at 300 70 0, idle"), SpiresReadout.claimLines(claims, list));
    }

    @Test
    void oneClaimIsNotPlural() {
        assertEquals("1 sector held by a Spire's pulse", SpiresReadout.claimLines(SpireClaims.EMPTY.with(0, BlockPos.ZERO), SpireList.EMPTY).get(0));
    }
}
