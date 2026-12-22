package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.AtmosphericPortalBlock;
import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.PortalLinks;
import com.voidreclaimer.earth.PortalShape;
import com.voidreclaimer.earth.PortalTravel;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.function.BooleanSupplier;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 11 slice: building, lighting and breaking an Atmospheric Portal frame. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortalGameTests {
    private static final int WIDTH = 12;
    private static final int HEIGHT = 6;

    private PortalGameTests() {}

    /** A ring of frame blocks around a WIDTH x HEIGHT interior whose bottom-left block is {@code origin}, width along X. */
    private static void buildFrame(ServerLevel level, BlockPos origin) {
        buildFrame(level, origin, ModBlocks.PORTAL_FRAME.get());
    }

    private static void buildFrame(ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Block block) {
        for (int across = -1; across <= WIDTH; across++) {
            for (int up = -1; up <= HEIGHT; up++) {
                boolean interior = across >= 0 && across < WIDTH && up >= 0 && up < HEIGHT;
                boolean corner = (across == -1 || across == WIDTH) && (up == -1 || up == HEIGHT);
                if (!interior && !corner) {
                    level.setBlock(origin.east(across).above(up), block.defaultBlockState(), 3);
                }
            }
        }
    }

    private static void clear(ServerLevel level, BlockPos origin) {
        for (int across = -2; across <= WIDTH + 1; across++) {
            for (int up = -2; up <= HEIGHT + 1; up++) {
                level.setBlock(origin.east(across).above(up), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static int panes(ServerLevel level, BlockPos origin) {
        int count = 0;
        for (int across = 0; across < WIDTH; across++) {
            for (int up = 0; up < HEIGHT; up++) {
                if (level.getBlockState(origin.east(across).above(up)).is(ModBlocks.ATMOSPHERIC_PORTAL.get())) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Takes down the return gate a trip built on ruined Earth, so its panes leave that level's list: left lit, the first trip's 72 panes
     * stayed on the list for the rest of the run. Each pane goes, and off the list with it. A pane whose chunk was let go and came back
     * as the generator made it (a GameTest run saves no chunks) is not there to go, so its stale row is dropped by hand. The next trip
     * builds the gate again ({@link PortalTravel#ensureGate}). Returns how many of the gate's panes are still lit or listed: none.
     */
    private static long takeDownTheReturnGate(ServerLevel earth) {
        java.util.Optional<PortalLinks.Gate> gate = earth.getData(ModAttachments.PORTAL_LINKS).gate();
        if (gate.isEmpty()) {
            return 0;
        }
        PortalShape.Rect rect = gate.get().rect();
        rect.forEach(pane -> earth.setBlock(pane, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL));
        com.voidreclaimer.earth.PortalPanes listed = earth.getData(ModAttachments.PORTAL_PANES);
        for (BlockPos pane : listed.panes()) {
            if (rect.contains(pane) && !earth.getBlockState(pane).is(ModBlocks.ATMOSPHERIC_PORTAL.get())) {
                listed = listed.without(pane);
            }
        }
        earth.setData(ModAttachments.PORTAL_PANES, listed);
        java.util.Set<BlockPos> left = new java.util.HashSet<>();
        listed.panes().stream().filter(rect::contains).forEach(left::add);
        rect.forEach(pane -> {
            if (earth.getBlockState(pane).is(ModBlocks.ATMOSPHERIC_PORTAL.get())) {
                left.add(pane);
            }
        });
        return left.size();
    }

    /** Takes down the return gate a trip of the test built, and fails the test if any of its panes is still lit or listed. */
    private static void assertTheReturnGateIsDown(GameTestHelper helper, ServerLevel space) {
        long left = takeDownTheReturnGate(space.getServer().getLevel(RuinedEarth.DIMENSION));
        helper.assertTrue(left == 0, "the trip left " + left + " of the return gate's panes lit or on ruined Earth's portal list");
    }

    /** The one-tick trip's gate goes even when the test failed before taking it down. */
    @AfterBatch(batch = "portal_one_tick")
    public static void afterOneTick(ServerLevel level) {
        takeDownTheReturnGate(level.getServer().getLevel(RuinedEarth.DIMENSION));
    }

    /** The swept trip's gate goes even when the test failed before taking it down. */
    @AfterBatch(batch = "portal_swept")
    public static void afterSwept(ServerLevel level) {
        takeDownTheReturnGate(level.getServer().getLevel(RuinedEarth.DIMENSION));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipSizedFrameLightsAndBreaksTogether(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_000, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                clear(space, origin);
                buildFrame(space, origin);
                helper.assertTrue(AtmosphericPortals.findFrame(space, origin.below()).isPresent(), "frame not found from its own block");
                helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "frame did not light");
                helper.assertTrue(panes(space, origin) == WIDTH * HEIGHT, "wrong pane count: " + panes(space, origin));
                helper.assertTrue(space.getBlockState(origin).getValue(AtmosphericPortalBlock.AXIS) == Direction.Axis.X, "wrong axis");

                // Breaking any frame block takes the whole portal with it.
                space.setBlock(origin.above(HEIGHT).east(4), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(panes(space, origin) == 0, "panes left after the frame broke: " + panes(space, origin));
                helper.succeed();
            } finally {
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            }
        });
    }

    /**
     * The ships' look at the portals ({@link ShipPortalTravel#rects}) searches a lit portal's frame once, not once for each of its
     * panes, and never reads a pane on the level's list whose chunk is not loaded, since reading it would load the chunk. A far portal
     * left lit (the portal scene's two, 144 panes) cost every later tick 144 frame searches and chunk loads while any ship existed: the
     * 11-29 verify slowdown. The look asks about each pane it would read, so the test counts those questions for its own panes.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theShipsLookSearchesALitPortalOnceAndLeavesAFarPanesChunkUnloaded(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_900, 64, 0);
        BlockPos far = new BlockPos(2_900_000, 64, 2_900_000);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                clear(space, origin);
                buildFrame(space, origin);
                helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "frame did not light");
                helper.assertFalse(space.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far pane's chunk was loaded before the look");
                space.setData(ModAttachments.PORTAL_PANES, space.getData(ModAttachments.PORTAL_PANES).with(far));
                int[] asked = {0, 0};
                java.util.List<PortalShape.Rect> rects = ShipPortalTravel.rects(space, pane -> {
                    if (pane.equals(far)) {
                        asked[1]++;
                    } else if (pane.getZ() == origin.getZ() && pane.getX() >= origin.getX() && pane.getX() < origin.getX() + WIDTH
                            && pane.getY() >= origin.getY() && pane.getY() < origin.getY() + HEIGHT) {
                        asked[0]++;
                    }
                    return true;
                });
                boolean farLoaded = space.hasChunk(far.getX() >> 4, far.getZ() >> 4);
                long found = rects.stream().filter(rect -> rect.contains(origin)).count();
                helper.assertFalse(farLoaded, "the ships' look loaded the far pane's chunk");
                helper.assertTrue(found == 1, "the lit portal should be one rectangle, not " + found);
                helper.assertTrue(asked[0] == 1, "the look read the lit portal from " + asked[0] + " of its " + WIDTH * HEIGHT + " panes, not once");
                helper.assertTrue(asked[1] == 1, "the look asked about the far pane " + asked[1] + " times, not once");
                helper.succeed();
            } finally {
                space.setData(ModAttachments.PORTAL_PANES, space.getData(ModAttachments.PORTAL_PANES).without(far));
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            }
        });
    }

    /** Any block in {@code #void_reclaimer:portal_frame} makes a frame: the test pack adds Obsidian and Crying Obsidian to it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anyBlockInThePortalFrameTagMakesAFrame(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_000, 64, 1_200);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                clear(space, origin);
                buildFrame(space, origin, Blocks.OBSIDIAN);
                helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "a frame of a block in the tag did not light");
                helper.assertTrue(panes(space, origin) == WIDTH * HEIGHT, "wrong pane count: " + panes(space, origin));
                space.setBlock(origin.above(HEIGHT).east(2), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
                helper.assertTrue(panes(space, origin) == WIDTH * HEIGHT, "swapping a frame block for another in the tag put the portal out");
                space.setBlock(origin.above(HEIGHT).east(4), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(panes(space, origin) == 0, "panes left after the frame broke: " + panes(space, origin));
                helper.succeed();
            } finally {
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            }
        });
    }

    /**
     * A ring 3 wide and 4 high inside does not light and the Igniter calls it too small, one 5 high does (rows
     * n1220d-portal-mech-fit and n1221b-portal-ring-width); panes standing in a 3 by 3 ring, as a world lit before
     * 2026-12-21 holds them, are still found as a portal (row n1221b-portal-old-rings).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRingLightsAtFiveHighAndAnOldSmallerPortalStillWorks(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_100, 64, 2_400);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                clearSmall(space, origin);
                smallRing(space, origin, 4);
                helper.assertFalse(AtmosphericPortals.tryLight(space, origin.below()), "a ring 4 high lit");
                helper.assertTrue(AtmosphericPortals.problem(space, origin.below()) == PortalShape.Problem.TOO_SMALL,
                        "a ring 4 high read as " + AtmosphericPortals.problem(space, origin.below()));
                clearSmall(space, origin);
                smallRing(space, origin, 5);
                helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "a ring 3 wide and 5 high did not light");
                clearSmall(space, origin);
                smallRing(space, origin, 3);
                BlockState pane = ModBlocks.ATMOSPHERIC_PORTAL.get().defaultBlockState().setValue(AtmosphericPortalBlock.AXIS, Direction.Axis.X);
                for (int across = 0; across < 3; across++) {
                    for (int up = 0; up < 3; up++) {
                        space.setBlock(origin.east(across).above(up), pane, 2);
                    }
                }
                var rect = AtmosphericPortals.rectAround(space, origin.east().above());
                helper.assertTrue(rect.isPresent() && rect.get().width() == 3 && rect.get().height() == 3,
                        "an old 3 by 3 portal is not found: " + rect);
                helper.succeed();
            } finally {
                clearSmall(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
            }
        });
    }

    /**
     * A Mech crossing to Earth for the first time is sent the engage after the change (so after its body is synced), and told its
     * thrusters are engaged; crossing again it is only told to hold Space (row n1220d-earth-first-fall). Through the portal's own
     * transition, so the order of the arrival's callback and the dimension-changed event is the game's.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMechsFirstFallToEarthEngagesItsThrustersAndNoLaterOne(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos at = new BlockPos(13_100, 80, 3_000);
        space.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
                helper.assertFalse(com.voidreclaimer.replicator.Replicator.data(player).dimensionsVisited().contains(RuinedEarth.DIMENSION.location()),
                        "a new test player has been to Earth already");
                TestPlayers.Recorder engaged = TestPlayers.record(player, com.voidreclaimer.network.EngageThrustersPayload.TYPE);
                java.util.List<net.minecraft.network.protocol.Packet<?>> titles = TestPlayers.recordPackets(player,
                        net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket.class);
                player.changeDimension(PortalTravel.destination(space, player, at));
                helper.assertTrue(player.level() == earth, "the Mech did not reach Earth");
                helper.assertTrue(engaged.lastSent(com.voidreclaimer.network.EngageThrustersPayload.class) != null,
                        "the first arrival did not engage the thrusters");
                helper.assertTrue(subtitleKey(titles).equals("title.void_reclaimer.engage.first_subtitle"),
                        "the first arrival was told " + subtitleKey(titles));

                player.changeDimension(PortalTravel.destination(earth, player, player.blockPosition()));
                helper.assertTrue(player.level() != earth, "the Mech did not leave Earth");
                engaged = TestPlayers.record(player, com.voidreclaimer.network.EngageThrustersPayload.TYPE);
                titles = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket.class);
                player.changeDimension(PortalTravel.destination((ServerLevel) player.level(), player, player.blockPosition()));
                helper.assertTrue(player.level() == earth, "the Mech did not reach Earth again");
                helper.assertTrue(engaged.lastSent(com.voidreclaimer.network.EngageThrustersPayload.class) == null,
                        "a later arrival engaged the thrusters");
                helper.assertTrue(subtitleKey(titles).equals("title.void_reclaimer.engage.subtitle"), "a later arrival was told " + subtitleKey(titles));
                helper.succeed();
            } finally {
                TestPlayers.stopRecording(player);
                TestPlayers.remove(player);
                space.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            }
        });
    }

    /**
     * A Mech that comes back to the game in mid-air over Earth is sent the engage as it logs in, whatever number of times it has been
     * there; one that left standing on the ground, one with its thrusters switched off and a Drone, which always flies, are sent nothing
     * (row n1221j-earth-rejoin-thrusters). Through the real player file, which is where standing on the ground is read from.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMechBackInMidAirOverEarthIsEngagedAndOneOnTheGroundWalks(GameTestHelper helper) {
        ServerPlayer[] player = {TestPlayers.survivalOnRuinedEarth(helper, 1_610_000.5, 300, 0.5)};
        var flight = com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS;
        try {
            com.voidreclaimer.body.Bodies.store(player[0], com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
            assertEngagesAtLogin(helper, player, false, 1, "a Mech back in mid-air");
            assertEngagesAtLogin(helper, player, true, 0, "a Mech back on the ground");

            player[0].setData(flight, player[0].getData(flight).withThrustersOff(true));
            assertEngagesAtLogin(helper, player, false, 0, "a Mech with its thrusters switched off");
            player[0].setData(flight, player[0].getData(flight).withThrustersOff(false));

            com.voidreclaimer.body.Bodies.store(player[0], com.voidreclaimer.body.Bodies.starter());
            assertEngagesAtLogin(helper, player, false, 0, "a Drone, which always flies there,");
            helper.succeed();
        } finally {
            TestPlayers.remove(player[0]);
        }
    }

    /**
     * Logs {@code player[0]} out, on the ground or off it, and back in through its player file, puts the player that came back in its
     * place and checks how many engages it was sent as it logged in.
     */
    private static void assertEngagesAtLogin(GameTestHelper helper, ServerPlayer[] player, boolean onGround, int engages, String who) {
        com.mojang.authlib.GameProfile account = player[0].getGameProfile();
        player[0].setOnGround(onGround);
        TestPlayers.remove(player[0]);
        TestPlayers.Recorder sent = TestPlayers.record(account.getId(), com.voidreclaimer.network.EngageThrustersPayload.TYPE);
        player[0] = TestPlayers.joinAs(helper, account.getId(), account.getName());
        helper.assertTrue(RuinedEarth.is(player[0].level()) && player[0].onGround() == onGround, who + " did not come back to Earth as it left");
        int got = sent.count(com.voidreclaimer.network.EngageThrustersPayload.class);
        helper.assertTrue(got == engages, who + " was sent " + got + " engages at its login, not " + engages);
    }

    /** A ring 3 wide and {@code height} high inside, its bottom-left inside block {@code origin}, width along X, corners left out. */
    private static void smallRing(ServerLevel level, BlockPos origin, int height) {
        for (int across = -1; across <= 3; across++) {
            for (int up = -1; up <= height; up++) {
                boolean interior = across >= 0 && across < 3 && up >= 0 && up < height;
                boolean corner = (across == -1 || across == 3) && (up == -1 || up == height);
                if (!interior && !corner) {
                    level.setBlock(origin.east(across).above(up), ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
                }
            }
        }
    }

    private static void clearSmall(ServerLevel level, BlockPos origin) {
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -2, 0), origin.offset(4, 7, 0))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** The translation key of the last subtitle in {@code titles}, or "none". */
    private static String subtitleKey(java.util.List<net.minecraft.network.protocol.Packet<?>> titles) {
        for (int i = titles.size() - 1; i >= 0; i--) {
            if (titles.get(i) instanceof net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket subtitle
                    && subtitle.text().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words) {
                return words.getKey();
            }
        }
        return "none";
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenFrameDoesNotLight(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_100, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                clear(space, origin);
                buildFrame(space, origin);
                space.setBlock(origin.west().above(2), Blocks.AIR.defaultBlockState(), 3);
                helper.assertFalse(AtmosphericPortals.tryLight(space, origin.below()), "a frame with a gap lit");
                helper.assertTrue(panes(space, origin) == 0, "panes appeared");
                helper.assertTrue(AtmosphericPortals.problem(space, origin.below()) == PortalShape.Problem.OPEN,
                        "a gap read as " + AtmosphericPortals.problem(space, origin.below()));
                // Whole again, with a block inside: the igniter says to clear it (UI 6.5b).
                space.setBlock(origin.west().above(2), ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
                space.setBlock(origin.east(4).above(3), Blocks.STONE.defaultBlockState(), 3);
                helper.assertFalse(AtmosphericPortals.tryLight(space, origin.below()), "a frame with stone inside lit");
                helper.assertTrue(AtmosphericPortals.problem(space, origin.below()) == PortalShape.Problem.BLOCKED,
                        "stone inside read as " + AtmosphericPortals.problem(space, origin.below()));
                BlockPos stone = origin.east(4).above(3);
                var said = com.voidreclaimer.earth.PortalIgniterItem.why(space, origin.below());
                helper.assertTrue(said.equals(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.portal.frame.blocked_by",
                        Blocks.STONE.getName(), stone.getX(), stone.getY(), stone.getZ())), "with stone inside the igniter says " + said);
                helper.succeed();
            } finally {
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theIgniterLightsTheFrameAndIsUsedUp(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_200, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                clear(space, origin);
                buildFrame(space, origin);
                ServerPlayer player = TestPlayers.join(helper);
                ItemStack igniter = new ItemStack(ModItems.PORTAL_IGNITER.get(), 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, igniter);
                BlockPos clicked = origin.below().east(3);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).add(0, 0.5, 0), Direction.UP, clicked, false);
                // Survival players use the item up; creative ones keep it.
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                InteractionResult result = igniter.useOn(new UseOnContext(space, player, InteractionHand.MAIN_HAND, igniter, hit));
                helper.assertTrue(result.consumesAction(), "igniter did nothing: " + result);
                helper.assertTrue(panes(space, origin) == WIDTH * HEIGHT, "igniter did not fill the frame");
                helper.assertTrue(igniter.getCount() == 1, "igniter not used up: " + igniter.getCount());
                helper.succeed();
            } finally {
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            }
        });
    }

    /** Calls {@code each} once per tick until {@code done}, then {@code then}; fails the test when the budget runs out. */
    private static void until(GameTestHelper helper, String leg, ServerPlayer player, int budget, BooleanSupplier done, Runnable each, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
            return;
        }
        if (budget <= 0) {
            helper.fail("timed out waiting for the " + leg + ": player in " + player.level().dimension().location() + " at " + player.position()
                    + ", portalProcess=" + player.portalProcess + ", cooldown=" + player.getPortalCooldown() + ", alive=" + player.isAlive());
            return;
        }
        each.run();
        helper.runAfterDelay(1, () -> until(helper, leg, player, budget - 1, done, each, then));
    }

    /** Puts the player in the pane at {@code pos} each tick, as walking through it would. */
    private static void standIn(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        level.getBlockState(pos).entityInside(level, pos, player);
        player.doTick();
    }

    /** A Ship, Titan or Colossus stays in orbit; a Shuttle fits. On Earth nothing is held back, so a body can't be stranded there. */
    @GameTest(template = "empty")
    public static void bigBodiesStayInOrbitAndAShuttleGoesDown(GameTestHelper helper) {
        var player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        var pane = com.voidreclaimer.registry.ModBlocks.ATMOSPHERIC_PORTAL.get().defaultBlockState();
        var pos = player.blockPosition();
        var space = player.serverLevel();
        for (var key : java.util.List.of(com.voidreclaimer.body.BuiltinBodies.SHIP, com.voidreclaimer.body.BuiltinBodies.TITAN,
                com.voidreclaimer.body.BuiltinBodies.COLOSSUS)) {
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(key));
            var told = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            pane.entityInside(space, pos, player);
            helper.assertTrue(player.portalProcess == null, key.location().getPath() + " started through the portal");
            helper.assertTrue(told.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket said
                    && said.overlay() && said.content().equals(net.minecraft.network.chat.Component.translatable("message.void_reclaimer.portal.stays_in_orbit"))),
                    key.location().getPath() + " was not told why it stays: " + told);
        }
        helper.assertFalse(com.voidreclaimer.earth.PortalTravel.staysInOrbit(helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION), player), "a Titan is stuck on Earth");
        for (var key : java.util.List.of(com.voidreclaimer.body.BuiltinBodies.SHUTTLE, com.voidreclaimer.body.BuiltinBodies.MECH, com.voidreclaimer.body.BuiltinBodies.DRONE)) {
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(key));
            player.portalProcess = null;
            pane.entityInside(space, pos, player);
            helper.assertTrue(player.portalProcess != null, key.location().getPath() + " was held back");
        }
        player.portalProcess = null;
        TestPlayers.stopRecording(player);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A body flying at the portal is in its pane for a tick or two, not for as long as one walking in: one tick there is enough
     * (the playtest's eighth leg, 2026-11-23: a Mech at flying speed came out of the far side of the frame, still in deep space).
     * A batch of its own: the trip sets the level's one way back, which {@link #aPlayerTravelsToTheReturnGateAndBack} reads.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "portal_one_tick")
    public static void aBodyOneTickInThePaneStillTravels(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_500, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clear(space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "frame did not light");
            BlockPos pane = origin.east(WIDTH / 2).above(1);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pane.getX() + 0.5, pane.getY(), pane.getZ() + 0.5);
            Runnable cleanup = () -> {
                TestPlayers.remove(player);
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            };
            try {
                // One tick in the pane, then out of it for good, as a body at speed is. A player left standing in the pane would be
                // found there again by every tick of its own, so it is moved three blocks on, clear of the frame.
                standIn(player, pane);
                if (player.level().dimension() != RuinedEarth.DIMENSION) {
                    player.teleportTo(pane.getX() + 0.5, pane.getY(), pane.getZ() + 3.5);
                }
                until(helper, "trip after one tick in the pane", player, 20, () -> player.level().dimension() == RuinedEarth.DIMENSION, player::doTick, () -> {
                    cleanup.run();
                    assertTheReturnGateIsDown(helper, space);
                    helper.succeed();
                });
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    /**
     * A body that crosses the pane between two ticks still travels (portal-fast-cross, 2026-11-23): a Shuttle or a Ship with an
     * Afterburner reaches 60 blocks a second, three a tick, and the pane block alone finds a body only where a move ends. Here the
     * body is a block and a half short of the pane at one tick and two and a half past it at the next, never in it
     * ({@code earth/PortalSweep}). A batch of its own: the trip sets the level's one way back, which
     * {@link #aPlayerTravelsToTheReturnGateAndBack} reads. The return gate the trip builds on Earth is taken down when it ends.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "portal_swept")
    public static void aBodyThatCrossesThePaneBetweenTwoTicksStillTravels(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos origin = new BlockPos(13_700, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clear(space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "frame did not light");
            BlockPos pane = origin.east(WIDTH / 2).above(1);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pane.getX() + 0.5, pane.getY(), pane.getZ() - 1.5);
            Runnable cleanup = () -> {
                TestPlayers.remove(player);
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            };
            try {
                net.minecraft.world.phys.AABB cell = new net.minecraft.world.phys.AABB(pane);
                helper.assertFalse(player.getBoundingBox().intersects(cell), "the body starts in the pane: " + player.getBoundingBox());
                player.doTick();
                // Four blocks in one tick, as a client's move comes in: no teleport, and no stop in the pane on the way.
                player.setPos(pane.getX() + 0.5, pane.getY(), pane.getZ() + 2.5);
                helper.assertFalse(player.getBoundingBox().intersects(cell), "the body ends in the pane: " + player.getBoundingBox());
                until(helper, "trip after crossing the pane between two ticks", player, 20, () -> player.level().dimension() == RuinedEarth.DIMENSION, player::doTick, () -> {
                    cleanup.run();
                    assertTheReturnGateIsDown(helper, space);
                    helper.succeed();
                });
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPlayerTravelsToTheReturnGateAndBack(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos origin = new BlockPos(13_300, 64, 0);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clear(space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "frame did not light");
            BlockPos pane = origin.east(WIDTH / 2).above(1);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pane.getX() + 0.5, pane.getY(), pane.getZ() + 0.5);
            Runnable cleanup = () -> {
                TestPlayers.remove(player);
                clear(space, origin);
                space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, false);
                space.setChunkForced((origin.getX() + WIDTH) >> 4, origin.getZ() >> 4, false);
            };
            try {
                until(helper, "trip to Earth", player, 100, () -> player.level().dimension() == RuinedEarth.DIMENSION, () -> standIn(player, pane), () -> {
                    try {
                        PortalLinks.Gate gate = earth.getData(ModAttachments.PORTAL_LINKS).gate().orElseThrow();
                        helper.assertTrue(gate.width() >= PortalTravel.MIN_GATE_WIDTH && gate.height() >= PortalTravel.MIN_GATE_HEIGHT,
                                "return gate too small for the Ship: " + gate);
                        BlockPos gatePane = gate.rect().at(gate.width() / 2, 1);
                        helper.assertTrue(earth.getBlockState(gatePane).is(ModBlocks.ATMOSPHERIC_PORTAL.get()), "the return gate is not lit");
                        // A body comes out over the far side of the planet, above the debris belt, not at the gate.
                        helper.assertTrue(player.getY() >= com.voidreclaimer.Config.EARTH_BELT_FLOOR.get() && Math.abs(player.getX() - gate.rect().centerBottom().x) < 1
                                        && player.getZ() > com.voidreclaimer.earth.RuinedTerrain.HALF / 2,
                                "arrived in the wrong place: " + player.position());
                        helper.assertTrue(player.getAttributeValue(Attributes.GRAVITY) > 0, "no gravity on ruined Earth");
                        BlockPos back = gatePane;
                        // A real client acknowledges the dimension change; until then the server holds the player's ticking.
                        player.hasChangedDimension();
                        // The body came out on the far side of the planet, so nothing holds the gate's chunk any more.
                        earth.setChunkForced(back.getX() >> 4, back.getZ() >> 4, true);
                        // Standing in a portal during its cooldown keeps the cooldown going, so wait it out where we landed.
                        until(helper, "portal cooldown", player, 100, () -> player.getPortalCooldown() == 0, player::doTick, () -> {
                            player.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
                            until(helper, "trip back", player, 100, () -> player.level().dimension() == ModDimensions.DEEP_SPACE, () -> standIn(player, back), () -> {
                                try {
                                    earth.setChunkForced(back.getX() >> 4, back.getZ() >> 4, false);
                                    helper.assertTrue(player.position().distanceTo(Vec3.atBottomCenterOf(pane).add(0, -1, 0)) < 6,
                                            "came back far from the portal: " + player.position());
                                    helper.assertTrue(player.getAttributeValue(Attributes.GRAVITY) == 0.0, "gravity on in deep space");
                                    assertTheReturnGateIsDown(helper, space);
                                    helper.succeed();
                                } finally {
                                    cleanup.run();
                                }
                            });
                        });
                    } catch (RuntimeException e) {
                        cleanup.run();
                        throw e;
                    }
                });
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }
}
