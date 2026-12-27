package com.voidreclaimer.gametest.ships;

import com.simibubi.create.content.contraptions.chassis.StickerBlock;
import com.simibubi.create.content.contraptions.chassis.StickerBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.TowedRocks;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JoinedHulls;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpMath;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.docking_connector.DockingConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.spring.SpringBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * A jump of a vessel with another hull joined to it by one of Simulated's blocks or a Create sticker (the owner's yes on {@code n1221j-q-jump-joined-hulls},
 * 2026-12-22): the whole chain arrives, each hull where it was to the others and moving as it was, the joint whole; the landing has room for
 * all of it; and what refuses a jump aboard the vessel refuses it aboard any hull of the chain.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpChainGameTests {
    private static final String BATCH = "jump_chain";
    private static final int SPOOL = 20;
    /** How far each jump here goes, blocks along z. */
    private static final int WAY = 600;
    private static final BlockPos SWIVEL = new BlockPos(1_683_000, 230, 0);
    private static final BlockPos ROPE = new BlockPos(1_684_000, 230, 0);
    private static final BlockPos SPRING = new BlockPos(1_685_000, 230, 0);
    private static final BlockPos DOCK = new BlockPos(1_686_000, 230, 0);
    private static final BlockPos ROOM = new BlockPos(1_687_000, 230, 0);
    private static final BlockPos TIED = new BlockPos(1_688_000, 230, 0);
    private static final BlockPos STICKER = new BlockPos(1_733_000, 230, 0);
    private static final BlockPos STUCK_TO = new BlockPos(1_734_000, 230, 0);
    private static final BlockPos STUCK_FAST = new BlockPos(1_735_000, 230, 0);
    private static final double FAST = 60.0;
    /** The spool of the fast pair's jump: a rope draws its decks together at up to 0.6 blocks a tick, and by the end of {@link #SPOOL} they could be too near to judge. */
    private static final int SPOOL_FAST = 8;
    /** Middle to middle, how far apart two five-wide decks are surely not touching. */
    private static final double CLEAR = 6.0;
    private static final BlockPos SPEEDY = new BlockPos(1_700_000, 230, 0);
    private static final BlockPos LATE = new BlockPos(1_713_000, 230, 0);
    private static final BlockPos CAUGHT = new BlockPos(1_714_000, 230, 0);
    private static final BlockPos HELD = new BlockPos(1_692_000, 230, 0);

    private static final BlockPos PRICE = new BlockPos(1_785_000, 230, 0);

    private JumpChainGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void afterJumps(ServerLevel level) {
        Config.JUMP_SPOOL_TICKS.set(Config.JUMP_SPOOL_TICKS.getDefault());
        Config.JUMP_FAR_CHUNKS.set(Config.JUMP_FAR_CHUNKS.getDefault());
        Config.JUMP_CLEAR_MARGIN.set(Config.JUMP_CLEAR_MARGIN.getDefault());
    }

    /** What a swivel bearing turns goes with the jump. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesWhatASwivelBearingTurns(GameTestHelper helper) {
        jumpsWhole(helper, SWIVEL, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, SWIVEL, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top, facing("swivel_bearing", Direction.UP), 3);
                level.setBlock(top.above(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            });
            find(space, deck.ship(), SwivelBearingBlockEntity.class).assemble();
            return deck;
        }, () -> true);
    }

    /** Two vessels on a rope jump as one, and so does what floats loose inside the second one's hull. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesAHullOnARope(GameTestHelper helper) {
        jumpsWhole(helper, ROPE, space -> roped(helper, space, ROPE), () -> true);
    }

    /** Two vessels with a spring between them jump as one. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesAHullOnASpring(GameTestHelper helper) {
        jumpsWhole(helper, SPRING, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, SPRING, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top.offset(1, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(2, 0, 0), facing("spring", Direction.EAST), 3);
            });
            HeldDecks.Deck other = HeldDecks.build(space, SPRING.east(8), 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.offset(-1, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.offset(-2, 0, 0), facing("spring", Direction.WEST), 3);
            });
            SpringBlockEntity one = find(space, deck.ship(), SpringBlockEntity.class);
            SpringBlockEntity two = find(space, other.ship(), SpringBlockEntity.class);
            one.setPartnerPos(two.getBlockPos(), other.ship().getUniqueId());
            two.setPartnerPos(one.getBlockPos(), deck.ship().getUniqueId());
            one.setController(true);
            one.setDesiredLength(4.0);
            two.setDesiredLength(4.0);
            return deck;
        }, () -> true);
    }

    /** Two vessels locked by their docking connectors jump as one, still locked. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH)
    public static void aJumpTakesAHullOnADockingConnector(GameTestHelper helper) {
        DockingConnectorBlockEntity[] connector = new DockingConnectorBlockEntity[1];
        jumpsWhole(helper, DOCK, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, DOCK, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top.offset(2, 0, 0), facing("docking_connector", Direction.EAST), 3);
                level.setBlock(top.offset(1, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            });
            HeldDecks.build(space, DOCK.east(7), 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.offset(-2, 0, 0), facing("docking_connector", Direction.WEST), 3);
                level.setBlock(top.offset(-1, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            });
            connector[0] = find(space, deck.ship(), DockingConnectorBlockEntity.class);
            return deck;
        }, () -> connector[0].isLocked());
    }

    /** A hull held by a Create sticker aboard the vessel goes with the jump, still held. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesAHullItsStickerHolds(GameTestHelper helper) {
        StickerBlockEntity[] sticker = new StickerBlockEntity[1];
        jumpsWhole(helper, STICKER, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, STICKER, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                stickerArm(level, top, 1);
            });
            HeldDecks.build(space, STICKER.east(7), 2, new Quaterniond(), (level, top) -> arm(level, top, -1));
            sticker[0] = find(space, deck.ship(), StickerBlockEntity.class);
            return deck;
        }, () -> holds(sticker[0]));
    }

    /** So does a hull that holds the vessel by a sticker of its own. */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aJumpTakesAHullStuckToTheVessel(GameTestHelper helper) {
        StickerBlockEntity[] sticker = new StickerBlockEntity[1];
        jumpsWhole(helper, STUCK_TO, space -> {
            HeldDecks.Deck deck = HeldDecks.build(space, STUCK_TO, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                arm(level, top, 1);
            });
            HeldDecks.Deck other = HeldDecks.build(space, STUCK_TO.east(7), 2, new Quaterniond(), (level, top) -> stickerArm(level, top, -1));
            sticker[0] = find(space, other.ship(), StickerBlockEntity.class);
            return deck;
        }, () -> holds(sticker[0]));
    }

    /**
     * A sticker that holds a block of the world, or one of the world's that holds the vessel, refuses a jump for as long as it holds; and a
     * hull stuck to the vessel brings what is roped to it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aStickerOnTheWorldRefusesAJump(GameTestHelper helper) {
        ServerLevel space = JumpGoGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, STUCK_FAST, 3, () -> {
            HeldDecks.removeShipsNear(space, STUCK_FAST, 40);
            HeldDecks.Deck deck = HeldDecks.build(space, STUCK_FAST, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                stickerArm(level, top, 1);
                arm(level, top, -1);
            });
            ServerSubLevel ship = deck.ship();
            BlockPos post = STUCK_FAST.above().east(4);
            BlockPos pad = STUCK_FAST.above().west(4);
            space.setBlock(post, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            space.setBlock(pad, Blocks.AIR.defaultBlockState(), 3);
            JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
            StickerBlockEntity aboard = find(space, ship, StickerBlockEntity.class);
            JumpGoGameTests.waitUntil(helper, 60, () -> holds(aboard), () -> {
                BlockPos ours = JoinedHulls.of(space, ship).tiedAt();
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), middle(ship).add(0, 0, WAY), "Far", null);
                Jumps.cancel(space.getServer(), ship.getUniqueId());
                space.removeBlock(post, false);
                JumpGoGameTests.waitUntil(helper, 60, () -> !holds(aboard), () -> {
                    boolean free = !tied(space, ship);
                    space.setBlock(pad, sticker(Direction.EAST), 3);
                    StickerBlockEntity fixed = (StickerBlockEntity) space.getBlockEntity(pad);
                    JumpGoGameTests.waitUntil(helper, 60, () -> holds(fixed), () -> {
                        BlockPos theirs = JoinedHulls.of(space, ship).tiedAt();
                        space.removeBlock(pad, false);
                        HeldDecks.Deck stuck = HeldDecks.build(space, STUCK_FAST.east(7), 2, new Quaterniond(), (level, top) -> {
                            arm(level, top, -1);
                            connector(level, top);
                        });
                        HeldDecks.Deck third = HeldDecks.build(space, STUCK_FAST.east(21), 2, new Quaterniond(), JumpChainGameTests::connector);
                        boolean roped = tie(space, stuck.ship(), third.ship());
                        JumpGoGameTests.waitUntil(helper, 60, () -> holds(aboard), () -> {
                            JoinedHulls chain = JoinedHulls.of(space, ship);
                            JoinedHulls fromTheEnd = JoinedHulls.of(space, third.ship());
                            BlockPos held = find(space, ship, StickerBlockEntity.class).getBlockPos();
                            remove(space, List.of(ship, stuck.ship(), third.ship()));
                            helper.assertTrue(held.equals(ours) && refused == JumpRefusal.TIED, "a sticker aboard that holds a block of the world: tied at " + ours
                                    + ", the sticker at " + held + ", the jump refused " + refused);
                            helper.assertTrue(free, "a vessel whose sticker holds nothing still reads tied");
                            helper.assertTrue(theirs != null, "a sticker of the world that holds the vessel did not tie it");
                            helper.assertTrue(roped && chain.hulls().size() == 3 && chain.ropes().size() == 1 && !chain.tied(), "the vessel, the hull stuck to it and the one roped to that: roped "
                                    + roped + ", " + chain.hulls().size() + " hulls, " + chain.ropes().size() + " ropes, tied " + chain.tiedAt());
                            helper.assertTrue(fromTheEnd.hulls().size() == 3 && !fromTheEnd.tied(), "asked of the far end the chain holds " + fromTheEnd.hulls().size() + " hulls, tied " + fromTheEnd.tiedAt());
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** An arm of iron on a deck's top, out past its edge along x to 3 blocks from its middle, for a sticker to meet. */
    private static void arm(ServerLevel level, BlockPos top, int way) {
        level.setBlock(top.offset(2 * way, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        level.setBlock(top.offset(3 * way, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
    }

    /** The same arm with a sticker put out at its end. */
    private static void stickerArm(ServerLevel level, BlockPos top, int way) {
        arm(level, top, way);
        level.setBlock(top.offset(3 * way, 0, 0), sticker(way > 0 ? Direction.EAST : Direction.WEST), 3);
    }

    private static BlockState sticker(Direction way) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "sticker")).defaultBlockState()
                .setValue(StickerBlock.FACING, way).setValue(StickerBlock.EXTENDED, true);
    }

    /** Whether {@code sticker} holds something by Sable's joint, as it saves it. */
    private static boolean holds(StickerBlockEntity sticker) {
        return !sticker.isRemoved() && sticker.saveCustomOnly(sticker.getLevel().registryAccess()).contains("SableConstraint");
    }

    /**
     * The room at the far end is looked for round the whole chain: a block where only the second hull would arrive sends both elsewhere,
     * still the same way apart.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aChainLandsWhereThereIsRoomForAllOfIt(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = ROOM.offset(0, 0, WAY);
        TestAreas.inEntityTickingArea(helper, space, ROOM, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck deck = roped(helper, space, ROOM);
            helper.runAfterDelay(10, () -> {
                ServerSubLevel ship = deck.ship();
                List<ServerSubLevel> hulls = hulls(ship);
                helper.assertTrue(hulls.size() == 2, "the test needs two joined hulls, but the chain holds " + hulls.size());
                ServerSubLevel other = hulls.get(0) == ship ? hulls.get(1) : hulls.get(0);
                UUID id = ship.getUniqueId();
                JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
                Vec3 target = middle(ship).add(0, 0, WAY);
                Vec3 apart = middle(other).subtract(middle(ship));
                // Past the rope's own reach with its margin, so only the second hull's box and margin meet it.
                BlockPos rock = BlockPos.containing(target.add(apart).add(9.5, 0, 0));
                space.setBlock(rock, Blocks.STONE.defaultBlockState(), 3);
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), target, "Rock", null);
                helper.assertTrue(refused == null, "the jump did not spool: " + refused);
                JumpGoGameTests.waitUntil(helper, 300, () -> Jumps.spooling(id) == null, () -> {
                    Vec3 went = middle(ship).subtract(target);
                    Vec3 apartNow = middle(other).subtract(middle(ship));
                    var box = other.boundingBox();
                    double margin = Config.JUMP_CLEAR_MARGIN.get() - 0.25;
                    boolean onRock = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(margin).contains(Vec3.atCenterOf(rock));
                    String seen = "the vessel landed " + went + " off the target, the joined hull " + apartNow + " from it, was " + apart;
                    VoidReclaimer.LOGGER.info("JUMPCHAIN room: {}", seen);
                    space.removeBlock(rock, false);
                    remove(space, hulls);
                    helper.assertTrue(went.length() >= 8.0 && went.length() <= Config.JUMP_CLEAR_REACH.get() + 1.0, "the vessel did not land beside the blocked room: " + seen);
                    helper.assertTrue(!onRock, "the joined hull landed on the block or within the margin of it: " + seen);
                    helper.assertTrue(apartNow.distanceTo(apart) < 0.5, "the hulls did not land as they were to each other: " + seen);
                    helper.succeed();
                });
            });
        }));
    }

    /**
     * A joint that ends on a block of the world can't go with a jump, so it refuses one, for as long as it holds: a rope to a connector
     * there, a spring there, and a swivel bearing there turning the vessel. The vessel stays where it is.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aJointTiedToTheWorldRefusesAJump(GameTestHelper helper) {
        ServerLevel space = JumpGoGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, TIED, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, TIED, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top, facing("rope_connector", Direction.UP), 3);
                level.setBlock(top.offset(2, 0, 0), facing("spring", Direction.UP), 3);
                level.setBlock(top.offset(2, 0, 2), facing("docking_connector", Direction.UP), 3);
            });
            ServerSubLevel ship = deck.ship();
            BlockPos post = TIED.above(8);
            space.setBlock(post.below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            space.setBlock(post, facing("rope_connector", Direction.UP), 3);
            space.setBlock(post.below().east(), facing("spring", Direction.EAST), 3);
            SpringBlockEntity spring = find(space, ship, SpringBlockEntity.class);
            SpringBlockEntity fixed = (SpringBlockEntity) space.getBlockEntity(post.below().east());
            spring.setPartnerPos(fixed.getBlockPos(), null);
            fixed.setPartnerPos(spring.getBlockPos(), ship.getUniqueId());
            fixed.setController(true);
            helper.runAfterDelay(3, () -> {
                boolean sprung = tied(space, ship);
                spring.setPartnerPos(spring.getBlockPos().above(200), UUID.randomUUID()); // a hull that is not loaded
                boolean unloaded = tied(space, ship);
                spring.setPartnerPos(spring.getBlockPos(), ship.getUniqueId()); // its own end: tied to nothing outside
                boolean loose = !tied(space, ship);
                DockingConnectorBlockEntity connector = find(space, ship, DockingConnectorBlockEntity.class);
                connector.otherConnectorPosition = post;
                boolean docked = tied(space, ship);
                connector.otherConnectorPosition = null;
                RopeStrandHolderBlockEntity aboard = find(space, ship, RopeStrandHolderBlockEntity.class);
                boolean roped = aboard.getBehavior().createRope(((RopeStrandHolderBlockEntity) space.getBlockEntity(post)).getBehavior(), false);
                JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), middle(ship).add(0, 0, WAY), "Far", null);
                boolean ropeTies = tied(space, ship);
                Vec3 stood = middle(ship);
                List<String> debug = TestCommands.run(space.getServer().createCommandSourceStack().withLevel(space).withPosition(stood).withPermission(2),
                        "void_reclaimer debug shipjump by 0 0 40");
                boolean stays = middle(ship).distanceTo(stood) < 0.01;
                aboard.getBehavior().destroyRope(null, Vec3.atCenterOf(post), false);
                boolean cut = !tied(space, ship);
                Jumps.cancel(space.getServer(), ship.getUniqueId());
                deck.remove(space);
                space.removeBlock(post.below().east(), false);
                space.removeBlock(post, false);
                space.removeBlock(post.below(), false);

                space.setBlock(TIED, facing("swivel_bearing", Direction.UP), 3);
                space.setBlock(TIED.above(), ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3);
                SwivelBearingBlockEntity bearing = (SwivelBearingBlockEntity) space.getBlockEntity(TIED);
                bearing.assemble();
                ServerSubLevel turned = bearing.getSubLevelID() == null ? null
                        : (ServerSubLevel) SubLevelContainer.getContainer(space).getSubLevel(bearing.getSubLevelID());
                boolean turns = turned != null;
                boolean bearingTies = turns && tied(space, turned);
                if (turns) {
                    remove(space, List.of(turned));
                }
                space.removeBlock(TIED, false);
                helper.assertTrue(sprung, "a spring to the world did not tie the vessel");
                helper.assertTrue(unloaded, "a spring to a hull that is not loaded did not tie the vessel");
                helper.assertTrue(docked, "a docking connector held by one in the world did not tie the vessel");
                helper.assertTrue(stays && debug.size() == 1 && debug.get(0).contains("not jumped: the ") && debug.get(0).contains("aboard Vessel Held deck"),
                        "debug shipjump moved a tied vessel " + !stays + ", or did not name the joint: " + debug);
                helper.assertTrue(loose, "a vessel whose joints all end aboard it reads tied");
                helper.assertTrue(roped && ropeTies && refused == JumpRefusal.TIED, "a rope to the world, tied " + roped + ", read " + ropeTies + ", refused " + refused);
                helper.assertTrue(cut, "a vessel whose rope is gone still reads tied");
                helper.assertTrue(turns && bearingTies, "a swivel bearing in the world, turning a hull " + turns + ", did not tie it");
                helper.succeed();
            });
        });
    }

    /**
     * What refuses a vessel its jump refuses it for any hull joined to it: one held by a Docking Clamp, one spooling for a jump of its own,
     * and one inside a black hole's pull. The far end is held as far as the chain reaches.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void whatHoldsAJoinedHullHoldsTheWholeChain(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, HELD, 3, () -> {
            HeldDecks.Deck deck = roped(helper, space, HELD);
            helper.runAfterDelay(5, () -> {
                ServerSubLevel ship = deck.ship();
                List<ServerSubLevel> hulls = hulls(ship);
                helper.assertTrue(hulls.size() == 2, "the test needs two joined hulls, but the chain holds " + hulls.size());
                ServerSubLevel other = hulls.get(0) == ship ? hulls.get(1) : hulls.get(0);
                JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
                Vec3 target = middle(ship).add(0, 0, WAY);
                TowedRocks.keep(other.getUniqueId(), HELD);
                JumpRefusal held = Jumps.start(space, ship, space.dimension(), target, "Far", null);
                TowedRocks.unkeep(other.getUniqueId(), HELD);
                Jumps.cancel(space.getServer(), ship.getUniqueId());
                // A margin that puts the reach of the chain, about 17 blocks, past what is held, and not that of the vessel alone, about 3.
                Config.JUMP_CLEAR_MARGIN.set(100.0);
                JumpRefusal longChain = Jumps.start(space, ship, space.dimension(), target, "Far", null);
                Config.JUMP_CLEAR_MARGIN.set(Config.JUMP_CLEAR_MARGIN.getDefault());
                boolean before = Jumps.facts(space, other, space.dimension(), target, false).spooling();
                JumpRefusal free = Jumps.start(space, ship, space.dimension(), target, "Far", null);
                boolean spooling = Jumps.facts(space, other, space.dimension(), target, false).spooling();
                Jumps.cancel(space.getServer(), ship.getUniqueId());

                JoinedHulls chain = JoinedHulls.of(space, ship);
                BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get(), Config.SPAWN_Y.get(), Config.SPAWN_Z.get()), 3);
                boolean freeHere = !Jumps.facts(space, ship, space.dimension(), target, false).inPull();
                // The vessel five blocks outside the pull, so the hull 14 further on is inside it; moved back within the tick.
                Vec3 by = hole.centre().subtract(hole.reach() + 5.0, 0, 0).subtract(middle(ship));
                chain.move(space, by);
                boolean otherInPull = Jumps.facts(space, ship, space.dimension(), target, false).inPull();
                boolean itselfOut = middle(ship).distanceTo(hole.centre()) > hole.reach();
                chain.move(space, by.scale(-1.0));
                int configured = Config.JUMP_FAR_CHUNKS.get();
                Config.JUMP_FAR_CHUNKS.set(0);
                int farChunks = Jumps.farChunks(chain);
                Config.JUMP_FAR_CHUNKS.set(configured);
                Config.JUMP_CLEAR_MARGIN.set(120.0);
                find(space, ship, RopeStrandHolderBlockEntity.class).getBehavior().destroyRope(null, middle(ship), false);
                boolean alone = hulls(ship).size() == 1;
                boolean longHull = Jumps.facts(space, ship, space.dimension(), target, false).tooLong();
                Config.JUMP_CLEAR_MARGIN.set(100.0);
                boolean shortHull = !Jumps.facts(space, ship, space.dimension(), target, false).tooLong();
                Config.JUMP_CLEAR_MARGIN.set(Config.JUMP_CLEAR_MARGIN.getDefault());
                remove(space, hulls);
                helper.assertTrue(freeHere && itselfOut && otherInPull, "a joined hull in a black hole's pull reads " + otherInPull + ", the vessel out of it "
                        + itselfOut + ", and far from any hole free " + freeHere);
                helper.assertTrue(longChain == JumpRefusal.TOO_LONG && alone && longHull && shortHull, "a chain that reaches past what is held: "
                        + longChain + "; let go " + alone + ", one hull that does: " + longHull + ", one that does not is let through: " + shortHull);
                helper.assertTrue(farChunks == 3, "a chain that reaches about 17 blocks, with 8 of margin, holds the far end 3 chunks each way at the least, not " + farChunks);
                helper.assertTrue(held == JumpRefusal.HOLDING, "a vessel whose joined hull a Docking Clamp keeps was not refused: " + held);
                helper.assertTrue(free == null, "let go, it was refused still: " + free);
                helper.assertTrue(!before && spooling, "a hull joined to one that spools reads spooling " + spooling + ", and before it " + before);
                helper.succeed();
            });
        });
    }

    /**
     * Two vessels that each spool, begun some ticks apart, and are roped together before they jump make one jump, not two: the one looked at
     * first after the rope is tied stops for the other's spool and is told so, nothing paid, and the other takes both to its own place.
     * Which is looked at first is read from the spools' own clocks as the rope is tied: a spool is looked at as it starts, and each tenth
     * tick after. (Looked at in one tick, the second would be asked with the hulls' boxes still where they left, and refused for that alone.)
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void twoSpoolingVesselsJoinedOnTheWayJumpOnce(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = LATE.offset(0, 0, WAY);
        TestAreas.inEntityTickingArea(helper, space, LATE, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck[] decks = new HeldDecks.Deck[2];
            JumpDriveBlockEntity[] drives = new JumpDriveBlockEntity[2];
            for (int i = 0; i < 2; i++) {
                decks[i] = HeldDecks.build(space, LATE.east(14 * i), 2, new Quaterniond(), (level, top) -> {
                    JumpGoGameTests.helmAndDrive(level, top);
                    level.setBlock(top, facing("rope_connector", Direction.UP), 3);
                });
            }
            helper.runAfterDelay(5, () -> {
                List<ServerSubLevel> hulls = List.of(decks[0].ship(), decks[1].ship());
                Vec3[] from = {middle(hulls.get(0)), middle(hulls.get(1))};
                for (int i = 0; i < 2; i++) {
                    drives[i] = JumpGoGameTests.driveOn(space, decks[i]);
                    JumpGoGameTests.charge(space, drives[i], Config.JUMP_BUFFER.get());
                    TestEventListeners.JUMPS.remove(hulls.get(i).getUniqueId());
                    TestEventListeners.JUMPS_STOPPED.remove(hulls.get(i).getUniqueId());
                }
                JumpRefusal first = Jumps.start(space, hulls.get(0), space.dimension(), from[0].add(0, 0, WAY), "Far", null);
                helper.runAfterDelay(3, () -> {
                    JumpRefusal second = Jumps.start(space, hulls.get(1), space.dimension(), from[1].add(0, 0, WAY + 10), "Further", null);
                    helper.assertTrue(first == null && second == null, "a vessel did not spool: " + first + ", " + second);
                    helper.runAfterDelay(2, () -> {
                        boolean roped = find(space, hulls.get(0), RopeStrandHolderBlockEntity.class).getBehavior()
                                .createRope(find(space, hulls.get(1), RopeStrandHolderBlockEntity.class).getBehavior(), false);
                        boolean both = hulls.stream().allMatch(hull -> Jumps.spooling(hull.getUniqueId()) != null);
                        helper.assertTrue(both, "a vessel's spool ended before the rope was tied");
                        long[] look = new long[2];
                        for (int i = 0; i < 2; i++) {
                            look[i] = Math.floorMod(Jumps.spooling(hulls.get(i).getUniqueId()).jumpsAt() - space.getGameTime(), 10L);
                        }
                        helper.assertTrue(look[0] != look[1], "the test needs the two spools looked at in different ticks");
                        int stops = look[0] < look[1] ? 0 : 1;
                        int goes = 1 - stops;
                        double way = goes == 0 ? WAY : WAY + 10;
                        JumpGoGameTests.waitUntil(helper, 200, () -> hulls.stream().allMatch(hull -> Jumps.spooling(hull.getUniqueId()) == null),
                                () -> helper.runAfterDelay(5, () -> {
                                    int jumps = hulls.stream().mapToInt(hull -> TestEventListeners.JUMPS.getOrDefault(hull.getUniqueId(), List.of()).size()).sum();
                                    long full = Config.JUMP_BUFFER.get();
                                    int paid = (drives[0].stored() < full ? 1 : 0) + (drives[1].stored() < full ? 1 : 0);
                                    boolean chained = hulls(hulls.get(0)).size() == 2;
                                    double[] went = {middle(hulls.get(0)).z - from[0].z, middle(hulls.get(1)).z - from[1].z};
                                    List<String> stopped = TestEventListeners.JUMPS_STOPPED.getOrDefault(hulls.get(stops).getUniqueId(), List.of());
                                    boolean wentOn = !TestEventListeners.JUMPS_STOPPED.containsKey(hulls.get(goes).getUniqueId());
                                    String seen = String.format(Locale.ROOT, "roped while both spooled %s, %d jumps, %d drives paid, went %.1f and %.1f, joined %s, looks in %d and %d ticks, vessel %d stopped %s, the other not %s",
                                            roped && both, jumps, paid, went[0], went[1], chained, look[0], look[1], stops, stopped, wentOn);
                                    VoidReclaimer.LOGGER.info("JUMPCHAIN late: {}", seen);
                                    remove(space, hulls);
                                    helper.assertTrue(roped && both, "the test needs two spooling vessels roped together: " + seen);
                                    helper.assertTrue(jumps == 1 && paid == 1, "the chain did not make one jump for one price: " + seen);
                                    helper.assertTrue(stopped.equals(List.of("spooling")) && wentOn, "the one looked at first was not stopped for the other's spool, alone: " + seen);
                                    helper.assertTrue(chained && Math.abs(went[0] - way) < 2.0 && Math.abs(went[1] - way) < 2.0, "the chain did not arrive whole: " + seen);
                                    helper.succeed();
                                }));
                    });
                });
            });
        }));
    }

    /** A vessel roped to a block of the world while it spools does not jump: its spool stops, and its drive keeps its charge. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aRopeToTheWorldTiedDuringTheSpoolStopsIt(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = CAUGHT.offset(0, 0, WAY);
        TestAreas.inEntityTickingArea(helper, space, CAUGHT, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck deck = HeldDecks.build(space, CAUGHT, 2, new Quaterniond(), (level, top) -> {
                JumpGoGameTests.helmAndDrive(level, top);
                level.setBlock(top, facing("rope_connector", Direction.UP), 3);
            });
            BlockPos post = CAUGHT.above(8);
            space.setBlock(post.below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            space.setBlock(post, facing("rope_connector", Direction.UP), 3);
            helper.runAfterDelay(5, () -> {
                ServerSubLevel ship = deck.ship();
                UUID id = ship.getUniqueId();
                TestEventListeners.JUMPS.remove(id);
                JumpDriveBlockEntity drive = JumpGoGameTests.driveOn(space, deck);
                JumpGoGameTests.charge(space, drive, Config.JUMP_BUFFER.get());
                Vec3 from = middle(ship);
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), from.add(0, 0, WAY), "Far", null);
                helper.assertTrue(refused == null, "the jump did not spool: " + refused);
                helper.runAfterDelay(2, () -> {
                    boolean roped = find(space, ship, RopeStrandHolderBlockEntity.class).getBehavior()
                            .createRope(((RopeStrandHolderBlockEntity) space.getBlockEntity(post)).getBehavior(), false);
                    boolean spooling = Jumps.spooling(id) != null;
                    JumpGoGameTests.waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                        boolean jumped = TestEventListeners.JUMPS.containsKey(id);
                        long paid = Config.JUMP_BUFFER.get() - drive.stored();
                        double went = middle(ship).distanceTo(from);
                        find(space, ship, RopeStrandHolderBlockEntity.class).getBehavior().destroyRope(null, Vec3.atCenterOf(post), false);
                        deck.remove(space);
                        space.removeBlock(post, false);
                        space.removeBlock(post.below(), false);
                        helper.assertTrue(roped && spooling, "the test needs a rope tied while the vessel spools: tied " + roped + ", spooling " + spooling);
                        helper.assertTrue(!jumped && paid == 0 && went < 10.0, "a vessel tied while it spooled jumped " + jumped + ", paid " + paid + ", went " + went);
                        helper.succeed();
                    });
                });
            });
        }));
    }

    /**
     * A rope starts at rest where it lands while its vessels keep their speed, so a fast pair is the hard case: jumped at
     * {@link #FAST} blocks a second across the rope, the two stay joined, go on moving to each other as they did and keep nearly all their
     * speed. The rope is drawing the two together already, since the push that sets them going finds it at rest too, and not at one pace
     * in every run: so the jump spools for {@link #SPOOL_FAST} ticks only, while the decks, five blocks wide, are still far from meeting,
     * and their motion is judged only while they are {@link #CLEAR} apart.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aRopeHoldsThroughAFastVesselsJump(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = SPEEDY.offset(0, 0, WAY);
        // Three blocks a tick: the chunks along its way are kept too.
        BlockPos on = SPEEDY.offset(0, 0, 48);
        TestAreas.inEntityTickingArea(helper, space, SPEEDY, 3, () -> TestAreas.inEntityTickingArea(helper, space, on, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck deck = roped(helper, space, SPEEDY);
            helper.runAfterDelay(10, () -> {
                ServerSubLevel ship = deck.ship();
                List<ServerSubLevel> hulls = hulls(ship);
                helper.assertTrue(hulls.size() == 2, "the test needs two joined hulls, but the chain holds " + hulls.size());
                ServerSubLevel other = hulls.get(0) == ship ? hulls.get(1) : hulls.get(0);
                UUID id = ship.getUniqueId();
                JumpGoGameTests.charge(space, JumpGoGameTests.driveOn(space, deck), Config.JUMP_BUFFER.get());
                hulls.forEach(hull -> RigidBodyHandle.of(hull).addLinearAndAngularVelocity(new Vector3d(0, 0, FAST), new Vector3d()));
                // Read once, as the jump starts: the batch's other tests keep theirs.
                Config.JUMP_SPOOL_TICKS.set(SPOOL_FAST);
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), middle(ship).add(0, 0, WAY - 20), "Far", null);
                Config.JUMP_SPOOL_TICKS.set(SPOOL);
                helper.assertTrue(refused == null, "the jump did not spool: " + refused);
                StringBuilder seen = new StringBuilder();
                Runnable look = () -> seen.append(String.format(Locale.ROOT, "[%.2f %.2f z %.0f speeds %.2f %.2f] ", middle(other).x - middle(ship).x,
                        middle(other).distanceTo(middle(ship)), middle(ship).z - SPEEDY.getZ(), HeldDecks.speedOf(ship).z, HeldDecks.speedOf(other).z));
                Vec3[] before = new Vec3[3];
                JumpGoGameTests.waitUntil(helper, 200, () -> {
                    if (Jumps.spooling(id) == null) {
                        return true;
                    }
                    look.run();
                    Vec3 apart = middle(other).subtract(middle(ship));
                    before[2] = before[0] == null ? Vec3.ZERO : apart.subtract(before[0]);
                    before[0] = apart;
                    before[1] = HeldDecks.speedOf(ship);
                    return false;
                }, () -> {
                    seen.append("| jumped | ");
                    int[] ticks = {0};
                    int[] clear = {0};
                    double[] astray = {0};
                    JumpGoGameTests.waitUntil(helper, 60, () -> {
                        look.run();
                        ticks[0]++;
                        Vec3 apart = middle(other).subtract(middle(ship));
                        if (clear[0] == ticks[0] - 1 && apart.length() > CLEAR) {
                            clear[0]++;
                            astray[0] = apart.distanceTo(before[0].add(before[2].scale(ticks[0])));
                        }
                        return ticks[0] > 10;
                    }, () -> {
                        VoidReclaimer.LOGGER.info("JUMPCHAIN fast: {}", seen);
                        boolean chained = hulls(ship).size() == 2;
                        boolean attached = find(space, ship, RopeStrandHolderBlockEntity.class).getBehavior().getAttachedStrand() != null;
                        double off = astray[0];
                        double lost = before[1].z - HeldDecks.speedOf(ship).z;
                        remove(space, hulls);
                        helper.assertTrue(chained && attached, "the rope let go: chained " + chained + ", attached " + attached + ", " + seen);
                        helper.assertTrue(clear[0] >= 3, "the decks met " + clear[0] + " ticks after the jump, too soon to judge: " + seen);
                        // The rope's own pull has put them 0.14 a tick off at most, in eight runs; fewer ticks clear leave less room.
                        helper.assertTrue(off < Math.min(1.0, 0.1 + 0.2 * clear[0]), "the hulls are " + off + " from where their motion to each other before the jump would have them: " + seen);
                        helper.assertTrue(lost < FAST * 0.05, "the vessel lost " + lost + " of its speed: " + seen);
                        helper.succeed();
                    });
                });
            });
        })));
    }

    /**
     * A jump's price counts every hull that goes (the owner's answer to {@code n1222z-q-jump-chain-price}): the look the jump list and a
     * computer read, the rules' own fact and the price asked of either hull are one number, by the mass of both; a drive that holds
     * the vessel's own price and no more is refused, and one that holds the whole is let through.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aJumpsPriceCountsEveryHullThatGoes(GameTestHelper helper) {
        ServerLevel space = JumpGoGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, PRICE, 3, () -> {
            HeldDecks.Deck deck = roped(helper, space, PRICE);
            helper.runAfterDelay(5, () -> {
                ServerSubLevel ship = deck.ship();
                List<ServerSubLevel> hulls = hulls(ship);
                helper.assertTrue(hulls.size() == 2, "the test needs two joined hulls, but the chain holds " + hulls.size());
                ServerSubLevel other = hulls.get(0) == ship ? hulls.get(1) : hulls.get(0);
                Vec3 target = middle(ship).add(0, 0, WAY);
                double own = ship.getMassTracker().getMass();
                double joined = other.getMassTracker().getMass();
                long whole = JumpMath.fromConfig().cost(own + joined, WAY);
                long alone = JumpMath.fromConfig().cost(own, WAY);
                Jumps.Look look = Jumps.lookAt(space, ship);
                long row = JumpList.rows(List.of(new JumpList.Place("Far", JumpList.MARK, space.dimension(), target)), look).get(0).cost();
                long fact = Jumps.facts(space, ship, space.dimension(), target, false).cost();
                long asked = Jumps.cost(space, ship, WAY);
                JumpDriveBlockEntity drive = JumpGoGameTests.driveOn(space, deck);
                JumpGoGameTests.charge(space, drive, alone);
                JumpRefusal tooLittle = Jumps.start(space, ship, space.dimension(), target, "Far", null);
                JumpGoGameTests.charge(space, drive, whole + 1);
                JumpRefusal enough = Jumps.lookAt(space, ship).refusal(space.dimension(), target);
                find(space, ship, RopeStrandHolderBlockEntity.class).getBehavior().destroyRope(null, middle(ship), false);
                long letGo = Jumps.cost(space, ship, WAY);
                Jumps.cancel(space.getServer(), ship.getUniqueId());
                remove(space, hulls);
                String seen = "masses " + own + " and " + joined + ", the price of both " + whole + ", of the vessel " + alone + "; the list says " + row
                        + ", the rules " + fact + ", asked " + asked + ", let go " + letGo;
                helper.assertTrue(joined > 1.0 && whole > alone, "the test needs a joined hull of some mass: " + seen);
                helper.assertTrue(Math.abs(row - whole) <= 1 && Math.abs(fact - whole) <= 1 && asked == whole, "the price does not count every hull that goes: " + seen);
                helper.assertTrue(letGo == alone, "a vessel that let the other go does not pay its own price: " + seen);
                helper.assertTrue(tooLittle == JumpRefusal.NOT_CHARGED, "a drive that holds the vessel's own price jumps both: " + tooLittle + ", " + seen);
                helper.assertTrue(enough == null, "a drive that holds the whole price is refused: " + enough + ", " + seen);
                helper.succeed();
            });
        });
    }

    private static boolean tied(ServerLevel space, ServerSubLevel ship) {
        return Jumps.facts(space, ship, space.dimension(), middle(ship), false).tied();
    }

    /** Two decks 14 apart along x, a rope between them, the first with a Helm and a Jump Drive. */
    private static HeldDecks.Deck roped(GameTestHelper helper, ServerLevel space, BlockPos at) {
        HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {
            JumpGoGameTests.helmAndDrive(level, top);
            connector(level, top);
        });
        HeldDecks.Deck other = HeldDecks.build(space, at.east(14), 2, new Quaterniond(), JumpChainGameTests::connector);
        helper.assertTrue(tie(space, deck.ship(), other.ship()), "no rope was tied between the decks");
        return deck;
    }

    /** Sets a rope connector on a deck's top, for {@link #tie}. */
    public static void connector(ServerLevel level, BlockPos top) {
        level.setBlock(top, facing("rope_connector", Direction.UP), 3);
    }

    /** Ties a rope between the connectors aboard {@code one} and {@code other}; whether it was. */
    public static boolean tie(ServerLevel space, ServerSubLevel one, ServerSubLevel other) {
        return find(space, one, RopeStrandHolderBlockEntity.class).getBehavior()
                .createRope(find(space, other, RopeStrandHolderBlockEntity.class).getBehavior(), false);
    }

    /** Builds a chain of two hulls at {@code at}, set going together. */
    private interface Rig {
        HeldDecks.Deck build(ServerLevel space);
    }

    /**
     * Builds {@code rig}, waits until {@code joined}, sets both hulls drifting and jumps the first {@link #WAY} blocks: both arrive, no
     * nearer and no farther from each other, moving as they did, still one chain, and an item floating over the second goes with it.
     */
    private static void jumpsWhole(GameTestHelper helper, BlockPos at, Rig rig, BooleanSupplier joined) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos far = at.offset(0, 0, WAY);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            HeldDecks.removeShipsNear(space, at, 40);
            HeldDecks.removeShipsNear(space, far, 40);
            JumpGoGameTests.clear(space, far, 24);
            HeldDecks.Deck deck = rig.build(space);
            helper.runAfterDelay(10, () -> JumpGoGameTests.waitUntil(helper, 300, joined, () -> {
                ServerSubLevel ship = deck.ship();
                List<ServerSubLevel> hulls = built(space, at);
                helper.assertTrue(hulls.size() == 2, "the test needs two hulls, but there are " + hulls.size());
                ServerSubLevel other = hulls.get(0) == ship ? hulls.get(1) : hulls.get(0);
                UUID id = ship.getUniqueId();
                TestEventListeners.JUMPS.remove(id);
                JumpDriveBlockEntity drive = JumpGoGameTests.driveOn(space, deck);
                JumpGoGameTests.charge(space, drive, Config.JUMP_BUFFER.get());
                hulls.forEach(hull -> RigidBodyHandle.of(hull).addLinearAndAngularVelocity(new Vector3d(0, 0, 2), new Vector3d()));
                Vec3 above = middle(other).add(0, 1.0, 0);
                ItemEntity item = JumpGoGameTests.loose(space, new ItemEntity(space, 0, 0, 0, new ItemStack(Items.DIAMOND)), above);
                item.setNeverPickUp();
                Vec3 target = middle(ship).add(0, 0, WAY);
                double both = ship.getMassTracker().getMass() + other.getMassTracker().getMass();
                JumpRefusal refused = Jumps.start(space, ship, space.dimension(), target, "Far", null);
                helper.assertTrue(refused == null, "the jump did not spool: " + refused);
                Vec3[] last = new Vec3[4];
                JumpGoGameTests.waitUntil(helper, 200, () -> {
                    if (Jumps.spooling(id) == null) {
                        return true;
                    }
                    last[0] = middle(other).subtract(middle(ship));
                    last[1] = HeldDecks.speedOf(ship);
                    last[2] = HeldDecks.speedOf(other);
                    last[3] = item.position().subtract(middle(ship));
                    return false;
                }, () -> {
                    String[] seen = {state("just after", ship, other, last, target, item)};
                    boolean whole = !other.isRemoved() && middle(other).subtract(middle(ship)).distanceTo(last[0]) < 0.25;
                    boolean asFast = HeldDecks.speedOf(ship).distanceTo(last[1]) < 0.25 && HeldDecks.speedOf(other).distanceTo(last[2]) < 0.25;
                    helper.runAfterDelay(20, () -> {
                        seen[0] += " | " + state("a second on", ship, other, last, target, item);
                        List<String> heard = TestEventListeners.JUMPS.getOrDefault(id, List.of());
                        VoidReclaimer.LOGGER.info("JUMPCHAIN {}: {}, heard {}", at.getX(), seen[0], heard);
                        boolean stillWhole = JoinedHulls.of(space, ship).hulls().size() == 2 && middle(other).subtract(middle(ship)).distanceTo(last[0]) < 1.0;
                        boolean stillJoined = joined.getAsBoolean();
                        double itemOff = item.position().z - above.z;
                        long paid = Config.JUMP_BUFFER.get() - drive.stored();
                        item.discard();
                        remove(space, hulls);
                        helper.assertTrue(heard.size() == 1 && heard.get(0).endsWith("riders 1"), "the jump, or what it carried, was not heard: " + heard + ", " + seen[0]);
                        helper.assertTrue(List.of(id, other.getUniqueId()).equals(TestEventListeners.JUMP_HULLS.get(id)), "the event lists the hulls "
                                + TestEventListeners.JUMP_HULLS.get(id) + ", not the vessel " + id + " and then the joined hull " + other.getUniqueId());
                        helper.assertTrue(paid > 0 && heard.get(0).startsWith("paid " + paid + " "), "the drive gave " + paid + " FE, not the price told once: " + heard);
                        // The hulls drift a few blocks while they spool, off a way of 600.
                        double price = JumpMath.fromConfig().cost(both, WAY);
                        helper.assertTrue(Math.abs(paid - price) < price * 0.02, "the drive gave " + paid + " FE, not the price of both hulls' mass, " + price);
                        helper.assertTrue(whole, "the joined hull did not keep its place to the vessel: " + seen[0]);
                        helper.assertTrue(asFast, "the hulls did not keep their speeds: " + seen[0]);
                        helper.assertTrue(stillWhole && stillJoined, "the hulls came apart after the jump: " + seen[0]);
                        helper.assertTrue(itemOff > WAY - 5, "what floated by the joined hull was left behind: " + seen[0]);
                        helper.succeed();
                    });
                });
            }));
        }));
    }

    private static String state(String when, ServerSubLevel ship, ServerSubLevel other, Vec3[] last, Vec3 target, ItemEntity item) {
        if (ship.isRemoved() || other.isRemoved()) {
            return when + ": the vessel gone " + ship.isRemoved() + ", the joined hull gone " + other.isRemoved();
        }
        return String.format(Locale.ROOT, "%s: the vessel %.2f from the target at %s, was %s; the joined hull at %s from it, was %s, speed %s, was %s; chain of %d; the item %s from the vessel, was %s",
                when, middle(ship).distanceTo(target), HeldDecks.speedOf(ship), last[1], middle(other).subtract(middle(ship)), last[0], HeldDecks.speedOf(other), last[2],
                JoinedHulls.of((ServerLevel) ship.getLevel(), ship).hulls().size(), item.position().subtract(middle(ship)), last[3]);
    }

    /** Every hull within 40 blocks of {@code at}: those a rig built, however they are joined. */
    private static List<ServerSubLevel> built(ServerLevel space, BlockPos at) {
        Vec3 near = Vec3.atCenterOf(at);
        return SubLevelContainer.getContainer(space).getAllSubLevels().stream().map(ServerSubLevel.class::cast)
                .filter(hull -> !hull.isRemoved() && middle(hull).distanceTo(near) < 40.0).toList();
    }

    private static List<ServerSubLevel> hulls(ServerSubLevel ship) {
        return SubLevelHelper.getConnectedChain(ship).stream().map(ServerSubLevel.class::cast).toList();
    }

    private static void remove(ServerLevel space, List<ServerSubLevel> hulls) {
        for (ServerSubLevel hull : hulls) {
            if (!hull.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(hull, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    private static Vec3 middle(ServerSubLevel ship) {
        Vector3d at = ship.logicalPose().position();
        return new Vec3(at.x, at.y, at.z);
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
}
