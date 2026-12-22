package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Mag Boots (held bodies plan step 4.1): a body with legs whose thrusters are switched off is held to a block tagged
 * {@code #void_reclaimer:magnetic} under its feet where no field holds it, on a vessel or on the world's own blocks, rides a spinning
 * deck exactly, and is let go by a jump (with the deck's speed at that point), its thrusters, low power or the block going; not by a fluid.
 * Let go off a deck with its thrusters off, a player drifts on ({@code space.hold.Drift}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MagBootsGameTests {
    private MagBootsGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static void tick(GameTestHelper helper, int at, int ticks, IntConsumer each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.accept(at);
        helper.runAfterDelay(1, () -> tick(helper, at + 1, ticks, each, done));
    }

    private static void thrusters(ServerPlayer player, boolean off) {
        player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(off));
    }

    private static void step(ServerPlayer player) {
        // The rule runs in the entity tick event, which a test player's own tick doesn't post.
        Holds.decide(player);
        player.doTick();
        // A player's move is its client's; here the server runs it, as a client would.
        Holds.travel(player);
    }

    /**
     * A Mech over a tilted iron deck with no field: with its thrusters on nothing holds it; switched off, its boots take it into the
     * deck's frame and use energy; it then stays on its spot to a hundredth of a block while the deck spins and drifts; and a jump lets
     * it go with the deck's speed at that point and its own jump.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "mag_boots")
    public static void aMechsBootsHoldItToASpinningDeckUntilItJumps(GameTestHelper helper) {
        BlockPos pos = new BlockPos(334_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(20)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(1.5, 0.2, 1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Runnable clean = () -> {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                };
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "a Mech with its thrusters on was held to a deck with no field");
                    thrusters(player, true);
                    float before = player.getData(ModAttachments.ENERGY).energy();
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.boots && hold.ship.equals(deck.ship().getUniqueId()) && hold.up == Direction.UP,
                            "the Mech's boots did not take it into the deck's frame");
                    helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() < before, "holding boots used no energy");
                } catch (Throwable t) {
                    clean.run();
                    throw t;
                }
                Hold hold = Holds.of(player);
                tick(helper, 0, 40, t -> step(player), () -> {
                    if (Holds.of(player) != hold || !hold.grounded || !hold.boots) {
                        Hold now = Holds.of(player);
                        clean.run();
                        helper.fail("the booted Mech did not settle on the deck: " + (now == null ? "not held" : (now == hold ? "same hold" : "another hold")
                                + ", standing " + now.grounded + ", boots " + now.boots + ", feet " + now.feet + ", speed " + now.velocity + ", " + deck.above(player) + " above"));
                        return;
                    }
                    Vec3 spot = hold.feet;
                    Quaterniond start = new Quaterniond(deck.ship().logicalPose().orientation());
                    HeldDecks.setMoving(deck, 0.3, new Vec3(6.0, 0.0, 3.0));
                    int[] airborne = {0};
                    Vec3[] last = {null, null};
                    tick(helper, 0, 100, t -> {
                        step(player);
                        if (!hold.grounded) {
                            airborne[0]++;
                        }
                        last[0] = last[1];
                        last[1] = deck.world(spot);
                    }, () -> {
                        try {
                            double slip = hold.feet.distanceTo(spot);
                            double turned = HeldDecks.turnedSince(deck, start);
                            String facts = String.format(Locale.ROOT, "turned %.1f°, slipped %.4f, off the deck %d ticks", turned, slip, airborne[0]);
                            VoidReclaimer.LOGGER.info("BOOTS carry: {}", facts);
                            helper.assertTrue(Holds.of(player) == hold && hold.boots, "the boots let go of the spinning deck: " + facts);
                            helper.assertTrue(turned > 5.0, "the deck did not spin: " + facts);
                            helper.assertTrue(slip <= 0.01 && airborne[0] == 0, "the booted Mech did not stay on its spot: " + facts);

                            Vec3 deckSpeed = last[1].subtract(last[0]);
                            Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0.0, 1.0, 0.0)).normalize();
                            Holds.jump(player);
                            step(player);
                            step(player);
                            helper.assertTrue(!Holds.isHeld(player), "a jump did not let the boots go");
                            Vec3 own = player.getDeltaMovement().subtract(deckSpeed);
                            double rise = own.dot(up);
                            double across = own.subtract(up.scale(rise)).length();
                            String left = String.format(Locale.ROOT, "deck %.3f b/t there, rising %.3f off it, %.3f across it", deckSpeed.length(), rise, across);
                            VoidReclaimer.LOGGER.info("BOOTS jump: {}", left);
                            helper.assertTrue(deckSpeed.length() > 0.25, "the deck was not moving under the jump: " + left);
                            helper.assertTrue(rise > 0.2 && across < 0.05, "the jump did not keep the deck's speed at that point: " + left);
                            helper.succeed();
                        } finally {
                            clean.run();
                        }
                    });
                });
            });
        });
    }

    /**
     * A deck rolled a quarter turn onto its edge: the boots take a Mech over its top rim on the ship's own face that looks up in the
     * world, which here is its north one.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "mag_boots")
    public static void bootsTakeTheFaceOfATurnedDeckThatLooksUp(GameTestHelper helper) {
        BlockPos pos = new BlockPos(334_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                // The rim that is on top now: the deck's north side, half a block under its top face.
                Vec3 rim = deck.world(deck.local(0.0, -0.5, -4.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, rim.x, rim.y + 0.2, rim.z);
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    thrusters(player, true);
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.boots && hold.up == Direction.NORTH,
                            "over the top rim of a deck on its edge the boots took " + (hold == null ? "nothing" : "face " + hold.up) + ", not north");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * On the world's own blocks: boots hold to iron and not to stone; water over the feet does not let them go; the block going, low
     * power and the thrusters each do.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "mag_boots")
    public static void bootsHoldToMagneticBlocksAndLetGoByTheRules(GameTestHelper helper) {
        BlockPos pos = new BlockPos(334_200, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 4, 3))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            helper.runAfterDelay(3, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    thrusters(player, true);
                    helper.assertTrue(!Blocks.STONE.defaultBlockState().is(ModTags.MAGNETIC) && Blocks.IRON_BLOCK.defaultBlockState().is(ModTags.MAGNETIC),
                            "the magnetic tag does not have iron in and stone out");
                    // The wider tag (owner, 2026-11-10): metal storage blocks, our own windows, Create's machines; no plain glass, no sails.
                    java.util.function.Function<String, net.minecraft.world.level.block.Block> create = path -> net.minecraft.core.registries.BuiltInRegistries.BLOCK
                            .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", path));
                    String wider = "copper " + Blocks.COPPER_BLOCK.defaultBlockState().is(ModTags.MAGNETIC) + ", gold " + Blocks.GOLD_BLOCK.defaultBlockState().is(ModTags.MAGNETIC)
                            + ", brass " + create.apply("brass_block").defaultBlockState().is(ModTags.MAGNETIC) + ", zinc " + create.apply("zinc_block").defaultBlockState().is(ModTags.MAGNETIC)
                            + ", viewport " + com.voidreclaimer.registry.ModBlocks.VIEWPORT.get().defaultBlockState().is(ModTags.MAGNETIC)
                            + ", shaft " + create.apply("shaft").defaultBlockState().is(ModTags.MAGNETIC) + ", press " + create.apply("mechanical_press").defaultBlockState().is(ModTags.MAGNETIC)
                            + "; glass " + Blocks.GLASS.defaultBlockState().is(ModTags.MAGNETIC) + ", sail " + create.apply("white_sail").defaultBlockState().is(ModTags.MAGNETIC)
                            + " (" + create.apply("white_sail") + ")"
                            // Page 11-10d: Create's doors, ladders and scaffolding are out; since 2026-11-11 its trapdoors, the iron trapdoor, our Hull Door and our Scaffold too.
                            + "; door " + create.apply("brass_door").defaultBlockState().is(ModTags.MAGNETIC) + ", ladder " + create.apply("andesite_ladder").defaultBlockState().is(ModTags.MAGNETIC)
                            + ", scaffolding " + create.apply("copper_scaffolding").defaultBlockState().is(ModTags.MAGNETIC)
                            + ", trapdoor " + create.apply("train_trapdoor").defaultBlockState().is(ModTags.MAGNETIC)
                            + ", iron trapdoor " + Blocks.IRON_TRAPDOOR.defaultBlockState().is(ModTags.MAGNETIC)
                            + ", hull door " + com.voidreclaimer.registry.ModBlocks.HULL_DOOR.get().defaultBlockState().is(ModTags.MAGNETIC)
                            + ", scaffold " + com.voidreclaimer.registry.ModBlocks.SCAFFOLD.get().defaultBlockState().is(ModTags.MAGNETIC) + " (" + create.apply("brass_door") + ")";
                    helper.assertTrue(wider.equals("copper true, gold true, brass true, zinc true, viewport true, shaft true, press true; glass false, sail false (Block{create:white_sail}); door false, ladder false, scaffolding false, trapdoor false, iron trapdoor false, hull door false, scaffold false (Block{create:brass_door})"),
                            "the magnetic tag is not as the owner asked: " + wider);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "boots held to stone");
                    space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.boots && Holds.isWorld(hold.ship) && hold.up == Direction.UP, "boots did not hold to the world's iron");

                    space.setBlock(pos.above(), Blocks.WATER.defaultBlockState(), 3);
                    player.doTick();
                    Holds.decide(player);
                    helper.assertTrue(player.isInWater(), "the Mech is not in the water");
                    helper.assertTrue(Holds.of(player) == hold, "water let the boots go");
                    space.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);

                    EnergyData energy = player.getData(ModAttachments.ENERGY);
                    Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "boots held with no power");
                    Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
                    player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "boots did not hold again with power back");

                    space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "boots held with their block gone");
                    space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "boots did not hold again on iron");

                    // Its box, not only its middle: a body standing out over the edge is taken, one walked half a block past it is
                    // kept (so one block that isn't magnetic in a floor doesn't throw it off), and further out it is let go.
                    double half = player.getBbWidth() / 2.0;
                    Holds.release(player);
                    player.setPos(pos.getX() + 1.0 + half - 0.1, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    Hold edge = Holds.of(player);
                    helper.assertTrue(edge != null && edge.boots, "boots did not take a body standing out over the iron's edge");
                    edge.feet = new Vec3(pos.getX() + 1.0 + half + 0.3, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    helper.assertTrue(Holds.of(player) == edge, "boots let go a body a step past their block");
                    edge.feet = new Vec3(pos.getX() + 1.0 + half + 0.8, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "boots held a body well past their block");
                    player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "boots did not hold again back on the iron");

                    thrusters(player, false);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "boots held with the thrusters on");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 2, 1))) {
                        space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            });
        });
    }

    /**
     * The pull-in (the owner's answer of 2026-11-10): a Mech's boots reach iron three blocks under its feet (a Drone's 1.25 by its
     * scale, 3.125) and not five; they draw it down gently, at {@code Holds.BOOTS_DRAW_SHARE} of their pull, and hold it fully once it
     * stands. A Drone with the module is taken from one block and not from three. With config {@code gravity.bootsDrawReach} at 0
     * nothing is drawn in.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mag_boots")
    public static void bootsDrawABodyInFromAsFarAsItsSizeReaches(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 8, 3))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            for (BlockPos iron : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
                space.setBlock(iron, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            helper.runAfterDelay(3, () -> {
                double top = pos.getY() + 1.0;
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, top + 5.0, pos.getZ() + 0.5);
                Runnable clean = () -> {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Config.BOOTS_DRAW_REACH.set(Config.BOOTS_DRAW_REACH.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
                        space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
                    }
                };
                try {
                    // A Drone with the module first: one block yes, three no.
                    Bodies.store(player, Bodies.starter());
                    com.voidreclaimer.body.BodyData.Mount mount = Bodies.view(player).mounts().stream()
                            .filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.UTILITY).findFirst().orElseThrow();
                    Bodies.store(player, Bodies.view(player).data().withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.MAG_BOOTS.get())));
                    thrusters(player, true);
                    player.setDeltaMovement(Vec3.ZERO);
                    player.setPos(pos.getX() + 0.5, top + 3.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    boolean droneFar = Holds.isHeld(player);
                    player.setPos(pos.getX() + 0.5, top + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    Hold drone = Holds.of(player);
                    String droneFacts = "from three blocks " + droneFar + "; from one " + (drone == null ? "not held" : "boots " + drone.boots + ", pull " + drone.pull)
                            + "; reach " + Holds.bootsDraw(player);
                    helper.assertTrue(!droneFar && drone != null && drone.boots, "a Drone's boots reach about 1.25 blocks: " + droneFacts);
                    Holds.release(player);

                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    thrusters(player, true);
                    player.setDeltaMovement(Vec3.ZERO);
                    Config.BOOTS_DRAW_REACH.set(0.0);
                    player.setPos(pos.getX() + 0.5, top + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    boolean withNone = Holds.isHeld(player);
                    Config.BOOTS_DRAW_REACH.set(Config.BOOTS_DRAW_REACH.getDefault());
                    player.setPos(pos.getX() + 0.5, top + 5.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    boolean mechFar = Holds.isHeld(player);
                    player.setPos(pos.getX() + 0.5, top + 3.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    String mechFacts = "with no reach, from one block " + withNone + "; from five " + mechFar + "; from three "
                            + (hold == null ? "not held" : "boots " + hold.boots + ", pull " + hold.pull) + "; reach " + Holds.bootsDraw(player);
                    helper.assertTrue(!withNone && !mechFar && hold != null && hold.boots && Holds.isWorld(hold.ship)
                            && Math.abs(hold.pull - Holds.BOOTS_PULL * Holds.BOOTS_DRAW_SHARE) < 1.0E-9, "a Mech's boots reach 3.125 blocks and draw gently: " + mechFacts);
                    helper.assertTrue(Math.abs(Holds.bootsDraw(player) - 3.125) < 1.0E-6, "a Mech's boots reach two and a half times a Drone's 1.25 blocks: " + mechFacts);
                } catch (RuntimeException | Error failed) {
                    clean.run();
                    throw failed;
                }
                int[] landed = {-1};
                tick(helper, 0, 200, at -> {
                    if (landed[0] < 0) {
                        step(player);
                        Hold now = Holds.of(player);
                        if (now != null && now.grounded) {
                            landed[0] = at;
                        }
                    }
                }, () -> {
                    Holds.decide(player);
                    Hold end = Holds.of(player);
                    String facts = "landed at tick " + landed[0] + "; " + (end == null ? "not held, at " + player.position() : "boots " + end.boots + ", standing " + end.grounded
                            + ", pull " + end.pull + ", feet " + end.feet);
                    clean.run();
                    helper.assertTrue(landed[0] > 10, "the Mech was not drawn down gently onto the iron (free fall under the full pull takes 9 ticks): " + facts);
                    helper.assertTrue(end != null && end.boots && end.grounded && Math.abs(end.feet.y - top) < 0.02 && Math.abs(end.pull - Holds.BOOTS_PULL) < 1.0E-9,
                            "standing, the Mech is not held fully on the iron: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Plan step 4.2, the Mag Boots module: a Drone has no boots (it has the thruster switch like every body, since the owner's answer of
     * 2026-11-11, so the test switches it off itself); with the module in a utility mount it has boots, and is held to the world's iron
     * with its thrusters off; the hold costs the module's own share of the boots' energy, read from the stack's component and not from
     * the item; and with the module out again it is let go.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mag_boots")
    public static void aBootsModuleGivesADroneTheHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(334_600, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 4, 3))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            helper.runAfterDelay(3, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                try {
                    Bodies.store(player, Bodies.starter());
                    com.voidreclaimer.body.BodyData bare = Bodies.view(player).data();
                    com.voidreclaimer.body.BodyData.Mount mount = Bodies.view(player).mounts().stream()
                            .filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.UTILITY).findFirst().orElseThrow();
                    thrusters(player, true);
                    helper.assertTrue(com.voidreclaimer.flight.ThrusterFlight.switchedOff(player) && !com.voidreclaimer.flight.ThrusterFlight.hasBoots(player),
                            "a bare Drone has boots, or its thrusters did not switch off");
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "a bare Drone was held to iron");

                    Bodies.store(player, bare.withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.MAG_BOOTS.get())));
                    helper.assertTrue(com.voidreclaimer.flight.ThrusterFlight.switchedOff(player), "with the module in, the Drone's thrusters are no longer switched off");
                    helper.assertTrue(!com.voidreclaimer.flight.ThrusterFlight.isActive(player), "a Drone with its thrusters switched off still flies");
                    float before = player.getData(ModAttachments.ENERGY).energy();
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.boots && Holds.isWorld(hold.ship) && hold.up == Direction.UP, "the module's boots did not hold the Drone to iron");
                    float plain = before - player.getData(ModAttachments.ENERGY).energy();
                    helper.assertTrue(plain > 0f, "the module's boots used no energy");

                    // Any stack with the spec is Mag Boots, and its own factor sets the cost.
                    net.minecraft.world.item.ItemStack costly = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.LANDING_MODULE.get());
                    costly.set(com.voidreclaimer.registry.ModDataComponents.MODULE.get(),
                            com.voidreclaimer.api.body.ModuleStats.utility(1, 0.3f, new com.voidreclaimer.api.body.ModuleStats.MagBoots(4f)));
                    Bodies.store(player, bare.withModule(mount, costly));
                    before = player.getData(ModAttachments.ENERGY).energy();
                    Holds.decide(player);
                    float fourfold = before - player.getData(ModAttachments.ENERGY).energy();
                    helper.assertTrue(Holds.of(player) == hold, "a stack with the Mag Boots spec did not keep the hold");
                    helper.assertTrue(Math.abs(fourfold - 4f * plain) < 1e-4f, "a factor of 4 cost " + fourfold + " against " + plain);

                    thrusters(player, false);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "the module's boots held with the thrusters on");
                    thrusters(player, true);
                    player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    Holds.decide(player);
                    helper.assertTrue(Holds.isHeld(player), "the module's boots did not hold again");
                    Bodies.store(player, bare);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "a Drone was held with its module out");
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 2, 1))) {
                        space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            });
        });
    }

    /**
     * The boots hear every move of a tick when they ask whether the body jumped (the idea {@code t1123b-boots-jump-keep}, built on the
     * owner's answer of 2026-11-23). A player's client sends one move a tick and a server hitch bunches several into one, and each move
     * replaces the speed the one before told of: the jump is the first move's up speed, and moves after it that are slower hid it. A Mech
     * with its thrusters off on a block of iron: moves that rise no faster than {@link Holds#BOOTS_LET_GO} keep the hold; a move that
     * rises fast while its feet stay on the iron (it does not leave) is not counted in the next pass; and a jump's move followed by two
     * slower ones in the same tick lets the boots go.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mag_boots")
    public static void aJumpHeardEarlierInATickStillLetsTheBootsGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(339_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 4, 3))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            helper.runAfterDelay(3, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    thrusters(player, true);
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    boolean took = hold != null && hold.boots && Holds.isWorld(hold.ship) && hold.up == Direction.UP;
                    if (!took) {
                        helper.fail("the Mech's boots did not hold it to the iron");
                        return;
                    }
                    Vec3 stand = hold.feet;
                    // Slow moves only, two in a tick: the boots keep it.
                    claim(player, hold, stand.add(0.0, 0.02, 0.0), 0.1);
                    claim(player, hold, stand.add(0.0, 0.03, 0.0), 0.15);
                    Holds.decide(player);
                    boolean keptSlow = Holds.isHeld(player);
                    // A fast move that does not leave the iron (the feet do not rise): it stands, so it has not jumped, and it is
                    // not counted again in the next pass, where a slow move that has left the iron must not let it go.
                    claim(player, hold, stand, 0.42);
                    boolean stoodStill = Holds.isHeld(player) && hold.grounded;
                    Holds.decide(player);
                    boolean keptStanding = Holds.isHeld(player);
                    claim(player, hold, stand.add(0.0, 0.05, 0.0), 0.05);
                    boolean off = !hold.grounded;
                    Holds.decide(player);
                    boolean keptAfter = Holds.isHeld(player);
                    // The jump: its move, and two slower ones after it before the rule looks.
                    claim(player, hold, stand.add(0.0, 0.3, 0.0), 0.42);
                    claim(player, hold, stand.add(0.0, 0.5, 0.0), 0.3);
                    claim(player, hold, stand.add(0.0, 0.6, 0.0), 0.1);
                    boolean airborne = !hold.grounded;
                    Holds.decide(player);
                    boolean letGo = !Holds.isHeld(player);
                    String facts = "kept by slow moves " + keptSlow + ", standing " + stoodStill + "/" + keptStanding + ", off the iron " + off + "/" + keptAfter
                            + ", airborne after the jump " + airborne + ", let go " + letGo;
                    helper.assertTrue(keptSlow, "slow moves let the boots go: " + facts);
                    helper.assertTrue(stoodStill && keptStanding, "a fast move that did not leave the iron let the boots go: " + facts);
                    helper.assertTrue(off && keptAfter, "a slow move after a fast one that stood let the boots go: " + facts);
                    helper.assertTrue(airborne, "the jump's moves did not leave the iron: " + facts);
                    helper.assertTrue(letGo, "a jump heard before two slower moves in a tick did not let the boots go: " + facts);
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 2, 1))) {
                        space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            });
        });
    }

    /** One move of a held player's client: its feet where it says and its speed up the frame's up, as the client sends it each tick. */
    private static void claim(ServerPlayer player, Hold hold, Vec3 feet, double up) {
        Holds.acceptMove(player, new com.voidreclaimer.network.HeldMovePayload(hold.ship, hold.up, feet, new Vec3(0.0, up, 0.0)));
    }

    /**
     * The handover between a field and the boots (a known issue of the Mag Boots module, 2026-11-10): a Mech with its thrusters off on an
     * iron wall, which a Gravity Generator's plane field holds it to with east as its up, is held by the field, and its boots take no
     * energy. With the generator gone its boots keep that same hold, frame and face (a free body's boots take it only feet down), now
     * paying, and it still stands on the wall. With the generator back the field has it again, in the same hold, and the boots cost
     * nothing. It is never let go or taken again.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mag_boots")
    public static void aFieldHandsAMechToItsBootsAndTakesItBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_200, 230, 3_000);
        BlockPos corner = pos.offset(0, -2, -2);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(0, -2, -2), pos.offset(0, 2, 2))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            HeldWorldGameTests.generator(space, corner, Direction.EAST, com.voidreclaimer.space.GravityMode.PLANE, 6);
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.0, pos.getY() + 0.5, pos.getZ() + 0.5);
                player.addTag(TestEventListeners.COUNT_HOLD);
                Runnable clean = () -> {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    for (BlockPos at : BlockPos.betweenClosed(pos.offset(0, -2, -2), pos.offset(0, 2, 2))) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                };
                java.util.function.Supplier<String> facts = () -> {
                    Hold now = Holds.of(player);
                    return String.format(Locale.ROOT, "held %s, by its boots %s, in the world's frame %s, up %s, standing %s, at %s, entered %d and left %d times",
                            now != null, now != null && now.boots, now != null && Holds.isWorld(now.ship), now == null ? null : now.up, now != null && now.grounded,
                            player.position(), player.getPersistentData().getInt(TestEventListeners.ENTERS), player.getPersistentData().getInt(TestEventListeners.LEAVES));
                };
                orClean(clean, () -> {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    thrusters(player, true);
                });
                tick(helper, 0, 40, t -> step(player), () -> orClean(clean, () -> {
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && !hold.boots && Holds.isWorld(hold.ship) && hold.up == Direction.EAST && hold.grounded
                            && Math.abs(player.getX() - (pos.getX() + 1.0)) < 0.05, "the field did not stand the Mech on the wall: " + facts.get());
                    float before = energy(player);
                    Holds.decide(player);
                    helper.assertTrue(Holds.of(player) == hold && !hold.boots && energy(player) == before,
                            "in the field the boots held or paid: " + facts.get() + ", used " + (before - energy(player)));
                    // The generator goes; the wall stays whole and iron.
                    space.setBlock(corner, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    helper.runAfterDelay(10, () -> orClean(clean, () -> {
                        helper.assertTrue(com.voidreclaimer.space.GravityFields.at(space, player.position()).isEmpty(), "the field outlived its generator");
                        float paid = energy(player);
                        Holds.decide(player);
                        helper.assertTrue(Holds.of(player) == hold && hold.boots && Holds.isWorld(hold.ship) && hold.up == Direction.EAST,
                                "the boots did not keep the field's hold: " + facts.get());
                        helper.assertTrue(energy(player) < paid, "the boots held for nothing");
                        tick(helper, 0, 20, t -> step(player), () -> orClean(clean, () -> {
                            helper.assertTrue(Holds.of(player) == hold && hold.boots && hold.up == Direction.EAST && hold.grounded
                                    && Math.abs(player.getX() - (pos.getX() + 1.0)) < 0.05, "the boots did not keep the Mech standing on the wall: " + facts.get());
                            HeldWorldGameTests.generator(space, corner, Direction.EAST, com.voidreclaimer.space.GravityMode.PLANE, 6);
                            helper.runAfterDelay(5, () -> orClean(clean, () -> {
                                float back = energy(player);
                                Holds.decide(player);
                                helper.assertTrue(Holds.of(player) == hold && !hold.boots && hold.up == Direction.EAST && energy(player) == back,
                                        "the field did not take the Mech back from its boots: " + facts.get() + ", used " + (back - energy(player)));
                                helper.assertTrue(player.getPersistentData().getInt(TestEventListeners.ENTERS) == 1
                                        && player.getPersistentData().getInt(TestEventListeners.LEAVES) == 0, "the Mech was let go or taken again: " + facts.get());
                                clean.run();
                                helper.succeed();
                            }));
                        }));
                    }));
                }));
            });
        });
    }

    /**
     * The boots' own drain running a body into low power (the other half of that known issue): a Mech held to iron by its boots with
     * energy for three and a half ticks of them pays each tick, never below nothing; the tick its energy runs out it goes into low power,
     * still held that tick, and on the next its boots let it go, once. Without power they don't take it again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mag_boots")
    public static void bootsRunABodyIntoLowPowerAndLetItGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(338_400, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 4, 3))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            helper.runAfterDelay(3, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                player.addTag(TestEventListeners.COUNT_HOLD);
                try {
                    Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                    thrusters(player, true);
                    float cost = (float) (Config.BOOTS_ENERGY_COST.get() / 20.0) * com.voidreclaimer.flight.BootModules.costFactor(player);
                    helper.assertTrue(cost > 0f, "the boots cost nothing a tick");
                    EnergyData full = player.getData(ModAttachments.ENERGY);
                    Energy.update(player, new EnergyData(cost * 3.5f, full.capacity(), false), true);
                    StringBuilder ticks = new StringBuilder();
                    String expected = "";
                    for (int tick = 1; tick <= 8; tick++) {
                        Holds.decide(player);
                        EnergyData now = player.getData(ModAttachments.ENERGY);
                        ticks.append(Holds.isHeld(player) ? 'H' : '-').append(now.lowPower() ? 'L' : 'p').append(' ');
                        expected += tick <= 3 ? "Hp " : tick == 4 ? "HL " : "-L ";
                        helper.assertTrue(now.energy() >= 0f, "the boots ran the energy below nothing: " + now.energy());
                    }
                    String facts = String.format(Locale.ROOT, "held (H) and low power (L) by tick: %s; energy %.4f a tick %.4f, entered %d and left %d times", ticks,
                            player.getData(ModAttachments.ENERGY).energy(), cost, player.getPersistentData().getInt(TestEventListeners.ENTERS),
                            player.getPersistentData().getInt(TestEventListeners.LEAVES));
                    helper.assertTrue(ticks.toString().equals(expected), "the boots did not run the Mech into low power and let it go: " + facts);
                    helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == 0f, "low power with energy left: " + facts);
                    helper.assertTrue(player.getPersistentData().getInt(TestEventListeners.ENTERS) == 1 && player.getPersistentData().getInt(TestEventListeners.LEAVES) == 1,
                            "the Mech was not taken and let go once: " + facts);
                    helper.succeed();
                } finally {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    Holds.release(player);
                    TestPlayers.remove(player);
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            });
        });
    }

    /**
     * Off a deck (the owner's ask of 2026-11-19): a Drone with Mag Boots and its thrusters off walks east off an iron strip and drifts
     * on at the speed it stepped off with, with no drag over 20 ticks, until a wall ends the drift; one that steps off faster than a
     * sprint keeps {@code Drift.MOST_OWN} of it; switching its thrusters on ends a drift.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mag_boots")
    public static void aBodyThatWalksOffADeckWithItsThrustersOffDriftsOn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_800, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(20, 4, 3))) {
                space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
            }
            for (int x = 0; x < 3; x++) {
                space.setBlock(pos.east(x), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            helper.runAfterDelay(3, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                double baseSpeed = speed.getBaseValue();
                Runnable clean = () -> {
                    Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                    speed.setBaseValue(baseSpeed);
                    Holds.release(player);
                    com.voidreclaimer.space.hold.Drift.stop(player);
                    TestPlayers.remove(player);
                    for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, -4, -1), pos.offset(20, 3, 1))) {
                        space.setBlock(clear, Blocks.AIR.defaultBlockState(), 2);
                    }
                };
                orClean(clean, () -> {
                    Bodies.store(player, Bodies.starter());
                    com.voidreclaimer.body.BodyData bare = Bodies.view(player).data();
                    com.voidreclaimer.body.BodyData.Mount mount = Bodies.view(player).mounts().stream()
                            .filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.UTILITY).findFirst().orElseThrow();
                    Bodies.store(player, bare.withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.MAG_BOOTS.get())));
                    thrusters(player, true);
                    walkOff(helper, player, pos, clean, stepOff -> {
                        helper.assertTrue(com.voidreclaimer.space.hold.Drift.isDrifting(player), "a body let go off the deck with its thrusters off is not drifting");
                        Vec3 kept = player.getDeltaMovement();
                        helper.assertTrue(stepOff.length() < com.voidreclaimer.space.hold.Drift.MOST_OWN && stepOff.x > 0.05,
                                "the walk stepped off at " + stepOff + ": not a walk east under the cap");
                        helper.assertTrue(kept.distanceTo(stepOff) < 1.0E-9, "it was let go at " + kept + ", not the " + stepOff + " it stepped off at");
                        Vec3 from = player.position();
                        tick(helper, 0, 20, at -> orClean(clean, () -> helper.assertTrue(com.voidreclaimer.space.hold.Drift.travel(player),
                                "the drift ended on tick " + at + " in open space at " + player.position())), () -> orClean(clean, () -> {
                            helper.assertTrue(player.getDeltaMovement().distanceTo(kept) < 1.0E-9, "drag took the drift from " + kept + " to " + player.getDeltaMovement());
                            helper.assertTrue(player.position().distanceTo(from.add(kept.scale(20))) < 1.0E-6,
                                    "20 ticks of drift went from " + from + " to " + player.position() + ", not by " + kept.scale(20));
                            // A wall two blocks ahead of its front, as tall as its box: the drift ends there.
                            int wallX = net.minecraft.util.Mth.floor(player.getBoundingBox().maxX) + 2;
                            int wallBottom = net.minecraft.util.Mth.floor(player.getBoundingBox().minY) - 3;
                            int wallTop = net.minecraft.util.Mth.floor(player.getBoundingBox().maxY) + 1;
                            for (int y = wallBottom; y <= wallTop; y++) {
                                for (int z = pos.getZ() - 1; z <= pos.getZ() + 1; z++) {
                                    space.setBlock(new BlockPos(wallX, y, z), Blocks.STONE.defaultBlockState(), 3);
                                }
                            }
                            for (int at = 0; at < 60 && com.voidreclaimer.space.hold.Drift.travel(player); at++) {
                                // The drift moves it on until the wall stops it.
                            }
                            helper.assertTrue(!com.voidreclaimer.space.hold.Drift.isDrifting(player), "the drift went on through 60 ticks at a wall: " + player.position());
                            helper.assertTrue(player.getBoundingBox().maxX <= wallX + 1.0E-6 && player.getDeltaMovement().x == 0.0,
                                    "the wall at x " + wallX + " left the body at " + player.position() + " going " + player.getDeltaMovement());

                            // Faster than a sprint (a speed no walk has here, set for the test): it keeps the cap's worth, its way kept.
                            for (int y = wallBottom; y <= wallTop; y++) {
                                for (int z = pos.getZ() - 1; z <= pos.getZ() + 1; z++) {
                                    space.setBlock(new BlockPos(wallX, y, z), Blocks.AIR.defaultBlockState(), 2);
                                }
                            }
                            player.setDeltaMovement(Vec3.ZERO);
                            player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                            speed.setBaseValue(0.4);
                            walkOff(helper, player, pos, clean, fast -> {
                                helper.assertTrue(fast.length() > com.voidreclaimer.space.hold.Drift.MOST_OWN + 0.05, "the fast walk stepped off at only " + fast);
                                Vec3 capped = player.getDeltaMovement();
                                helper.assertTrue(Math.abs(capped.length() - com.voidreclaimer.space.hold.Drift.MOST_OWN) < 1.0E-9
                                        && capped.normalize().distanceTo(fast.normalize()) < 1.0E-9, "a step-off at " + fast + " drifts at " + capped);
                                thrusters(player, false);
                                helper.assertTrue(!com.voidreclaimer.space.hold.Drift.travel(player) && !com.voidreclaimer.space.hold.Drift.isDrifting(player),
                                        "the drift went on with the thrusters on");
                                clean.run();
                                helper.succeed();
                            });
                        }));
                    });
                });
            });
        });
    }

    /**
     * Holds {@code player}, standing on the iron at {@code pos} facing east, by its boots and walks it east a tick at a time until they
     * let it go; then gives {@code then} the speed in the world it had on its last tick held.
     */
    private static void walkOff(GameTestHelper helper, ServerPlayer player, BlockPos pos, Runnable clean, java.util.function.Consumer<Vec3> then) {
        player.setYRot(-90.0f);
        player.setYHeadRot(-90.0f);
        player.setXRot(0.0f);
        Holds.decide(player);
        helper.assertTrue(Holds.isHeld(player), "the Drone's boots did not hold it to the iron at " + player.position());
        player.zza = 1.0f;
        walkOn(helper, player, clean, then, Vec3.ZERO, 0);
    }

    private static void walkOn(GameTestHelper helper, ServerPlayer player, Runnable clean, java.util.function.Consumer<Vec3> then, Vec3 last, int at) {
        orClean(clean, () -> {
            // As step(), but a body let go stops here: from then on its client's travel is the drift's, not the server's vanilla one.
            Holds.decide(player);
            if (!Holds.isHeld(player)) {
                player.zza = 0.0f;
                then.accept(last);
                return;
            }
            helper.assertTrue(at < 120, "the boots still held the Drone after 120 ticks of walking east: " + player.position());
            // Vanilla's aiStep shrinks the walk key a little each tick; a held key is whole again on the next.
            player.zza = 1.0f;
            player.doTick();
            Holds.travel(player);
            Hold hold = Holds.of(player);
            Vec3 speed = hold != null ? hold.worldSpeed() : last;
            helper.runAfterDelay(1, () -> walkOn(helper, player, clean, then, speed, at + 1));
        });
    }

    private static float energy(ServerPlayer player) {
        return player.getData(ModAttachments.ENERGY).energy();
    }

    /** Runs {@code body}; if it throws, runs {@code clean} first and throws on. */
    /**
     * A body's drift is its own, not its twin's with the same id (drift-host-identity): an entity's {@code equals} compares its id, and a
     * singleplayer host's own client player has its server player's id, so a mark kept by {@code equals} was cleared by the other side's
     * {@code Drift.stop}. A player with its thrusters off is held at rest in the world's frame and let go, so it drifts; a mock player given
     * its id stands in for the host's client copy: it is not drifting, and stopping its drift leaves the first one's alone.
     */
    @GameTest(template = "empty", batch = "drift_twin")
    public static void aBodysDriftIsItsOwnNotItsTwinsWithTheSameId(GameTestHelper helper) {
        BlockPos pos = new BlockPos(347_400, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            Runnable clean = () -> {
                Holds.release(player);
                com.voidreclaimer.space.hold.Drift.stop(player);
                TestPlayers.remove(player);
            };
            orClean(clean, () -> {
                thrusters(player, true);
                player.setDeltaMovement(Vec3.ZERO);
                Holds.holdInWorld(player, Direction.UP, HeldDecks.PULL, player.position());
                Holds.release(player);
                helper.assertTrue(com.voidreclaimer.space.hold.Drift.isDrifting(player),
                        "a player with its thrusters off let go in zero-G is not drifting, so the test shows nothing");
                var twin = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                twin.setId(player.getId());
                helper.assertTrue(!com.voidreclaimer.space.hold.Drift.isDrifting(twin), "the twin with the player's id reads the player's drift mark");
                com.voidreclaimer.space.hold.Drift.stop(twin);
                helper.assertTrue(com.voidreclaimer.space.hold.Drift.isDrifting(player), "stopping the twin's drift ended the player's own");
                clean.run();
                helper.succeed();
            });
        });
    }

    private static void orClean(Runnable clean, Runnable body) {
        try {
            body.run();
        } catch (Throwable t) {
            clean.run();
            throw t;
        }
    }
}
