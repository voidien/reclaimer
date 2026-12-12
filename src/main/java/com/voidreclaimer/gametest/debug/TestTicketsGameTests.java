package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.TestTickets;
import com.voidreclaimer.gametest.TestTickets.Change;
import com.voidreclaimer.gametest.TestTickets.Event;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The ticket recorder of the GameTest harness ({@code TestTickets}): a ticket that lives a tick or two is seen coming and going. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TestTicketsGameTests {
    private TestTicketsGameTests() {}

    /** Lives one tick of the ticket counter: gone two ticks after it came, as a login's or a portal's short ticket goes. */
    private static final TicketType<ChunkPos> BRIEF = TicketType.create("void_reclaimer_test_brief", Comparator.comparingLong(ChunkPos::toLong), 1);
    /** Lives until it is removed. */
    private static final TicketType<ChunkPos> HELD = TicketType.create("void_reclaimer_test_held", Comparator.comparingLong(ChunkPos::toLong));

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aTicketThatLivesATickIsRecordedComingAndGoing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(892_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ChunkPos chunk = new ChunkPos(pos);
            TestTickets.Recording brief = TestTickets.record(space, BRIEF);
            TestTickets.Recording held = TestTickets.record(space, HELD);
            long from = space.getGameTime();
            space.getChunkSource().addRegionTicket(BRIEF, chunk, 1, chunk);
            space.getChunkSource().addRegionTicket(HELD, chunk, 1, chunk);
            // Added again it is only renewed, and removed twice it goes once: neither is a change the recorder tells of.
            space.getChunkSource().addRegionTicket(HELD, chunk, 1, chunk);
            space.getChunkSource().removeRegionTicket(HELD, chunk, 1, chunk);
            space.getChunkSource().removeRegionTicket(HELD, chunk, 1, chunk);
            helper.runAfterDelay(5, () -> {
                brief.close();
                held.close();
                List<Event> came = brief.on(chunk);
                List<Event> kept = held.events();
                helper.assertTrue(came.size() == 2 && came.get(0).change() == Change.ADDED && came.get(0).gameTick() == from
                        && came.get(0).ticketLevel() == 32 && came.get(0).key().equals(chunk.toString())
                        && came.get(1).change() == Change.TIMED_OUT && came.get(1).gameTick() > from && came.get(1).gameTick() <= from + 3,
                        "the brief ticket, from game tick " + from + ": " + came);
                helper.assertTrue(kept.size() == 2 && kept.get(0).change() == Change.ADDED && kept.get(1).change() == Change.REMOVED
                        && kept.stream().allMatch(event -> event.gameTick() == from && event.chunk().equals(chunk)),
                        "the held ticket, added twice and removed twice in game tick " + from + ": " + kept);
                helper.succeed();
            });
        });
    }
}
