package com.voidreclaimer.gametest.ships;

import com.simibubi.create.content.contraptions.chassis.StickerBlock;
import com.simibubi.create.content.contraptions.chassis.StickerBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.JumpDrivePeripheral;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.network.JumpListPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JoinedHulls;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.station.StationAssembly;
import dan200.computercraft.api.lua.LuaException;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.spring.SpringBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * What a jump asks before it goes ({@code ship/jump/JumpAsk}, 2026-12-22): twice before a station goes along, once before it breaks a joint
 * tied to the world; a computer has to say so itself. And that breaking each kind of joint frees the vessel and loses no item.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpAskGameTests {
    private static final String BATCH = "jump_ask";
    private static final int SPOOL = 20;
    private static final int WAY = 600;
    /** Ticks between two choices: longer than a double click. */
    private static final int LATER = 10;
    private static final BlockPos STATION = new BlockPos(1_786_000, 230, 0);
    private static final BlockPos FORCED = new BlockPos(1_787_000, 230, 0);
    private static final BlockPos KINDS = new BlockPos(1_788_000, 230, 0);
    private static final BlockPos LATE = new BlockPos(1_789_000, 230, 0);

    private JumpAskGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void afterAsking(ServerLevel level) {
        Config.JUMP_SPOOL_TICKS.set(Config.JUMP_SPOOL_TICKS.getDefault());
    }

    /**
     * A vessel roped to a station: a computer is refused unless it says {@code station}, its pilot is asked twice, a double click answers
     * nothing, the list says each question on the place's row and comes again, and the third choice takes both.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aStationGoesAlongOnlyWhenItsPilotSaysSoTwice(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = STATION.offset(0, 0, WAY);
        String name = "vr_test_" + STATION.getX();
        TestAreas.inEntityTickingArea(helper, space, STATION, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            HeldDecks.removeShipsNear(space, STATION, 40);
            HeldDecks.removeShipsNear(space, far, 40);
            JumpGoGameTests.clear(space, far, 24);
            StationAssembly.Result made = StationRigs.anchorStation(space.getServer(), space, STATION.east(14), name, 2,
                    (level, deck) -> level.setBlock(deck.above(), facing("rope_connector", Direction.UP), 3));
            helper.assertTrue(made == StationAssembly.Result.ASSEMBLED, "no station: " + made);
            HeldDecks.Deck deck = deck(space, STATION);
            ServerSubLevel station = Ships.shipAt(space, StationRigs.anchorOf(space, name).getBlockPos());
            helper.runAfterDelay(5, () -> {
                ServerSubLevel ship = deck.ship();
                UUID id = ship.getUniqueId();
                boolean roped = JumpChainGameTests.tie(space, ship, station);
                JumpDriveBlockEntity drive = JumpGoGameTests.driveOn(space, deck);
                JumpGoGameTests.charge(space, drive, Config.JUMP_BUFFER.get());
                Vec3 from = middle(ship);
                Vec3 stood = middle(station);
                ServerPlayer pilot = pilot(helper, space, deck, from.add(0, 0, WAY));
                JumpRefusal server = Jumps.start(space, ship, space.dimension(), from.add(0, 0, WAY), "Far", null);
                String computer = computer(space, drive, pilot, Map.of("force", true));
                String says = computer(space, drive, pilot, Map.of("station", true));
                Jumps.cancel(space.getServer(), id);
                // The drive rests a little after a cancel: the row is read once it is ready.
                helper.runAfterDelay(SPOOL + 2, () -> {
                    String before = row(pilot);
                    var sent = TestPlayers.record(pilot, JumpListPayload.TYPE);
                    JumpList.choose(pilot, "Far", false);
                    String first = row(pilot);
                    JumpList.choose(pilot, "Far", false);
                    String twice = row(pilot);
                    boolean waits = Jumps.spooling(id) == null;
                    helper.runAfterDelay(LATER, () -> {
                        JumpList.choose(pilot, "Far", false);
                        String second = row(pilot);
                        boolean stillWaits = Jumps.spooling(id) == null;
                        helper.runAfterDelay(LATER, () -> {
                            JumpList.choose(pilot, "Far", false);
                            boolean spools = Jumps.spooling(id) != null;
                            int lists = sent.count(JumpListPayload.class);
                            JumpGoGameTests.waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                                double went = middle(ship).z - from.z;
                                double stationWent = middle(station).z - stood.z;
                                List<UUID> hulls = TestEventListeners.JUMP_HULLS.get(id);
                                UUID stationId = station.getUniqueId();
                                JumpGoGameTests.tidy(space, deck, pilot);
                                remove(space, station);
                                String seen = "rows " + before + ", " + first + ", " + twice + ", " + second + ", the vessel went " + went + ", the station " + stationWent;
                                VoidReclaimer.LOGGER.info("JUMPASK station: {}", seen);
                                helper.assertTrue(roped, "no rope to the station");
                                helper.assertTrue(server == JumpRefusal.STATION && computer.equals("station"), "with nobody saying it may, a station would go: " + server + ", " + computer);
                                helper.assertTrue(says.equals("true"), "a computer that says station is refused: " + says);
                                helper.assertTrue(before.equals("ask_station") && first.equals("ask_station_again"), "the first question: " + seen);
                                helper.assertTrue(waits && twice.equals("ask_station_again"), "a double click answered: spools " + !waits + ", " + seen);
                                helper.assertTrue(stillWaits && second.equals("ask_station_sure_again"), "the second question: spools " + !stillWaits + ", " + seen);
                                helper.assertTrue(lists == 3, "the list was sent " + lists + " times, not after each question");
                                helper.assertTrue(spools, "the third choice did not start the jump: " + seen);
                                helper.assertTrue(Math.abs(went - WAY) < 5 && Math.abs(stationWent - WAY) < 5, "they did not both arrive: " + seen);
                                helper.assertTrue(hulls != null && hulls.contains(stationId), "the event lists " + hulls);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        }));
    }

    /**
     * A vessel roped to a block of the world: the first choice is refused, a second soon after spools, the rope stays until the jump itself
     * (so a cancel leaves it whole), and then the vessel is free and arrives. A computer needs {@code force}.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aSecondChoiceBreaksTheRopeAndJumps(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = FORCED.offset(0, 0, WAY);
        TestAreas.inEntityTickingArea(helper, space, FORCED, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            HeldDecks.removeShipsNear(space, FORCED, 40);
            HeldDecks.removeShipsNear(space, far, 40);
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck deck = deck(space, FORCED);
            BlockPos post = FORCED.above(8);
            space.setBlock(post.below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            space.setBlock(post, facing("rope_connector", Direction.UP), 3);
            helper.runAfterDelay(5, () -> {
                ServerSubLevel ship = deck.ship();
                UUID id = ship.getUniqueId();
                RopeStrandHolderBlockEntity aboard = find(space, ship, RopeStrandHolderBlockEntity.class);
                boolean roped = aboard.getBehavior().createRope(((RopeStrandHolderBlockEntity) space.getBlockEntity(post)).getBehavior(), false);
                JumpDriveBlockEntity drive = JumpGoGameTests.driveOn(space, deck);
                JumpGoGameTests.charge(space, drive, Config.JUMP_BUFFER.get());
                Vec3 from = middle(ship);
                ServerPlayer pilot = pilot(helper, space, deck, from.add(0, 0, WAY));
                String computer = computer(space, drive, pilot, Map.of("station", true));
                String forced = computer(space, drive, pilot, Map.of("force", true));
                Jumps.cancel(space.getServer(), id);
                boolean whole = JoinedHulls.of(space, ship).tied();
                // The drive rests a little after a cancel: the row is read once it is ready.
                helper.runAfterDelay(SPOOL + 2, () -> {
                    String before = row(pilot);
                    JumpRefusal first = Jumps.startFor(pilot, "Far");
                    String after = row(pilot);
                    helper.runAfterDelay(LATER, () -> {
                        JumpRefusal second = Jumps.startFor(pilot, "Far");
                        boolean spools = Jumps.spooling(id) != null;
                        boolean stillTied = JoinedHulls.of(space, ship).tied();
                        JumpGoGameTests.waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                            boolean free = !JoinedHulls.of(space, ship).tied();
                            boolean postFree = !((RopeStrandHolderBlockEntity) space.getBlockEntity(post)).getBehavior().isAttached();
                            double went = middle(ship).z - from.z;
                            JumpGoGameTests.tidy(space, deck, pilot);
                            space.removeBlock(post, false);
                            space.removeBlock(post.below(), false);
                            String seen = "rows " + before + ", " + after + ", answers " + first + ", " + second + ", went " + went;
                            helper.assertTrue(roped && whole, "roped " + roped + ", and after a computer's cancelled jump still tied " + whole);
                            helper.assertTrue(computer.equals("tied") && forced.equals("true"), "a computer that did not say force read " + computer + ", one that did " + forced);
                            helper.assertTrue(first == JumpRefusal.TIED && before.equals("ask_tied") && after.equals("ask_tied_again"), "the first choice: " + seen);
                            helper.assertTrue(second == null && spools, "the second choice did not start the jump: " + seen);
                            helper.assertTrue(stillTied, "the rope was cut before the jump");
                            helper.assertTrue(free && postFree, "the rope still holds: the vessel free " + free + ", the post " + postFree);
                            helper.assertTrue(Math.abs(went - WAY) < 5, "the vessel did not arrive: " + seen);
                            helper.succeed();
                        });
                    });
                });
            });
        }));
    }

    /**
     * Each kind of joint tied to the world lets go when it is broken, and its item is there: a spring, a docking connector (which stays), a
     * sticker of the world's, one aboard, and a swivel bearing of the world's turning the vessel. One tied to a hull that is not loaded can't
     * be broken, and no say-so jumps it.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void everyJointTiedToTheWorldLetsGoAndLosesNoItem(GameTestHelper helper) {
        ServerLevel space = JumpGoGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, KINDS, 3, () -> {
            HeldDecks.removeShipsNear(space, KINDS, 40);
            JumpGoGameTests.clear(space, KINDS, 12);
            space.getEntitiesOfClass(ItemEntity.class, new AABB(KINDS).inflate(40)).forEach(ItemEntity::discard);
            BlockPos post = KINDS.above(8);
            BlockPos fixedSpring = post.east();
            BlockPos fixedConnector = post.west();
            BlockPos pad = KINDS.above().west(4);
            BlockPos block = KINDS.above().east(4);
            HeldDecks.Deck deck = HeldDecks.build(space, KINDS, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top.offset(2, 0, 2), facing("spring", Direction.UP), 3);
                level.setBlock(top.offset(-2, 0, 2), facing("docking_connector", Direction.UP), 3);
                level.setBlock(top.offset(-2, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(-3, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(2, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(3, 0, 0), sticker(Direction.EAST), 3);
            });
            space.setBlock(post, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            space.setBlock(fixedSpring, facing("spring", Direction.EAST), 3);
            space.setBlock(fixedConnector, facing("docking_connector", Direction.WEST), 3);
            ServerSubLevel ship = deck.ship();
            SpringBlockEntity spring = find(space, ship, SpringBlockEntity.class);
            JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
            spring.setPartnerPos(spring.getBlockPos().above(200), UUID.randomUUID()); // on a hull that is not loaded
            JoinedHulls lost = JoinedHulls.of(space, ship);
            String named = Jumps.refused(space, ship, JumpRefusal.TIED).toString();
            String plain = Jumps.refused(space, ship, JumpRefusal.NO_DRIVE).toString();
            JumpRefusal forced = Jumps.start(space, ship, space.dimension(), middle(ship).add(0, 0, WAY), "Far", null, new Jumps.Say(true, true));
            Jumps.cancel(space.getServer(), ship.getUniqueId());
            SpringBlockEntity fixed = (SpringBlockEntity) space.getBlockEntity(fixedSpring);
            spring.setPartnerPos(fixedSpring, null);
            fixed.setPartnerPos(spring.getBlockPos(), ship.getUniqueId());
            fixed.setController(true);
            String[] springs = {lets(space, ship)};
            DockingConnectorBlockEntity connector = find(space, ship, DockingConnectorBlockEntity.class);
            DockingConnectorBlockEntity other = (DockingConnectorBlockEntity) space.getBlockEntity(fixedConnector);
            connector.otherConnectorPosition = fixedConnector;
            other.otherConnectorPosition = connector.getBlockPos();
            other.otherConnectorSubLevelId = ship.getUniqueId();
            String docked = lets(space, ship);
            boolean connectorsStay = !connector.isRemoved() && !other.isRemoved() && !connector.hasOtherConnector() && !other.hasOtherConnector();
            space.setBlock(pad, sticker(Direction.EAST), 3);
            StickerBlockEntity theirs = (StickerBlockEntity) space.getBlockEntity(pad);
            JumpGoGameTests.waitUntil(helper, 60, () -> holds(theirs), () -> {
                String worlds = lets(space, ship);
                boolean gone = space.getBlockState(pad).isAir();
                Vec3 at = middle(ship);
                RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, 4), new Vector3d());
                helper.runAfterDelay(20, () -> {
                    double drifted = middle(ship).distanceTo(at);
                    RigidBodyHandle.of(ship).addLinearAndAngularVelocity(RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).negate(), new Vector3d());
                    BlockPos beside = BlockPos.containing(Ships.worldCentre(space, find(space, ship, StickerBlockEntity.class).getBlockPos())).east();
                    space.setBlock(beside, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    StickerBlockEntity ours = find(space, ship, StickerBlockEntity.class);
                    JumpGoGameTests.waitUntil(helper, 60, () -> holds(ours), () -> {
                        String aboard = lets(space, ship);
                        deck.remove(space);
                        space.setBlock(KINDS, facing("swivel_bearing", Direction.UP), 3);
                        space.setBlock(KINDS.above(), ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3);
                        SwivelBearingBlockEntity bearing = (SwivelBearingBlockEntity) space.getBlockEntity(KINDS);
                        bearing.assemble();
                        ServerSubLevel turned = bearing.getSubLevelID() == null ? null
                                : (ServerSubLevel) SubLevelContainer.getContainer(space).getSubLevel(bearing.getSubLevelID());
                        String turning = turned == null ? "no hull" : lets(space, turned);
                        boolean bearingGone = space.getBlockState(KINDS).isAir();
                        helper.runAfterDelay(5, () -> {
                            boolean driveStays = turned != null && !turned.isRemoved();
                            int springItems = dropped(space, "simulated:spring");
                            int stickers = dropped(space, "create:sticker");
                            int bearings = dropped(space, "simulated:swivel_bearing");
                            if (driveStays) {
                                remove(space, turned);
                            }
                            for (BlockPos pos : List.of(post, fixedConnector, beside, pad, block)) {
                                space.removeBlock(pos, false);
                            }
                            space.getEntitiesOfClass(ItemEntity.class, new AABB(KINDS).inflate(40)).forEach(ItemEntity::discard);
                            String seen = "spring " + springs[0] + ", docked " + docked + ", the world's sticker " + worlds + ", ours " + aboard + ", bearing " + turning
                                    + "; dropped " + springItems + " spring, " + stickers + " stickers, " + bearings + " bearing; drifted " + drifted;
                            VoidReclaimer.LOGGER.info("JUMPASK joints: {}", seen);
                            helper.assertTrue(lost.tied() && !lost.breakable() && forced == JumpRefusal.TIED, "a joint to a hull not loaded was broken: " + forced);
                            helper.assertTrue(named.contains("jump.tied_by") && named.contains("block.simulated.spring") && plain.contains("jump.no_drive"),
                                    "the refusal does not name the joint: " + named + "; " + plain);
                            for (String joint : List.of(springs[0], docked, worlds, aboard, turning)) {
                                helper.assertTrue(joint.equals("let go"), "a joint did not let go: " + seen);
                            }
                            helper.assertTrue(connectorsStay, "a docking connector was broken, or one end still holds: " + seen);
                            helper.assertTrue(gone && bearingGone && driveStays, "the sticker gone " + gone + ", the bearing gone " + bearingGone + ", what it turned still there " + driveStays);
                            helper.assertTrue(drifted > 1.0, "the vessel is still held by a sticker that is gone: " + seen);
                            helper.assertTrue(springItems == 1 && stickers == 2 && bearings == 1, "an item was lost or doubled: " + seen);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** A station joined to a vessel while it spools stops the spool: nobody was asked about it. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aStationJoinedWhileItSpoolsStopsTheJump(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        String name = "vr_test_" + LATE.getX();
        TestAreas.inEntityTickingArea(helper, space, LATE, 3, () -> {
            HeldDecks.removeShipsNear(space, LATE, 40);
            StationAssembly.Result made = StationRigs.anchorStation(space.getServer(), space, LATE.east(14), name, 2,
                    (level, deck) -> level.setBlock(deck.above(), facing("rope_connector", Direction.UP), 3));
            helper.assertTrue(made == StationAssembly.Result.ASSEMBLED, "no station: " + made);
            HeldDecks.Deck deck = deck(space, LATE);
            ServerSubLevel station = Ships.shipAt(space, StationRigs.anchorOf(space, name).getBlockPos());
            helper.runAfterDelay(5, () -> {
                ServerSubLevel ship = deck.ship();
                UUID id = ship.getUniqueId();
                TestEventListeners.JUMPS_STOPPED.remove(id);
                JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
                Vec3 from = middle(ship);
                JumpRefusal alone = Jumps.start(space, ship, space.dimension(), from.add(0, 0, WAY), "Far", null);
                boolean roped = JumpChainGameTests.tie(space, ship, station);
                JumpGoGameTests.waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                    double went = middle(ship).z - from.z;
                    List<String> stopped = TestEventListeners.JUMPS_STOPPED.getOrDefault(id, List.of());
                    deck.remove(space);
                    remove(space, station);
                    helper.assertTrue(alone == null && roped, "alone the vessel was refused " + alone + ", roped " + roped);
                    helper.assertTrue(stopped.equals(List.of("station")) && Math.abs(went) < 5, "stopped " + stopped + ", went " + went);
                    helper.succeed();
                });
            });
        });
    }

    /** Breaks what ties {@code ship} and says whether it let go. */
    private static String lets(ServerLevel space, ServerSubLevel ship) {
        JoinedHulls chain = JoinedHulls.of(space, ship);
        if (!chain.tied() || !chain.breakable()) {
            return "tied " + chain.tied() + ", breakable " + chain.breakable() + " at " + chain.ties();
        }
        chain.breakTies(space);
        JoinedHulls after = JoinedHulls.of(space, ship);
        return after.tied() ? "still tied at " + after.ties() : "let go";
    }

    /** The reason on the row of the pilot's one place, as the list sends it. */
    private static String row(ServerPlayer pilot) {
        return JumpList.payloadFor(pilot, null).rows().get(0).reason();
    }

    /** What {@code jump("Far", options)} answers a computer at {@code drive}: "true", or why not. */
    private static String computer(ServerLevel space, JumpDriveBlockEntity drive, ServerPlayer owner, Map<?, ?> options) {
        BlockPos at = drive.getBlockPos();
        if (drive.owner().isEmpty()) {
            space.getBlockState(at).useWithoutItem(space, owner, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        }
        try {
            Object[] can = new JumpDrivePeripheral().canJump(drive, "Far", Optional.of(options)).getResult();
            Object[] does = new JumpDrivePeripheral().jump(drive, "Far", Optional.of(options)).getResult();
            String said = Boolean.TRUE.equals(does[0]) ? "true" : (String) does[1];
            return can[0].equals(does[0]) ? said : said + ", but canJump said " + can[0];
        } catch (LuaException e) {
            return "error " + e.getMessage();
        }
    }

    /** A player seated at the deck's Helm who knows one place, "Far". */
    private static ServerPlayer pilot(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, Vec3 far) {
        ServerPlayer pilot = JumpGoGameTests.seatedAt(helper, space, deck);
        pilot.setData(ModAttachments.JUMP_PLACES, new JumpPlaces(List.of(), List.of(Waypoint.mark("Far", space.dimension(), far)), List.of()));
        return pilot;
    }

    private static HeldDecks.Deck deck(ServerLevel space, BlockPos at) {
        return HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {
            JumpGoGameTests.helmAndDrive(level, top);
            JumpChainGameTests.connector(level, top);
        });
    }

    private static int dropped(ServerLevel space, String item) {
        return space.getEntitiesOfClass(ItemEntity.class, new AABB(KINDS).inflate(40)).stream().map(ItemEntity::getItem)
                .filter(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item)).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
    }

    private static boolean holds(StickerBlockEntity sticker) {
        return !sticker.isRemoved() && sticker.saveCustomOnly(sticker.getLevel().registryAccess()).contains("SableConstraint");
    }

    private static BlockState sticker(Direction way) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "sticker")).defaultBlockState()
                .setValue(StickerBlock.FACING, way).setValue(StickerBlock.EXTENDED, true);
    }

    private static BlockState facing(String simulated, Direction way) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", simulated)).defaultBlockState()
                .setValue(BlockStateProperties.FACING, way);
    }

    private static <T> T find(ServerLevel space, ServerSubLevel ship, Class<T> kind) {
        for (BlockEntity entity : Ships.entitiesOf(space, ship)) {
            if (kind.isInstance(entity)) {
                return kind.cast(entity);
            }
        }
        throw new AssertionError("no " + kind.getSimpleName() + " aboard " + ship.getName());
    }

    private static Vec3 middle(ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    private static void remove(ServerLevel space, ServerSubLevel ship) {
        if (!ship.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }
}
