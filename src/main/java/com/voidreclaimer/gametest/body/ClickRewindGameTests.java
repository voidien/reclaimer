package com.voidreclaimer.gametest.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.Fracture;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.motion.ClickRewind;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.ship.motion.ShipKinematics;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Click rewind ({@code ship/motion/ClickRewind}; {@code docs/design/plans.md}, "Click rewind on fast ships"): a click on a block aboard a
 * fast ship, aimed where the ship was a few ticks before the server read it, is taken; one aimed longer ago than {@code ships.clickRewindTicks}
 * is not. The clicks go through the real packet handlers, as a client's would; the Nanite Swarm's through {@link Modules#use}, with the aim its
 * client sends.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClickRewindGameTests {
    private ClickRewindGameTests() {}

    @AfterBatch(batch = "click_rewind")
    public static void afterRewind(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /**
     * A deck flies off east at 30 blocks a second from a still player beside it. Six ticks on, the player places a block on it and breaks
     * one of it, aimed where it was (the plain reach check refuses both: today's refusal, measured); eighteen ticks on, past the ten ticks a
     * click may be aimed back, a third click is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "click_rewind")
    public static void aClickAimedWhereAFastShipWasIsTaken(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos area = new BlockPos(2_900, 230, 2_900);
        TestAreas.inEntityTickingArea(helper, space, area, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, new BlockPos(2_888, 230, 2_900), 1, new Quaterniond(), (level, top) -> {});
            BlockPos middle = BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
            BlockPos placedOn = middle.west();
            BlockPos broken = middle.west().north();
            BlockPos tooLate = middle.west().south();
            helper.runAfterDelay(20, () -> {
                Vec3 edge = deck.world(Vec3.atCenterOf(placedOn));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, edge.x - 2.0, edge.y - 0.5, edge.z);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 8));
                boolean reachedStill = player.canInteractWithBlock(placedOn, 1.0);
                ShipSpeed.set(deck.ship(), new Vec3(30.0, 0, 0));
                helper.runAfterDelay(6, () -> {
                    double away = player.getEyePosition().distanceTo(deck.world(Vec3.atCenterOf(placedOn)));
                    boolean plain = player.canInteractWithBlock(placedOn, 1.0);
                    boolean rewound = ClickRewind.reachedBefore(player, placedOn, 1.0);
                    useOn(player, placedOn, 1);
                    boolean placed = space.getBlockState(placedOn.above()).is(Blocks.STONE);
                    boolean plainBreak = player.canInteractWithBlock(broken, 1.0);
                    player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
                    player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                            broken, Direction.UP, 2));
                    player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                    boolean brokeIt = space.getBlockState(broken).isAir();
                    helper.runAfterDelay(12, () -> {
                        double lateAway = player.getEyePosition().distanceTo(deck.world(Vec3.atCenterOf(tooLate)));
                        boolean lateRewound = ClickRewind.reachedBefore(player, tooLate, 1.0);
                        useOn(player, tooLate, 3);
                        boolean latePlaced = space.getBlockState(tooLate.above()).is(Blocks.STONE);
                        String facts = String.format(Locale.ROOT, "still beside it the plain check %s; six ticks on, %.2f blocks off (reach %.2f), the plain check %s, "
                                + "the rewind %s, placed %s, the plain check on the broken block %s, broken %s; eighteen ticks on, %.2f blocks off, the "
                                + "rewind %s, placed %s; the deck goes %s", reachedStill ? "takes it" : "refuses it", away, player.blockInteractionRange(), plain ? "takes it" : "refuses it",
                                rewound ? "takes it" : "refuses it", placed, plainBreak ? "takes it" : "refuses it", brokeIt, lateAway,
                                lateRewound ? "takes it" : "refuses it", latePlaced, com.voidreclaimer.ship.motion.ShipHistory.latest(deck.ship()));
                        VoidReclaimer.LOGGER.info("CLICKREWIND: {}", facts);
                        TestPlayers.remove(player);
                        deck.remove(space);
                        helper.assertTrue(reachedStill, "the plain check refuses a click on a still deck beside the player: " + facts);
                        helper.assertTrue(!plain && !plainBreak, "the plain check takes a click on a deck six ticks gone, so this shows nothing: " + facts);
                        helper.assertTrue(rewound && placed, "a block placed where the deck was six ticks ago was refused: " + facts);
                        helper.assertTrue(brokeIt, "a block broken where the deck was six ticks ago was refused: " + facts);
                        helper.assertTrue(!lateRewound && !latePlaced, "a click aimed where the deck was eighteen ticks ago was taken: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Click rewind for screens (the owner's answer of 2026-11-13, Running page row {@code n1113y-rewind-where}): a chest's screen, open on a
     * deck flying off east at 30 blocks a second, stays open after the plain reach check (asked eight ticks on, outside the player's tick)
     * refuses it, while the chest was in reach in the last ten ticks, and closes once it was out of reach for all of them.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "click_rewind")
    public static void anOpenScreenOnAFastShipStaysOpenWhileItWasInReach(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos area = new BlockPos(2_900, 230, 4_100);
        TestAreas.inEntityTickingArea(helper, space, area, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, new BlockPos(2_888, 230, 4_100), 1, new Quaterniond(),
                    (level, top) -> level.setBlock(top.west(), Blocks.CHEST.defaultBlockState(), 3));
            BlockPos middle = BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
            BlockPos chest = middle.above().west();
            helper.runAfterDelay(20, () -> {
                Vec3 at = deck.world(Vec3.atCenterOf(chest));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x - 2.0, at.y - 0.5, at.z);
                if (!(space.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box)) {
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.fail("no chest aboard the deck at " + chest);
                    return;
                }
                player.openMenu(box);
                net.minecraft.world.inventory.AbstractContainerMenu menu = player.containerMenu;
                boolean opened = menu != player.inventoryMenu;
                ShipSpeed.set(deck.ship(), new Vec3(30.0, 0, 0));
                int[] closedAt = {-1};
                boolean[] plainAtEight = {true};
                // One tick at a time, each step asking for the next: 25 steps scheduled at once from inside a running one made the last
                // run twice (it removed the deck again and failed, "No sub-level"; the gametest skill, "Writing GameTests").
                watchScreen(helper, 1, player, menu, closedAt, plainAtEight, () -> {
                    String facts = String.format(Locale.ROOT, "opened %s; the plain check eight ticks on %s; the screen closed on tick %d; the chest is %.2f blocks off now",
                            opened, plainAtEight[0] ? "takes it" : "refuses it", closedAt[0], player.getEyePosition().distanceTo(deck.world(Vec3.atCenterOf(chest))));
                    VoidReclaimer.LOGGER.info("SCREENREWIND: {}", facts);
                    TestPlayers.remove(player);
                    deck.remove(space);
                    helper.assertTrue(opened, "the chest's screen did not open: " + facts);
                    helper.assertTrue(!plainAtEight[0], "the plain check takes a chest eight ticks gone, so this shows nothing: " + facts);
                    helper.assertTrue(closedAt[0] > 8, "the screen closed while the chest was in reach in the last ten ticks: " + facts);
                    helper.assertTrue(closedAt[0] > 0 && closedAt[0] <= 22, "the screen stayed open with the chest out of reach for ten ticks: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Ticks {@code player} once a tick from {@code tick} to 24, reading the plain check on tick 8 and the tick its screen closed, then runs
     * {@code done} two ticks on. Each tick schedules the next with a new task, which {@code GameTestInfo} keeps safely.
     */
    private static void watchScreen(GameTestHelper helper, int tick, ServerPlayer player, net.minecraft.world.inventory.AbstractContainerMenu menu,
                                    int[] closedAt, boolean[] plainAtEight, Runnable done) {
        helper.runAfterDelay(1, () -> {
            if (tick == 8) {
                plainAtEight[0] = menu.stillValid(player);
            }
            player.tick();
            if (closedAt[0] < 0 && player.containerMenu != menu) {
                closedAt[0] = tick;
            }
            if (tick < 24) {
                watchScreen(helper, tick + 1, player, menu, closedAt, plainAtEight, done);
            } else {
                helper.runAfterDelay(2, done);
            }
        });
    }

    /**
     * Click rewind, PR 2: the Nanite Swarm builds against the face its client aimed at on a fast ship, which the server's own look misses. A
     * still player looking up beside a deck flying off east at 30 blocks a second: six ticks on, a sneak use aimed at the deck where it was
     * builds on it; eighteen ticks on, the aim is too old and the swarm builds where the server looks. An aim at a block in the world is never
     * taken: there the server's own look is right.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "click_rewind")
    public static void theSwarmBuildsWhereItsClientAimedOnAFastShip(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos area = new BlockPos(2_900, 230, 3_100);
        TestAreas.inEntityTickingArea(helper, space, area, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, new BlockPos(2_888, 230, 3_100), 1, new Quaterniond(), (level, top) -> {});
            BlockPos middle = BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
            BlockPos builtOn = middle.west();
            BlockPos tooLate = middle.west().south();
            helper.runAfterDelay(20, () -> {
                Vec3 edge = deck.world(Vec3.atCenterOf(builtOn));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, edge.x - 2.0, edge.y - 0.5, edge.z);
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.NANITE_SWARM.get()));
                player.getInventory().items.set(5, new ItemStack(ModItems.SCAFFOLD.get(), 8));
                player.setXRot(-90f);
                BlockPos ahead = Nanites.target(player, Nanites.range(Bodies.activeTool(player)));
                BlockPos ground = BlockPos.containing(player.getEyePosition()).west(2);
                space.setBlock(ground, Blocks.STONE.defaultBlockState(), 3);
                Modules.use(player, true, aimAt(ground));
                boolean groundTaken = space.getBlockState(ground.above()).is(ModBlocks.SCAFFOLD.get());
                boolean groundFellBack = space.getBlockState(ahead).is(ModBlocks.SCAFFOLD.get());
                space.removeBlock(ahead, false);
                space.removeBlock(ground.above(), false);
                space.removeBlock(ground, false);
                player.getCooldowns().removeCooldown(ModItems.NANITE_SWARM.get()); // a test player's cooldowns don't tick
                ShipSpeed.set(deck.ship(), new Vec3(30.0, 0, 0));
                helper.runAfterDelay(6, () -> {
                    boolean plain = player.canInteractWithBlock(builtOn, 1.0);
                    Modules.use(player, true, aimAt(builtOn));
                    boolean built = space.getBlockState(builtOn.above()).is(ModBlocks.SCAFFOLD.get());
                    boolean strayNow = space.getBlockState(ahead).is(ModBlocks.SCAFFOLD.get());
                    helper.runAfterDelay(12, () -> {
                        player.getCooldowns().removeCooldown(ModItems.NANITE_SWARM.get()); // a test player's cooldowns don't tick
                        Modules.use(player, true, aimAt(tooLate));
                        boolean lateBuilt = space.getBlockState(tooLate.above()).is(ModBlocks.SCAFFOLD.get());
                        boolean lateFellBack = space.getBlockState(ahead).is(ModBlocks.SCAFFOLD.get());
                        String facts = String.format(Locale.ROOT, "aimed at a world block: taken %s, built where the server looks %s; six ticks on, the plain "
                                + "check %s, built on the deck %s, built where the server looks %s; eighteen ticks on: built on the deck %s, built where the "
                                + "server looks %s", groundTaken, groundFellBack, plain ? "takes it" : "refuses it", built, strayNow, lateBuilt, lateFellBack);
                        VoidReclaimer.LOGGER.info("CLICKREWIND swarm: {}", facts);
                        space.removeBlock(ahead, false);
                        TestPlayers.remove(player);
                        deck.remove(space);
                        helper.assertTrue(!groundTaken && groundFellBack, "the swarm took a client's aim at a block in the world: " + facts);
                        helper.assertTrue(!plain, "the plain check takes a click on a deck six ticks gone, so this shows nothing: " + facts);
                        helper.assertTrue(built && !strayNow, "the swarm did not build where its client aimed at the deck six ticks ago: " + facts);
                        helper.assertTrue(!lateBuilt && lateFellBack, "the swarm took an aim at where the deck was eighteen ticks ago: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * PR 4: a piece that broke off a rock, drilled again, breaks off a piece of its own, which leaves through its pit however the rock is
     * turned. The rock is the piece here: a cube with a pit in its top, assembled as a ship of that name, turned a quarter about east,
     * drifting east and spinning about its pit's axis. Measured first: Sable sets a piece cut from a ship where its blocks were in the world, turned and
     * moving as they were, and the push went along the world's up instead of out of the pit, so the piece hit the pit's wall and stopped
     * (its speed out of the pit, five ticks on, was 0.16 blocks a second).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "click_rewind_fragment")
    public static void aFragmentDrilledAgainBreaksOffAPieceOfItsOwn(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(2_900, 230, 3_300);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-12, -12, -12), pos.offset(12, 12, 12))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // A rock 9 blocks across with a pit 7 across and 3 deep in its top: the pit's floor is a slab that can leave upwards.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, 4, 4))) {
                boolean pit = Math.abs(at.getX() - pos.getX()) <= 3 && Math.abs(at.getZ() - pos.getZ()) <= 3 && at.getY() >= pos.getY() + 2;
                if (!pit) {
                    space.setBlock(at, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
                }
            }
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
            ServerSubLevel rock = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            BlockPos hole = BlockPos.containing(rock.logicalPose().transformPositionInverse(Vec3.atCenterOf(pos.above(2))));
            // Rock aboard a ship that is no broken-off piece never splits.
            rock.setName("Fragment test rock");
            int shipsBefore = SubLevelContainer.getContainer(space).getAllSubLevels().size();
            for (int drilled = 0; drilled < Config.ASTEROID_FRACTURE_HOLES.get(); drilled++) {
                Fracture.drilled(space, hole);
            }
            helper.assertTrue(SubLevelContainer.getContainer(space).getAllSubLevels().size() == shipsBefore, "another ship's rock split");
            rock.setName(Fracture.PIECE_NAME);
            RigidBodyHandle.of(rock).teleport(new Vector3d(rock.logicalPose().position()), new Quaterniond().rotateX(Math.PI / 2));
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(rock, new Vec3(8.0, 0.0, 0.0));
                // Spun about the pit's own axis (its up, turned to the world's south), through both centres of mass: a piece that kept
                // none of the rock's spin would jam on the pit's corners at once. A spin across the pit pushes a leaving slab into a wall.
                ShipSpeed.spin(rock, new Vec3(0.0, 0.0, 20.0));
                helper.runAfterDelay(10, () -> {
                    var ships = SubLevelContainer.getContainer(space);
                    java.util.Set<java.util.UUID> before = new java.util.HashSet<>();
                    ships.getAllSubLevels().forEach(ship -> before.add(ship.getUniqueId()));
                    Vec3 holeWorld = rock.logicalPose().transformPosition(Vec3.atCenterOf(hole));
                    Vec3 opens = rock.logicalPose().transformNormal(new Vec3(0, 1, 0));
                    for (int drilled = 0; drilled < Config.ASTEROID_FRACTURE_HOLES.get(); drilled++) {
                        Fracture.drilled(space, hole);
                    }
                    ServerSubLevel found = null;
                    for (ServerSubLevel ship : ships.getAllSubLevels()) {
                        if (!before.contains(ship.getUniqueId())) {
                            found = ship;
                        }
                    }
                    ServerSubLevel piece = found;
                    helper.assertTrue(piece != null, "no piece broke off the fragment (ships " + before.size() + " to " + ships.getAllSubLevels().size() + ")");
                    helper.assertTrue(Fracture.PIECE_NAME.equals(piece.getName()), "the new piece is named " + piece.getName());
                    Vec3 at = ShipHistory.centreOfMass(piece);
                    helper.assertTrue(at.distanceTo(holeWorld) < 5.0, "the piece is at " + at + ", not by the hole at " + holeWorld);
                    // Its speed against the rock where it is: its push, out of the pit.
                    Vec3 away = away(rock, piece);
                    double out = away.dot(opens);
                    double aside = away.subtract(opens.scale(out)).length();
                    Vec3 spinOff = vec(RigidBodyHandle.of(piece).getAngularVelocity(new Vector3d())).subtract(vec(RigidBodyHandle.of(rock).getAngularVelocity(new Vector3d())));
                    String atOnce = String.format(Locale.ROOT, "out of the pit %.2f, aside %.2f blocks a second, spin off the rock's by %.3f; the piece at %s by the hole at %s",
                            out, aside, spinOff.length(), at, holeWorld);
                    double startOut = inRock(rock, piece).y;
                    helper.assertTrue(out > 0.9 && out < 3.1 && aside < 0.5, "the piece's push, against the rock: " + atOnce);
                    helper.assertTrue(spinOff.length() < 0.05, "the piece doesn't turn with the rock: " + atOnce);
                    helper.runAfterDelay(20, () -> {
                        double moved = inRock(rock, piece).y - startOut;
                        VoidReclaimer.LOGGER.info("CLICKREWIND fragment: at once, {}; a second on, {} blocks further out of the pit", atOnce, String.format(Locale.ROOT, "%.2f", moved));
                        helper.assertTrue(moved > 0.7, "the piece is wedged: a second on it is " + moved + " blocks further out of the pit");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @AfterBatch(batch = "click_rewind_fragment")
    public static void afterFragment(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
        // The pieces go, so a later run's rocks don't count them toward the most pieces a level holds.
        var ships = SubLevelContainer.getContainer(level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE));
        for (ServerSubLevel ship : List.copyOf(ships.getAllSubLevels())) {
            var at = ship.logicalPose().position();
            if (Fracture.PIECE_NAME.equals(ship.getName()) && Math.abs(at.x() - 2_900) < 200 && Math.abs(at.z() - 3_300) < 200) {
                ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** How fast {@code piece}'s centre of mass goes against the point of {@code rock} it is at, in the world. */
    private static Vec3 away(ServerSubLevel rock, ServerSubLevel piece) {
        RigidBodyHandle body = RigidBodyHandle.of(rock);
        Vec3 at = ShipHistory.centreOfMass(piece);
        Vec3 there = ShipKinematics.pointVelocity(vec(body.getLinearVelocity(new Vector3d())), vec(body.getAngularVelocity(new Vector3d())), ShipHistory.centreOfMass(rock), at);
        return vec(RigidBodyHandle.of(piece).getLinearVelocity(new Vector3d())).subtract(there);
    }

    /** Where {@code piece}'s centre of mass is in {@code rock}'s own frame, where the pit opens up. */
    private static Vec3 inRock(ServerSubLevel rock, ServerSubLevel piece) {
        return rock.logicalPose().transformPositionInverse(ShipHistory.centreOfMass(piece));
    }

    private static Vec3 vec(Vector3d v) {
        return new Vec3(v.x, v.y, v.z);
    }

    /** A client's aim at the top face of {@code pos}. */
    private static BlockHitResult aimAt(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
    }

    /** {@code player} places what it holds on top of {@code pos}, through the packet handler, as its client would send it. */
    private static void useOn(ServerPlayer player, BlockPos pos, int sequence) {
        TestPlayers.acceptTeleports(player);
        player.connection.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false), sequence));
    }
}
