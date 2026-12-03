package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.debug.LookupTrap.Frame;
import com.voidreclaimer.debug.LookupTrap.Kind;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The lookup trap's pure parts (i019): who counts as the caller, what an empty answer means, and the table of callers. */
class LookupTrapTest {
    private static final Frame TRAP = new Frame("com.voidreclaimer.debug.LookupTrap", "caught", 90);
    private static final Frame CACHE = new Frame("net.minecraft.server.level.ServerChunkCache", "getChunk", 70);
    private static final Frame LEVEL_CHUNK = new Frame("net.minecraft.world.level.Level", "getChunk", 12);
    private static final Frame LEVEL_STATE = new Frame("net.minecraft.world.level.Level", "getBlockState", 40);
    private static final Frame READER = new Frame("net.minecraft.world.level.LevelReader", "getBlockState", 5);

    @Test
    void theCallerIsTheFirstFrameUnderTheLookupsOwnChain() {
        List<Frame> stack = List.of(TRAP, CACHE, LEVEL_CHUNK, LEVEL_STATE,
                new Frame("com.voidreclaimer.ship.HelmSeat", "follow", 77),
                new Frame("net.minecraft.world.entity.Entity", "tick", 300));
        assertEquals("com.voidreclaimer.ship.HelmSeat.follow:77", LookupTrap.caller(stack));
    }

    @Test
    void aGameFrameBetweenTheChainAndTheModStillLeavesTheModAsTheCaller() {
        List<Frame> stack = List.of(TRAP, CACHE, LEVEL_CHUNK, new Frame("net.minecraft.world.level.BlockGetter", "clip", 3),
                new Frame("net.minecraft.world.phys.shapes.CollisionContext", "of", 8),
                new Frame("com.example.propulsion.Raycast", "cast", 21));
        assertEquals("com.example.propulsion.Raycast.cast:21", LookupTrap.caller(stack));
    }

    @Test
    void aStackOfTheGameAloneNamesItsFirstFrameAndSaysSo() {
        List<Frame> stack = List.of(TRAP, CACHE, LEVEL_CHUNK, READER,
                new Frame("net.minecraft.world.entity.item.ItemEntity", "tick", 99),
                new Frame("net.minecraft.server.level.ServerLevel", "tick", 10));
        assertEquals("net.minecraft.world.entity.item.ItemEntity.tick:99 (the game alone)", LookupTrap.caller(stack));
    }

    @Test
    void aLookupMadeAgainOnTheMainThreadForAnotherThreadIsLeftToThatThreadsOwnAnswer() {
        List<Frame> stack = List.of(TRAP, CACHE, new Frame("net.minecraft.server.level.ServerChunkCache", "lambda$getChunk$0", 60),
                new Frame("java.util.concurrent.CompletableFuture$AsyncSupply", "run", 1768),
                new Frame("com.voidreclaimer.ship.HelmSeat", "follow", 77));
        assertNull(LookupTrap.caller(stack));
    }

    @Test
    void aStackWithNothingButTheChainHasNoCaller() {
        assertNull(LookupTrap.caller(List.of(TRAP, CACHE, LEVEL_CHUNK)));
    }

    @Test
    void aChunkAPlotHoldsNowIsStaleAndOneNoPlotHoldsIsMissing() {
        assertEquals(Kind.STALE, LookupTrap.kind(true));
        assertEquals(Kind.MISSING, LookupTrap.kind(false));
    }

    @Test
    void theSameCallerAndKindIsOneLineWithACountAndTheFirstChunk() {
        LookupTrap.Table table = new LookupTrap.Table(8);
        table.add("a.B.c:1", Kind.MISSING, 5, 6);
        table.add("a.B.c:1", Kind.MISSING, 7, 8);
        table.add("a.B.c:1", Kind.STALE, 9, 10);
        List<LookupTrap.Hit> hits = table.list();
        assertEquals(List.of(new LookupTrap.Hit("a.B.c:1", Kind.MISSING, 5, 6, 2), new LookupTrap.Hit("a.B.c:1", Kind.STALE, 9, 10, 1)), hits);
    }

    @Test
    void aFullTableCountsWhatItDoesNotKeepAndKeepsCountingTheOnesItHas() {
        LookupTrap.Table table = new LookupTrap.Table(2);
        table.add("one", Kind.MISSING, 0, 0);
        table.add("two", Kind.MISSING, 0, 0);
        table.add("three", Kind.MISSING, 0, 0);
        table.add("one", Kind.MISSING, 1, 1);
        assertEquals(2, table.list().size());
        assertEquals(1, table.dropped());
        assertEquals(2, table.list().get(0).count());
        table.clear();
        assertEquals(0, table.list().size());
        assertEquals(0, table.dropped());
    }

    @Test
    void aCallerIsMarkedWithTheThreadThatAsked() {
        assertEquals("mod.Ship.load:12 (main)", LookupTrap.asked("mod.Ship.load:12", true));
        assertEquals("mod.Ship.load:12 (other thread)", LookupTrap.asked("mod.Ship.load:12", false));
        assertEquals("net.minecraft.A.b:3 (the game alone) (other thread)", LookupTrap.asked("net.minecraft.A.b:3 (the game alone)", false));
    }
}
