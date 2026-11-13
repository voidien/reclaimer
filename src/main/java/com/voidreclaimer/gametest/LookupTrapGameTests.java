package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.LookupTrap;
import com.voidreclaimer.mixin.ServerChunkCacheInvoker;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector2i;

/** {@code debug lookups} (i019): the trap on the server's chunk lookup, on a real Sable plot that nobody holds. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LookupTrapGameTests {
    private LookupTrapGameTests() {}

    /** A chunk inside Sable's plot region that no plot has been made for, searched from the far end where ships are made last. */
    private static ChunkPos unheldPlotChunk(GameTestHelper helper, ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        helper.assertTrue(container != null, "the level has no Sable plot container");
        Vector2i origin = container.getOrigin();
        int plotLog = container.getLogPlotSize();
        int side = 1 << container.getLogSideLength();
        // Sable's origin is in plots, not chunks: the plot at (i, j) starts at chunk ((origin.x + i) << log, (origin.y + j) << log).
        for (int k = side - 1; k >= Math.max(0, side - 64); k--) {
            ChunkPos at = new ChunkPos((origin.x + k) << plotLog, (origin.y + k) << plotLog);
            if (container.inBounds(at) && container.getPlot(at) == null && container.getChunk(at) == null) {
                return at;
            }
        }
        String none = "no plot chunk without a plot among the last 64 of the region";
        helper.fail(none);
        throw new AssertionError(none);
    }

    /** The lookup, from a method of its own so that two asks name one caller. */
    private static LevelChunk look(ServerLevel level, ChunkPos at) {
        return level.getChunk(at.x, at.z);
    }

    /**
     * A lookup of a plot chunk that no plot holds is answered with Sable's shared empty chunk. With the trap on, each such answer is
     * recorded against the method that asked (here {@code look}, not the lookup's own frames), as missing and not stale since no plot
     * holds the chunk, and one answered from the lookup's memory is caught too; with the trap off, nothing is recorded.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLookupOfAPlotChunkNobodyHoldsNamesItsCaller(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkPos spot = unheldPlotChunk(helper, space);
        try {
            LookupTrap.clear();
            LookupTrap.arm(false);
            helper.assertTrue(look(space, spot) instanceof EmptyLevelChunk, "the lookup of an unheld plot chunk was not Sable's empty chunk");
            helper.assertTrue(LookupTrap.hits().isEmpty(), "a trap that is off recorded " + LookupTrap.hits());
            ((ServerChunkCacheInvoker) space.getChunkSource()).void_reclaimer$clearCache();

            LookupTrap.arm(true);
            look(space, spot);
            look(space, spot);
            List<LookupTrap.Hit> hits = LookupTrap.hits();
            helper.assertTrue(hits.size() == 1, "the two lookups were recorded as " + hits);
            LookupTrap.Hit hit = hits.get(0);
            helper.assertTrue(hit.caller().startsWith(LookupTrapGameTests.class.getName() + ".look:"), "the caller was named " + hit.caller());
            helper.assertTrue(hit.kind() == LookupTrap.Kind.MISSING, "an unheld chunk was called " + hit.kind());
            helper.assertTrue(hit.count() == 2, "the lookup and the one answered from memory counted " + hit.count());
            helper.assertTrue(hit.chunkX() == spot.x && hit.chunkZ() == spot.z, "the chunk was recorded as " + hit.chunkX() + " " + hit.chunkZ());
        } finally {
            LookupTrap.arm(false);
            LookupTrap.clear();
            ((ServerChunkCacheInvoker) space.getChunkSource()).void_reclaimer$clearCache();
        }
        helper.succeed();
    }

    /**
     * The command itself: {@code on} says the trap is on with no callers yet, a bare {@code debug lookups} lists the one caller the lookup
     * made (its kind, its count, its name and its first chunk), {@code off} keeps the list and {@code clear} empties it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theCommandSwitchesTheTrapAndListsWhatItCaught(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkPos spot = unheldPlotChunk(helper, space);
        List<String> lines = new ArrayList<>();
        CommandSource capture = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = space.getServer().createCommandSourceStack().withSource(capture).withPermission(Commands.LEVEL_GAMEMASTERS);
        Commands commands = space.getServer().getCommands();
        try {
            commands.performPrefixedCommand(source, "void_reclaimer debug lookups clear");
            lines.clear();
            commands.performPrefixedCommand(source, "void_reclaimer debug lookups on");
            helper.assertTrue(lines.equals(List.of("Lookup trap on: 0 callers answered with the empty chunk")), "on said " + lines);

            look(space, spot);
            lines.clear();
            commands.performPrefixedCommand(source, "void_reclaimer debug lookups");
            helper.assertTrue(lines.size() == 2, "the list was " + lines);
            helper.assertTrue(lines.get(0).equals("Lookup trap on: 1 caller answered with the empty chunk"), "the heading was " + lines.get(0));
            helper.assertTrue(lines.get(1).startsWith("MISSING x1 " + LookupTrapGameTests.class.getName() + ".look:")
                    && lines.get(1).endsWith("(first at chunk " + spot.x + " " + spot.z + ")"), "the caller line was " + lines.get(1));

            lines.clear();
            commands.performPrefixedCommand(source, "void_reclaimer debug lookups off");
            helper.assertTrue(lines.size() == 2 && lines.get(0).equals("Lookup trap off: 1 caller answered with the empty chunk"), "off said " + lines);
            helper.assertTrue(!LookupTrap.armed(), "off left the trap armed");

            lines.clear();
            commands.performPrefixedCommand(source, "void_reclaimer debug lookups clear");
            helper.assertTrue(lines.equals(List.of("Lookup trap off: 0 callers answered with the empty chunk")), "clear said " + lines);
        } finally {
            LookupTrap.arm(false);
            LookupTrap.clear();
            ((ServerChunkCacheInvoker) space.getChunkSource()).void_reclaimer$clearCache();
        }
        helper.succeed();
    }
}
