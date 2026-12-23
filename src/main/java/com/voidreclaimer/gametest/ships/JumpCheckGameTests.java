package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.WaitSpots;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpCheck;
import com.voidreclaimer.ship.jump.JumpClear;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * {@code debug jumpcheck} (row {@code n1120w-debug-jumpcheck}): a dry run of a pilot's jump that says what a jump would meet and starts
 * nothing. Runs the real command on a charged deck with its pilot seated, a stone block at the place and a pig floating in the hull, then
 * with a place never visited, a drained drive, a place in another dimension, a pilot out of the seat and a name no one knows.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpCheckGameTests {
    private static final String BATCH = "jump_check";
    private static final BlockPos CHECK = new BlockPos(445_000, 230, 0);
    private static final BlockPos HOVER = new BlockPos(1_797_000, 230, 0);

    private JumpCheckGameTests() {}

    /**
     * {@code JumpClear.ticking} (black holes Phase 5, the orbit catch-up's wait for its landing): a forced chunk ticks its blocks, and so
     * does the middle of a jump's far end, held by its ticket far from any player; the ticket's border chunk is loaded and does not, which
     * only {@code shouldTickBlocksAt} tells apart, and neither does a box that reaches it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChunkAJumpTicketHoldsIsLoadedButDoesNotTick(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos forced = new BlockPos(461_000, 230, 0);
        Vec3 far = Vec3.atCenterOf(new BlockPos(461_000, 230, 3_000));
        TestAreas.inEntityTickingArea(helper, space, forced, 1, () -> {
            helper.assertTrue(JumpClear.ticking(space, new AABB(forced).inflate(2.0)), "a forced chunk does not tick its blocks");
            Jumps.holdFarEnd(space, far);
            int reach = Config.JUMP_FAR_CHUNKS.get();
            ChunkPos centre = new ChunkPos(BlockPos.containing(far));
            ChunkPos border = new ChunkPos(centre.x + reach, centre.z);
            AABB inCentre = new AABB(BlockPos.containing(far)).inflate(1.0);
            AABB inBorder = new AABB(border.getMiddleBlockX(), 230, border.getMiddleBlockZ(), border.getMiddleBlockX() + 1, 231, border.getMiddleBlockZ() + 1);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.getChunkSource().getChunkNow(centre.x, centre.z) != null
                            && space.getChunkSource().getChunkNow(border.x, border.z) != null, "the far end's chunks have not loaded"))
                    .thenExecute(() -> {
                        helper.assertTrue(!JumpClear.ticking(space, inBorder), "the far end's border chunk, loaded only, reads as ticking");
                        helper.assertTrue(JumpClear.ticking(space, inCentre), "the far end's middle, inside its ticket's reach, does not tick");
                        helper.assertTrue(!JumpClear.ticking(space, inCentre.minmax(inBorder)), "a box from the far end's middle to its border reads as ticking");
                        helper.succeed();
                    });
        });
    }

    /** What a command said, and its result. */
    private record Said(int result, List<String> lines) {}

    /** Runs {@code void_reclaimer debug <rest>} as {@code player} with a gamemaster's permission, hearing what it says. */
    private static Said run(ServerPlayer player, String rest) {
        List<String> lines = new ArrayList<>();
        CommandSource sink = TestCommands.hearing(message -> lines.add(message.getString()));
        var source = player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSource(sink);
        try {
            return new Said(player.server.getCommands().getDispatcher().execute("void_reclaimer debug " + rest, source), lines);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("debug " + rest + " did not run: " + e.getMessage());
        }
    }

    /**
     * A jump takes a drone as far off the hull as it hovers over the chest it works on, as the Atmospheric Portal does (the owner,
     * 2026-12-22, n1222z-q-drone-aboard-reach): one 2 blocks over the deck's blocks goes, one 3 over does not, and a pig 2 over stays too.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aJumpTakesADroneThatHoversOverTheHull(GameTestHelper helper) {
        ServerLevel space = JumpGoGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, HOVER, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, HOVER, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                ServerPlayer pilot = JumpGoGameTests.seatedAt(helper, space, deck);
                var blocks = deck.ship().boundingBox();
                Vec3 top = new Vec3((blocks.minX() + blocks.maxX()) / 2.0, blocks.maxY(), (blocks.minZ() + blocks.maxZ()) / 2.0);
                var none = new com.voidreclaimer.helper.HelperLinks(java.util.Optional.empty(), java.util.Optional.empty());
                var near = com.voidreclaimer.helper.HelperDrone.spawn(space, top.add(0, 2.0, 0), none, pilot.getUUID());
                var far = com.voidreclaimer.helper.HelperDrone.spawn(space, top.add(0, 3.0, 0), none, pilot.getUUID());
                Pig pig = JumpGoGameTests.loose(space, EntityType.PIG.create(space), top.add(1.0, 2.0, 0));
                try {
                    JumpCheck check = Jumps.check(pilot, "Nowhere");
                    helper.assertTrue(check.ridersTotal() == 1 && check.riders().equals(java.util.List.of(near.getName().getString())),
                            "a jump would not take just the drone 2 blocks over the hull: " + check.riders() + " of " + check.ridersTotal());
                } finally {
                    near.discard();
                    far.discard();
                    pig.discard();
                    JumpGoGameTests.tidy(space, deck, pilot);
                }
                helper.succeed();
            });
        });
    }

    /**
     * A charged deck, its pilot at the Helm, a block at the place 600 blocks off with its far end loaded, and a pig in the hull: the check
     * says every rule is met, the spot is beside the block and how far that is, the far end is all loaded, the pig would be moved and the
     * pilot (who rides) would not, and the command says what the check does. Nothing changed: no spool, the drive's charge, the deck, the
     * block and the pig as they were. A place never visited reads no chunk loaded and none is loaded by asking. A drained drive, a place in
     * another dimension, a pilot out of the seat and an unknown name each read as the refusal a start would give.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aDebugJumpcheckSaysWhatAJumpWouldMeetAndChangesNothing(GameTestHelper helper) {
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = CHECK.offset(0, 0, 600);
        TestAreas.inEntityTickingArea(helper, space, CHECK, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            JumpGoGameTests.clear(space, far, 13);
            HeldDecks.Deck deck = HeldDecks.build(space, CHECK, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                JumpDriveBlockEntity drive = JumpGoGameTests.driveOn(space, deck);
                JumpGoGameTests.charge(space, drive, Config.JUMP_BUFFER.get());
                ServerPlayer pilot = JumpGoGameTests.seatedAt(helper, space, deck);
                Vec3 start = JumpGoGameTests.middle(deck);
                Vec3 target = start.add(0, 0, 600);
                Vec3 unvisited = start.add(0, 0, -900);
                pilot.setData(ModAttachments.JUMP_PLACES, new JumpPlaces(java.util.List.of(), java.util.List.of(com.voidreclaimer.marks.Waypoint.mark("Far", space.dimension(), target), com.voidreclaimer.marks.Waypoint.mark("Unvisited", space.dimension(), unvisited), com.voidreclaimer.marks.Waypoint.mark("Elsewhere", Level.NETHER, new Vec3(0, 64, 0))), java.util.List.of()));
                BlockPos rock = BlockPos.containing(target);
                space.setBlock(rock, Blocks.STONE.defaultBlockState(), 3);
                Pig pig = JumpGoGameTests.loose(space, EntityType.PIG.create(space), deck.world(deck.local(0.5, 0.05, 1.0)));
                pig.setNoAi(true);
                Vec3 pigAt = pig.position();
                ChunkPos farOff = new ChunkPos(BlockPos.containing(unvisited));
                String seen = "";
                Runnable cleanup = () -> {
                    space.removeBlock(rock, false);
                    pig.discard();
                    JumpGoGameTests.tidy(space, deck, pilot);
                };
                boolean later = false;
                try {
                    long stored = drive.stored();
                    WaitSpots.waitsOn(helper, space, unvisited, "place never visited");
                    helper.assertTrue(space.getChunkSource().getChunkNow(farOff.x, farOff.z) == null, "the place never visited is loaded already");

                    Said said = run(pilot, "jumpcheck @s Far");
                    JumpCheck check = Jumps.check(pilot, "Far");
                    seen = String.join(" | ", said.lines());
                    helper.assertTrue(said.result() == 1 && check.refusals().isEmpty(), "a charged deck, its pilot seated, in range, was not said to spool: " + seen);
                    helper.assertTrue(said.lines().equals(check.lines()), "the command did not say what the check reads: " + seen);
                    helper.assertTrue(said.lines().contains("a pilot's start now: would spool"), "no verdict that it would spool: " + seen);
                    helper.assertTrue(said.lines().stream().anyMatch(line -> line.startsWith("  too_far: 600 blocks off, the range is ") && line.endsWith(" -> ok")),
                            "the distance rule's fact is not there: " + seen);
                    helper.assertTrue(said.lines().stream().anyMatch(line -> line.startsWith("  not_charged: the drives hold " + stored + " FE") && line.endsWith(" -> ok")),
                            "the charge rule's fact is not there: " + seen);
                    int radius = Config.JUMP_FAR_CHUNKS.get();
                    int chunks = (2 * radius + 1) * (2 * radius + 1);
                    helper.assertTrue(check.farEnd() != null && check.farEnd().loaded() == chunks && check.farEnd().total() == chunks,
                            "the far end the test loaded does not read all loaded: " + check.farEnd());
                    JumpCheck.Landing landing = check.landing();
                    helper.assertTrue(landing != null && landing.spot() != null, "no spot beside the block was found: " + seen);
                    AABB landed = JumpGoGameTests.hull(deck).move(landing.spot().subtract(start)).inflate(Config.JUMP_CLEAR_MARGIN.get() - 1.0);
                    helper.assertTrue(landing.offPlace() >= 8.0 && Math.abs(landing.offPlace() - landing.spot().distanceTo(target)) < 1e-9
                            && !landed.contains(Vec3.atCenterOf(rock)), "the spot is on the block, or its distance from the place is wrong: " + seen);
                    helper.assertTrue(landing.cost() == Jumps.cost(space, deck.ship(), start.distanceTo(landing.spot())), "the cost is not the cost at the spot: " + seen);
                    helper.assertTrue(check.ridersTotal() == 1 && check.riders().equals(List.of("Pig")),
                            "the riders are not the one pig (the seated pilot rides, so is not one): " + check.riders() + " of " + check.ridersTotal());

                    helper.assertTrue(Jumps.spooling(deck.ship().getUniqueId()) == null && drive.stored() == stored && JumpGoGameTests.middle(deck).equals(start)
                                    && space.getBlockState(rock).is(Blocks.STONE) && pig.isAlive() && pig.position().equals(pigAt),
                            "the dry run changed something: spool " + Jumps.spooling(deck.ship().getUniqueId()) + ", charge " + drive.stored() + " of " + stored);

                    Said never = run(pilot, "jumpcheck @s Unvisited");
                    seen = String.join(" | ", never.lines());
                    helper.assertTrue(never.lines().contains(String.format(Locale.ROOT, "far end: chunk %d %d, %d each way: 0 of %d chunks loaded now (a spool loads and holds them first)",
                            farOff.x, farOff.z, radius, chunks)), "the far end of a place never visited is not said to be unloaded: " + seen);
                    helper.assertTrue(never.lines().stream().anyMatch(line -> line.startsWith("landing: no clear spot in the loaded chunks")), "a spot was found in chunks not loaded: " + seen);
                    helper.assertTrue(space.getChunkSource().getChunkNow(farOff.x, farOff.z) == null, "asking loaded the chunk of the place");

                    later = true;
                    helper.runAfterDelay(20, () -> {
                        try {
                            helper.assertTrue(space.getChunkSource().getChunkNow(farOff.x, farOff.z) == null, "asking held the far end, and it loaded a few ticks later");
                            refusals(helper, space, pilot, drive);
                            helper.succeed();
                        } finally {
                            cleanup.run();
                        }
                    });
                } finally {
                    if (!later) {
                        cleanup.run();
                    }
                }
            });
        }));
    }

    /** The refusals a start would give: a drained drive, a place in another dimension, an unknown name, a pilot out of the seat. */
    private static void refusals(GameTestHelper helper, ServerLevel space, ServerPlayer pilot, JumpDriveBlockEntity drive) {
        String seen;
        JumpGoGameTests.charge(space, drive, 0L);
        Said drained = run(pilot, "jumpcheck @s Far");
        seen = String.join(" | ", drained.lines());
        helper.assertTrue(drained.result() == 0 && Jumps.check(pilot, "Far").refusals().equals(List.of(JumpRefusal.NOT_CHARGED)), "a drained drive was not the one refusal: " + seen);
        helper.assertTrue(drained.lines().stream().anyMatch(line -> line.startsWith("  not_charged: the drives hold 0 FE") && line.endsWith(" -> BROKEN"))
                && drained.lines().contains("a pilot's start now: refused not_charged"), "the broken charge rule is not marked: " + seen);

        Said elsewhere = run(pilot, "jumpcheck @s Elsewhere");
        seen = String.join(" | ", elsewhere.lines());
        List<JumpRefusal> other = Jumps.check(pilot, "Elsewhere").refusals();
        helper.assertTrue(other.size() >= 2 && other.get(0) == JumpRefusal.OTHER_DIMENSION && other.contains(JumpRefusal.TOO_FAR),
                "a place in the nether did not read other_dimension first and also too_far: " + other);
        helper.assertTrue(elsewhere.lines().contains("far end: not looked at (the place is in another level)")
                && elsewhere.lines().contains("landing: not looked at (the place is in another level)"), "a place in another level had its far end looked at: " + seen);

        Said nobody = run(pilot, "jumpcheck @s Nowhere");
        seen = String.join(" | ", nobody.lines());
        helper.assertTrue(nobody.result() == 0 && nobody.lines().contains("place: " + pilot.getScoreboardName() + " knows none named Nowhere")
                && nobody.lines().contains("a pilot's start now: refused unknown_place"), "a name no one knows was not refused unknown_place: " + seen);

        pilot.stopRiding();
        JumpCheck standing = Jumps.check(pilot, "Far");
        helper.assertTrue(!standing.seated() && standing.refusals().get(0) == JumpRefusal.NOT_SEATED, "a pilot out of the seat did not read not_seated first: " + standing.refusals());
    }
}
