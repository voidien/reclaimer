package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Gravity Generator: its power, its redstone switch and its settings, and its field pulling bodies, mobs, items, XP and shells. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GravityGameTests {
    private GravityGameTests() {}

    private static GravityGeneratorBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
        return (GravityGeneratorBlockEntity) level.getBlockEntity(pos);
    }

    private static String readout(GravityGeneratorBlockEntity generator) {
        return ((TranslatableContents) generator.readout().getContents()).getKey();
    }

    /** With no energy it is dark; with some it lights, spends it at its rate, and goes dark again when it runs out. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aGravityGeneratorRunsOnPowerAndGoesDarkWithout(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            int use = generator.energyPerTick();
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!generator.isLit() && readout(generator).endsWith(".dark"), "a generator with no energy runs: " + readout(generator));
                generator.energy().receiveEnergy(use * 40, false);
                int given = generator.storedEnergy();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(generator.isLit() && readout(generator).endsWith(".on"), "it did not light on " + given + " FE");
                    helper.assertTrue(generator.storedEnergy() <= given - use * 5 && generator.storedEnergy() >= given - use * 12,
                            "it used " + (given - generator.storedEnergy()) + " FE in 10 ticks at " + use + " FE/t");
                    helper.runAfterDelay(40, () -> {
                        helper.assertTrue(!generator.isLit(), "it still runs with " + generator.storedEnergy() + " FE left");
                        level.removeBlock(pos, false);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A redstone signal switches a running generator off, and it comes back when the signal goes. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void redstoneSwitchesAGravityGeneratorOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isLit(), "it did not light with a full buffer");
                level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(generator.isPowered() && !generator.isLit(), "a signal left it on: powered " + generator.isPowered());
                    helper.assertTrue(readout(generator).endsWith(".switched_off"), "the readout says " + readout(generator));
                    int held = generator.storedEnergy();
                    helper.runAfterDelay(10, () -> {
                        helper.assertTrue(generator.storedEnergy() == held, "switched off, it still used energy: " + held + " then " + generator.storedEnergy());
                        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                        helper.runAfterDelay(5, () -> {
                            helper.assertTrue(!generator.isPowered() && generator.isLit(), "it did not come back on when the signal went");
                            level.removeBlock(pos, false);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** It goes on the face it is placed against; a click sets nothing by itself, a wrench swaps its mode, and a bigger field costs more. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGravityGeneratorIsSetByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            ItemStack item = new ItemStack(ModItems.GRAVITY_GENERATOR.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            BlockHitResult onWall = new BlockHitResult(Vec3.atCenterOf(pos.west()).add(0.5, 0, 0), Direction.EAST, pos.west(), false);
            BlockState placed = ModBlocks.GRAVITY_GENERATOR.get().getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, item, onWall));
            helper.assertTrue(placed != null && placed.getValue(GravityGeneratorBlock.FACING) == Direction.EAST,
                    "placed against a wall's east face it faces " + (placed == null ? null : placed.getValue(GravityGeneratorBlock.FACING)));

            GravityGeneratorBlockEntity generator = place(level, pos);
            helper.assertTrue(generator.mode() == GravityMode.PLANE && generator.radius() == GravityGeneratorBlockEntity.DEFAULT_RADIUS && generator.strength() == 1.0,
                    "a new generator is " + generator.mode() + ", radius " + generator.radius() + ", strength " + generator.strength());
            int small = generator.energyPerTick();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            // A click, sneaking or not, opens the screen and sets nothing (the screen's own test is aScreenSetsTheGenerator).
            for (boolean sneaking : new boolean[] {true, false}) {
                player.setShiftKeyDown(sneaking);
                level.getBlockState(pos).useWithoutItem(level, player, hit);
                helper.assertTrue(generator.radius() == GravityGeneratorBlockEntity.DEFAULT_RADIUS, "a click changed the radius to " + generator.radius());
                player.closeContainer();
            }
            generator.setRadius(24);
            helper.assertTrue(generator.energyPerTick() > small, "a bigger field costs " + generator.energyPerTick() + " FE/t, a smaller " + small);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
            // The whole click, as the game gives it: the block is asked before the wrench is.
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(generator.mode() == GravityMode.POINT && player.containerMenu == player.inventoryMenu,
                    "a wrench left the mode " + generator.mode() + ", a screen open: " + (player.containerMenu != player.inventoryMenu));
            helper.assertTrue(level.getBlockState(pos).getValue(GravityGeneratorBlock.FACING) == Direction.UP, "a wrench turned the block");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** Its mode, radius and strength last through a save, and reach the client, which moves its own player by them. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGravityGeneratorKeepsItsSettings(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.setMode(GravityMode.POINT);
            int radius = generator.setRadius(40);
            double strength = generator.setStrength(0.5);
            generator.energy().receiveEnergy(1234, false);
            helper.assertTrue(radius == 40 && strength == 0.5, "set to radius " + radius + ", strength " + strength);
            helper.assertTrue(generator.setRadius(10_000) == GravityGeneratorBlockEntity.maxRadius() && generator.setStrength(-7) == -1.0 && generator.setStrength(7) == 1.0,
                    "out-of-range settings were kept: radius " + generator.radius() + ", strength " + generator.strength());
            generator.setRadius(40);
            generator.setStrength(0.5);
            BlockState state = level.getBlockState(pos);
            for (var tag : java.util.List.of(generator.saveWithoutMetadata(level.registryAccess()), generator.getUpdateTag(level.registryAccess()))) {
                GravityGeneratorBlockEntity again = new GravityGeneratorBlockEntity(pos, state);
                again.loadWithComponents(tag, level.registryAccess());
                helper.assertTrue(again.mode() == GravityMode.POINT && again.radius() == 40 && again.strength() == 0.5 && again.storedEnergy() == 1234,
                        "a copy read " + again.mode() + ", radius " + again.radius() + ", strength " + again.strength() + ", " + again.storedEnergy() + " FE from " + tag);
            }
            net.minecraft.nbt.CompoundTag odd = generator.saveWithoutMetadata(level.registryAccess());
            odd.putString("mode", "sideways");
            GravityGeneratorBlockEntity unknown = new GravityGeneratorBlockEntity(pos, state);
            unknown.loadWithComponents(odd, level.registryAccess());
            helper.assertTrue(unknown.mode() == GravityMode.PLANE && unknown.radius() == 40, "an unknown saved mode read as " + unknown.mode());
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** Clears a cube of {@code radius} around {@code centre}, blocks and every entity but players, so a run left over decides nothing. */
    private static void clear(ServerLevel level, BlockPos centre, int radius) {
        for (BlockPos at : BlockPos.betweenClosed(centre.offset(-radius, -radius, -radius), centre.offset(radius, radius, radius))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(centre).inflate(radius);
        level.getEntities((net.minecraft.world.entity.Entity) null, box, entity -> !(entity instanceof net.minecraft.world.entity.player.Player))
                .forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static GravityGeneratorBlockEntity running(ServerLevel level, BlockPos pos, Direction facing, GravityMode mode, int radius, double strength) {
        level.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.FACING, facing), 3);
        GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) level.getBlockEntity(pos);
        generator.setMode(mode);
        generator.setRadius(radius);
        generator.setStrength(strength);
        generator.energy().receiveEnergy(generator.energyCapacity(), false);
        return generator;
    }

    private static <T extends net.minecraft.world.entity.Entity> T add(ServerLevel level, T entity, double x, double y, double z) {
        entity.moveTo(x, y, z, 0f, 0f);
        // A mob with goals wanders and jumps, onto a step or up in the air just as a test looks (it failed CI that way): without them it
        // still falls and is pushed, but stays where the pull puts it. NoAI would stop it moving at all.
        if (entity instanceof net.minecraft.world.entity.Mob mob) {
            mob.goalSelector.removeAllGoals(goal -> true);
        }
        level.addFreshEntity(entity);
        return entity;
    }

    private static double gravity(net.minecraft.world.entity.LivingEntity living) {
        return living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
    }

    /**
     * Sand placed in deep space with no field over it stays where it is, since {@code FallingBlockMixin} cancels the one tick it is given
     * and {@code HeldFalling} notes it; a Gravity Generator that lights under it afterwards gives the tick back, and the sand falls onto
     * the floor.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "gravity_holding_off")
    public static void aHeldSandFallsWhenAGeneratorLightsUnderIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(293_400, 80, 0);
        com.voidreclaimer.Config.HOLD_BODIES.set(false);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            // In the generator's own chunk, as the floor test's sand is (a chunk next to it may not tick blocks yet on a fresh world).
            BlockPos sand = pos.offset(2, 3, 2);
            level.setBlock(sand, Blocks.SAND.defaultBlockState(), 3);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(level.getBlockState(sand).is(Blocks.SAND), "sand fell with no field over it: " + level.getBlockState(sand));
                helper.assertTrue(com.voidreclaimer.space.HeldFalling.holds(level, sand), "the held sand was not noted");
                GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 8, 0.5);
                helper.runAfterDelay(70, () -> {
                    helper.assertTrue(generator.isLit(), "the generator is dark with " + generator.storedEnergy() + " FE");
                    helper.assertTrue(level.getBlockState(sand.below(3)).is(Blocks.SAND) && level.getBlockState(sand).isAir(),
                            "the sand did not fall once the field lit: " + level.getBlockState(sand.below(3)) + " on the floor, "
                                    + level.getBlockState(sand) + " where it was");
                    helper.assertTrue(!com.voidreclaimer.space.HeldFalling.holds(level, sand), "the fallen sand is still noted as held");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Scaffolding let loose in deep space with nothing under it is put back where it starts ({@code HeldFalling}, zero-g-falling-entity,
     * 2026-11-28) and noted, its tick cleared; a Gravity Generator that lights under it afterwards gives the tick back, and the scaffolding
     * falls onto the floor as a held sand does (loose-block-falls-in-field, 2026-11-28: it stayed up until something next changed beside it).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "gravity_holding_off")
    public static void aLooseScaffoldingFallsWhenAGeneratorLightsUnderIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(294_200, 80, 0);
        com.voidreclaimer.Config.HOLD_BODIES.set(false);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            // In the generator's own chunk, as the sand test's sand is; with nothing under it, its first tick lets it go as an entity.
            BlockPos scaffolding = pos.offset(2, 3, 2);
            level.setBlock(scaffolding, Blocks.SCAFFOLDING.defaultBlockState(), 3);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(level.getBlockState(scaffolding).is(Blocks.SCAFFOLDING),
                        "the scaffolding was not put back with no field over it: " + level.getBlockState(scaffolding));
                helper.assertTrue(com.voidreclaimer.space.HeldFalling.holds(level, scaffolding), "the scaffolding put back was not noted");
                GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 8, 0.5);
                helper.runAfterDelay(70, () -> {
                    helper.assertTrue(generator.isLit(), "the generator is dark with " + generator.storedEnergy() + " FE");
                    helper.assertTrue(level.getBlockState(scaffolding.below(3)).is(Blocks.SCAFFOLDING) && level.getBlockState(scaffolding).isAir(),
                            "the scaffolding did not fall once the field lit: " + level.getBlockState(scaffolding.below(3)) + " on the floor, "
                                    + level.getBlockState(scaffolding) + " where it was");
                    helper.assertTrue(!com.voidreclaimer.space.HeldFalling.holds(level, scaffolding), "the fallen scaffolding is still noted");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A stalactite whose roof goes in deep space stays where it hangs ({@code PointedDripstoneMixin}) and is noted by
     * {@code HeldFalling}; a Gravity Generator that lights under it afterwards gives its tick back and it falls, as held sand does.
     * One that hangs from a roof under the same field is left alone, and so is a held one whose roof was put back before the field lit.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "gravity_holding_off")
    public static void aHeldStalactiteFallsWhenAGeneratorLightsUnderIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(293_800, 80, 0);
        com.voidreclaimer.Config.HOLD_BODIES.set(false);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            BlockState tip = Blocks.POINTED_DRIPSTONE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN);
            // Both in the generator's own chunk, as the sand test's sand is.
            BlockPos loose = pos.offset(2, 3, 2);
            BlockPos hanging = pos.offset(2, 3, 0);
            level.setBlock(loose.above(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(hanging.above(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(loose, tip, 3);
            level.setBlock(hanging, tip, 3);
            BlockPos roofedAgain = pos.offset(0, 3, 2);
            level.setBlock(roofedAgain.above(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(roofedAgain, tip, 3);
            level.setBlock(roofedAgain.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(loose.above(), Blocks.AIR.defaultBlockState(), 3);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(level.getBlockState(loose).is(Blocks.POINTED_DRIPSTONE), "the stalactite fell with no field over it: " + level.getBlockState(loose));
                helper.assertTrue(com.voidreclaimer.space.HeldFalling.holds(level, loose), "the held stalactite was not noted");
                helper.assertTrue(com.voidreclaimer.space.HeldFalling.holds(level, roofedAgain), "the second held stalactite was not noted");
                level.setBlock(roofedAgain.above(), Blocks.STONE.defaultBlockState(), 3);
                GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 8, 0.5);
                helper.runAfterDelay(70, () -> {
                    helper.assertTrue(generator.isLit(), "the generator is dark with " + generator.storedEnergy() + " FE");
                    helper.assertTrue(level.getBlockState(loose).isAir(), "the stalactite did not fall once the field lit: " + level.getBlockState(loose));
                    helper.assertTrue(!com.voidreclaimer.space.HeldFalling.holds(level, loose), "the fallen stalactite is still noted as held");
                    helper.assertTrue(level.getBlockState(hanging).is(Blocks.POINTED_DRIPSTONE), "the stalactite that hangs from its roof went too: " + level.getBlockState(hanging));
                    helper.assertTrue(level.getBlockState(roofedAgain).is(Blocks.POINTED_DRIPSTONE), "the held stalactite whose roof was put back fell: " + level.getBlockState(roofedAgain));
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A plane field on a floor at half strength: a pig, a dropped item and a parked shell come down onto the floor, the pig with half of
     * normal gravity, and a body standing there weighs half too. Switched off by redstone, the pull goes and they float again. With
     * config {@code gravity.holdBodies} off: with it on, the field holds them in the world's frame instead ({@code HeldWorldGameTests}).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "gravity_holding_off")
    public static void aFloorFieldBringsThingsDownAndLetsGoWhenOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_000, 80, 0);
        com.voidreclaimer.Config.HOLD_BODIES.set(false);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 8, 0.5);
            double floor = pos.getY();
            var pig = add(level, net.minecraft.world.entity.EntityType.PIG.create(level), pos.getX() + 2.5, floor + 3, pos.getZ() + 0.5);
            var item = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() - 2.5, floor + 2, pos.getZ() + 0.5);
            item.setDeltaMovement(Vec3.ZERO);
            // In the generator's own chunk, the one this test waited for: two blocks north it stood in the next chunk, which ticks blocks
            // only once its own neighbours are in, and on a fresh world under a full run its fall was never ticked (full CI, 2026-11-10).
            BlockPos sand = pos.offset(2, 3, 2);
            helper.assertTrue(sand.getX() >> 4 == pos.getX() >> 4 && sand.getZ() >> 4 == pos.getZ() >> 4, "the sand is outside the chunk the test waited for");
            // Placed once the field covers its spot, not in the tick the generator is: FallingBlockMixin cancels a sand's tick while its spot is
            // zero-G, and placing sand schedules the one tick it gets, so sand whose tick ran before the generator lit never fell and nothing
            // ticked it again (full CI, 2026-11-10, and again 2026-11-16 on 6e8deab4b with the fix above in). One delayed step, not
            // onEachTick: that schedules a callback for every tick up to the timeout at once, which a GameTest's own scheduled callback may
            // not do (the test server crashed in GameTestInfo.tickInternal's iteration).
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(!com.voidreclaimer.space.ZeroGravity.isZeroG(level, sand),
                        "the field does not cover the sand's spot after 10 ticks, the generator is " + (generator.isLit() ? "lit" : "dark"));
                level.setBlock(sand, Blocks.SAND.defaultBlockState(), 3);
            });
            var shell = com.voidreclaimer.link.BodyHost.spawn(level, new Vec3(pos.getX() + 0.5, floor + 3, pos.getZ() + 2.5),
                    com.voidreclaimer.link.HostRole.SHELL, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), null);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(generator.isLit(), "the generator is dark with " + generator.storedEnergy() + " FE");
                helper.assertTrue(pig.onGround() && Math.abs(pig.getY() - floor) < 0.05, "the pig floats at " + pig.position() + ", on ground " + pig.onGround());
                helper.assertTrue(Math.abs(gravity(pig) - 0.04) < 1.0E-6, "the pig's gravity is " + gravity(pig) + " in a half-strength field");
                helper.assertTrue(Math.abs(item.getY() - floor) < 0.1, "the item floats at " + item.position());
                helper.assertTrue(shell.getY() < floor + 0.5, "the shell floats at " + shell.position());
                helper.assertTrue(level.getBlockState(sand.below(3)).is(Blocks.SAND) && level.getBlockState(sand).isAir(),
                        "sand above the floor did not fall onto it: " + level.getBlockState(sand.below(3)) + " on the floor, " + level.getBlockState(sand) + " where it was");
                helper.assertTrue(!com.voidreclaimer.space.ZeroGravity.isZeroG(level, pig.blockPosition()), "it is still zero-G over the floor");
                helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(level, pos.offset(0, -3, 0)), "the deck under the floor has gravity too");

                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() - 2.5, floor, pos.getZ() - 2.5);
                com.voidreclaimer.space.ZeroGravity.update(player);
                double weight = com.voidreclaimer.flight.ThrusterFlight.weight(player);
                double expected = 0.04 * com.voidreclaimer.Config.HOVER_WEIGHT_FACTOR.get();
                helper.assertTrue(Math.abs(gravity(player) - 0.04) < 1.0E-6 && Math.abs(weight - expected) < 1.0E-9,
                        "a body on the floor has gravity " + gravity(player) + " and weighs " + weight + ", not " + expected);
                helper.assertTrue(com.voidreclaimer.flight.ThrusterFlight.down(player).distanceTo(new Vec3(0, -1, 0)) < 1.0E-9,
                        "its weight pulls " + com.voidreclaimer.flight.ThrusterFlight.down(player));
                helper.assertTrue(com.voidreclaimer.flight.ThrusterFlight.canHover(player), "a body with thrust does not hover in the field");

                level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.runAfterDelay(5, () -> {
                    com.voidreclaimer.space.ZeroGravity.update(player);
                    helper.assertTrue(gravity(pig) == 0.0 && gravity(player) == 0.0, "switched off, the pig's gravity is " + gravity(pig) + ", the body's " + gravity(player));
                    helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(level, pig.blockPosition()), "switched off, it is not zero-G");
                    helper.assertTrue(com.voidreclaimer.flight.ThrusterFlight.weight(player) == 0.0, "switched off, the body weighs " + com.voidreclaimer.flight.ThrusterFlight.weight(player));
                    com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                    pig.discard();
                    item.discard();
                    shell.discard();
                    clear(level, pos, 8);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A plane field on a wall: a pig is held against the wall, not stood up, so its own gravity stays off and it does not fall; a body
     * there flies on its thrusters with its weight pulling at the wall.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWallFieldHoldsThingsToTheWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, -3, -3), pos.offset(-1, 5, 3))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.EAST, GravityMode.PLANE, 8, 1.0);
            double wall = pos.getX();
            var pig = add(level, net.minecraft.world.entity.EntityType.PIG.create(level), wall + 3.5, pos.getY() + 3, pos.getZ() + 0.5);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(generator.isLit(), "the generator is dark");
                helper.assertTrue(pig.getX() < wall + 1.0, "the pig was not pulled to the wall: " + pig.position());
                helper.assertTrue(Math.abs(pig.getY() - (pos.getY() + 3)) < 0.5, "the pig fell from " + (pos.getY() + 3) + " to " + pig.getY());
                helper.assertTrue(gravity(pig) == 0.0, "a pig on a wall has gravity " + gravity(pig));

                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, wall + 3.5, pos.getY() + 3, pos.getZ() - 1.5);
                com.voidreclaimer.space.ZeroGravity.update(player);
                helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(level, player.blockPosition()) && gravity(player) == 0.0,
                        "by the wall a body has gravity " + gravity(player));
                helper.assertTrue(com.voidreclaimer.flight.ThrusterFlight.isActive(player), "by the wall a body is not on thrusters");
                Vec3 down = com.voidreclaimer.flight.ThrusterFlight.down(player);
                helper.assertTrue(down.distanceTo(new Vec3(-1, 0, 0)) < 1.0E-9 && com.voidreclaimer.flight.ThrusterFlight.weight(player) > 0.0,
                        "its weight pulls " + down + " at " + com.voidreclaimer.flight.ThrusterFlight.weight(player));
                pig.discard();
                clear(level, pos, 8);
                helper.succeed();
            });
        });
    }

    /**
     * A Landing Module brakes a fall toward a wall in a wall field, along the field's own down (held bodies, plan step 2.9): the speed
     * toward the wall is held, the speed along the wall is left alone, and with no module nothing is held.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLandingModuleBrakesAFallTowardAWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(292_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, -3, -3), pos.offset(-1, 5, 3))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.EAST, GravityMode.PLANE, 8, 1.0);
            double wall = pos.getX();
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(generator.isLit(), "the generator is dark");
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, wall + 3.5, pos.getY() + 3, pos.getZ() - 1.5);
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.starter());
                com.voidreclaimer.space.ZeroGravity.update(player);
                double weight = com.voidreclaimer.flight.ThrusterFlight.weight(player);
                helper.assertTrue(weight > 0.0, "by the wall a body has no weight");
                double top = 1.0;
                Vec3 falling = new Vec3(-top, 0.25, 0.0);
                Vec3 free = com.voidreclaimer.flight.Landers.brake(player, falling, top, weight);
                helper.assertTrue(free.distanceTo(falling) < 1.0E-9, "a body with no module was braked to " + free);

                var view = com.voidreclaimer.body.Bodies.view(player);
                var mount = view.mounts().stream().filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.UTILITY).findFirst().orElseThrow();
                com.voidreclaimer.body.Bodies.store(player, view.data().withModule(mount, new ItemStack(ModItems.LANDING_MODULE.get())));
                Vec3 held = com.voidreclaimer.flight.Landers.brake(player, falling, top, weight);
                VoidReclaimer.LOGGER.info("LANDER wall: {} became {}", falling, held);
                helper.assertTrue(-held.x < top - 0.5, "the fall toward the wall stayed at " + -held.x);
                helper.assertTrue(Math.abs(held.y - falling.y) < 1.0E-9 && Math.abs(held.z) < 1.0E-9, "the speed along the wall changed: " + held);
                TestPlayers.remove(player);
                clear(level, pos, 8);
                helper.succeed();
            });
        });
    }

    /** A point field pulls an item and an XP orb in toward the generator from either side, and leaves alone what is outside it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPointFieldPullsItemsAndXpInward(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            running(level, pos, Direction.UP, GravityMode.POINT, 8, 1.0);
            var item = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 5.5, pos.getY() + 0.25, pos.getZ() + 0.5);
            var orb = add(level, new net.minecraft.world.entity.ExperienceOrb(level, 0, 0, 0, 5), pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() - 4.5);
            var far = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() - 11.5, pos.getY() + 0.25, pos.getZ() + 0.5);
            for (var entity : java.util.List.of(item, orb, far)) {
                entity.setDeltaMovement(Vec3.ZERO);
            }
            Vec3 farStart = far.position();
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(item.getX() < pos.getX() + 4.0, "the item was not pulled in from the east: " + item.position());
                helper.assertTrue(orb.getZ() > pos.getZ() - 3.0, "the orb was not pulled in from the north: " + orb.position());
                helper.assertTrue(far.position().distanceTo(farStart) < 0.01, "an item outside the field moved from " + farStart + " to " + far.position());
                for (var entity : java.util.List.of(item, orb, far)) {
                    entity.discard();
                }
                clear(level, pos, 14);
                helper.succeed();
            });
        });
    }

    /**
     * The owner's answer of 2026-11-10: a Dense Core placed anywhere makes a small field of its own, for no power: it pulls toward the
     * block at {@code gravity.denseCoreStrength} out to {@code gravity.denseCoreRadius}, an item drifts in, and the field goes with the block.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDenseCoreMakesASmallFieldOfItsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_800, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            double radius = com.voidreclaimer.Config.DENSE_CORE_RADIUS.get();
            double strength = com.voidreclaimer.Config.DENSE_CORE_STRENGTH.get() * com.voidreclaimer.space.GravityField.NORMAL;
            Vec3 inside = Vec3.atCenterOf(pos).add(radius - 1.0, 0.0, 0.0);
            Vec3 outside = Vec3.atCenterOf(pos).add(radius + 1.0, 0.0, 0.0);
            helper.assertTrue(com.voidreclaimer.space.GravityFields.pull(level, inside).lengthSqr() == 0.0, "something pulls at " + inside + " before the Dense Core stands");
            level.setBlock(pos, ModBlocks.DENSE_CORE.get().defaultBlockState(), 3);
            helper.assertTrue(level.getBlockEntity(pos) instanceof com.voidreclaimer.asteroid.DenseCoreBlockEntity, "a Dense Core has no block entity");
            // A new block entity is loaded, and so listed, on the level's next tick.
            helper.runAfterDelay(2, () -> {
            Vec3 pull = com.voidreclaimer.space.GravityFields.pull(level, inside);
            helper.assertTrue(pull.distanceTo(new Vec3(-strength, 0.0, 0.0)) < 1.0E-9, "a block inside its reach a Dense Core pulls " + pull + ", not " + strength + " to it");
            helper.assertTrue(com.voidreclaimer.space.GravityFields.pull(level, outside).lengthSqr() == 0.0, "past its reach a Dense Core pulls " + com.voidreclaimer.space.GravityFields.pull(level, outside));
            var item = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 5.5, pos.getY() + 0.25, pos.getZ() + 0.5);
            item.setDeltaMovement(Vec3.ZERO);
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(item.getX() < pos.getX() + 4.5, "the item was not drawn in to the Dense Core: " + item.position());
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(com.voidreclaimer.space.GravityFields.pull(level, inside).lengthSqr() == 0.0, "the field stayed after its Dense Core was taken");
                item.discard();
                clear(level, pos, 14);
                helper.succeed();
            });
            });
        });
    }

    /**
     * i084, gravity sync PR 1: a player is sent the placed fields whose reach comes within {@code GravitySync.NEAR} of it, once while they
     * stay the same, and one empty list on coming with none near (PR 2); one it was sent is kept {@code GravitySync.KEEP} blocks further, and past that it is sent an empty list.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerIsSentTheFieldsNearItWhenTheyChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(341_600, 230, 7_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            double radius = com.voidreclaimer.Config.DENSE_CORE_RADIUS.get();
            double near = com.voidreclaimer.space.GravitySync.NEAR;
            double keep = com.voidreclaimer.space.GravitySync.KEEP;
            Vec3 core = Vec3.atCenterOf(pos);
            // Within NEAR of the field's reach but past NEAR from its source, so a field sent by its source's distance alone is not; then
            // just past NEAR of its reach, where one already sent is kept; then past KEEP too.
            java.util.List<Vec3> spots = java.util.List.of(core.add(radius + near - 4.0, -0.5, 0.0), core.add(radius + near + 4.0, -0.5, 0.0),
                    core.add(radius + near + keep + 4.0, -0.5, 0.0));
            var player = TestPlayers.survivalInDeepSpace(helper, spots.get(0).x, spots.get(0).y, spots.get(0).z);
            var told = TestPlayers.record(player, com.voidreclaimer.network.GravityFieldsPayload.TYPE);
            Runnable clean = () -> {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            };
            java.util.function.BiConsumer<Boolean, String> check = (ok, message) -> {
                if (!ok) {
                    clean.run();
                    helper.fail(message);
                }
            };
            helper.runAfterDelay(2, () -> {
                // Gravity sync PR 2: a player is sent the list once on coming, even with no field near, so its game goes by the server's.
                check.accept(told.count(com.voidreclaimer.network.GravityFieldsPayload.class) == 1 && told.all(com.voidreclaimer.network.GravityFieldsPayload.class).get(0).fields().isEmpty(),
                        "a player come where no field reaches was not sent one empty list: " + told);
                level.setBlock(pos, ModBlocks.DENSE_CORE.get().defaultBlockState(), 3);
                helper.runAfterDelay(10, () -> {
                    var fields = com.voidreclaimer.space.GravityFields.fields(level);
                    var server = fields.stream().filter(field -> field.localCentre().equals(core)).toList();
                    // A generated rock's Dense Core near the spots would add sends of its own: say so rather than miscount.
                    var strays = fields.stream().filter(field -> !field.localCentre().equals(core)
                            && spots.stream().anyMatch(spot -> field.centre().distanceTo(spot) <= field.radius() + near + keep)).toList();
                    check.accept(strays.isEmpty(), "another source is in reach of the test's spots: " + strays);
                    check.accept(server.size() == 1, "the server has no field of the Dense Core: " + fields);
                    check.accept(told.count(com.voidreclaimer.network.GravityFieldsPayload.class) == 2, "the player was sent " + (told.count(com.voidreclaimer.network.GravityFieldsPayload.class) - 1) + " lists in 10 ticks of the field, not one: " + told);
                    var sent = told.all(com.voidreclaimer.network.GravityFieldsPayload.class).get(1).fields();
                    check.accept(sent.equals(java.util.List.of(com.voidreclaimer.space.GravitySync.Sent.of(server.get(0)))) && sent.get(0).ship().isEmpty(),
                            "the player was sent " + sent + " for the Dense Core's field " + server.get(0));
                    player.teleportTo(spots.get(1).x, spots.get(1).y, spots.get(1).z);
                    helper.runAfterDelay(5, () -> {
                        check.accept(told.count(com.voidreclaimer.network.GravityFieldsPayload.class) == 2, "a player 4 blocks past NEAR of the field it was sent was sent " + told.all(com.voidreclaimer.network.GravityFieldsPayload.class).subList(2, told.count(com.voidreclaimer.network.GravityFieldsPayload.class))
                                + ": it keeps the field KEEP blocks further");
                        player.teleportTo(spots.get(2).x, spots.get(2).y, spots.get(2).z);
                        helper.runAfterDelay(5, () -> {
                            clean.run();
                            helper.assertTrue(told.count(com.voidreclaimer.network.GravityFieldsPayload.class) == 3 && told.all(com.voidreclaimer.network.GravityFieldsPayload.class).get(2).fields().isEmpty(),
                                    "a player gone past KEEP too was not sent an empty list: " + told);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * The senders' memory of what each player was told ({@code network/PlayerCache}, i112 and n1119i-near-sender): a player who logs out is
     * forgotten by both the gravity and the spin sender, so one who comes back is sent both again (its game forgot them as it left), and the
     * server's stop empties it. The stop's listener empties every sender's memory, so the test has a batch of its own, with nothing beside it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "player_cache")
    public static void aPlayerWhoLogsOutIsSentTheFieldsAndSpinsAgainAndTheServersStopForgetsThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(342_500, 230, 7_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<?>[] types = {com.voidreclaimer.network.GravityFieldsPayload.TYPE,
                    com.voidreclaimer.network.ShipSpinsPayload.TYPE};
            ServerPlayer first = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            java.util.UUID id = first.getUUID();
            var sent = TestPlayers.record(first, types);
            ServerPlayer[] there = {first};
            Runnable clean = () -> TestPlayers.remove(there[0]);
            helper.runAfterDelay(3, () -> {
                try {
                    helper.assertTrue(sends(sent, types[0]) == 1 && sends(sent, types[1]) == 1, "a player come was not sent one list of fields and one of spins: " + sent);
                    helper.assertTrue(com.voidreclaimer.space.GravitySync.told(id).isPresent(), "the gravity sender kept nothing of a player it sent");
                    TestPlayers.remove(first);
                    helper.assertTrue(com.voidreclaimer.space.GravitySync.told(id).isEmpty(), "a player who logged out is still remembered by the gravity sender");
                } catch (RuntimeException e) {
                    clean.run();
                    throw e;
                }
                var again = TestPlayers.record(id, types);
                there[0] = TestPlayers.joinAs(helper, id);
                helper.runAfterDelay(3, () -> {
                    try {
                        helper.assertTrue(sends(again, types[0]) == 1 && sends(again, types[1]) == 1,
                                "a player who came back was not sent one list of fields and one of spins again: " + again);
                        helper.assertTrue(com.voidreclaimer.space.GravitySync.told(id).isPresent(), "the gravity sender kept nothing of the player come back");
                        // The server's stop, as the warm runs call it: the memory is empty at once, before the next tick sends again.
                        var stop = com.voidreclaimer.network.PlayerCache.class.getDeclaredMethod("onServerStopped",
                                net.neoforged.neoforge.event.server.ServerStoppedEvent.class);
                        stop.setAccessible(true);
                        stop.invoke(null, new net.neoforged.neoforge.event.server.ServerStoppedEvent(helper.getLevel().getServer()));
                        helper.assertTrue(com.voidreclaimer.space.GravitySync.told(id).isEmpty(), "the server's stop left the gravity sender remembering a player");
                    } catch (ReflectiveOperationException e) {
                        clean.run();
                        helper.fail("the server's stop could not be called: " + e);
                        return;
                    } catch (RuntimeException e) {
                        clean.run();
                        throw e;
                    }
                    clean.run();
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The black-hole senders' memory ({@code network/PlayerCache}, i112): the sight, the near watch and the list of known black holes each tell
     * a player once, and tell it again when it comes back from a logout, as its game forgot them as it left. (The Gravimeter tells a player with
     * no reading nothing and the Edge tells nothing, so neither shows here.) A batch of its own, so no other test's stop empties the memory
     * in the middle of it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "player_cache_blackhole")
    public static void aPlayerWhoLogsOutIsToldWhatItSeesOfBlackHolesAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(342_600, 230, 7_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<?>[] types = {com.voidreclaimer.network.BlackHoleSightPayload.TYPE,
                    com.voidreclaimer.network.BlackHoleNearPayload.TYPE, com.voidreclaimer.network.KnownBlackHolesPayload.TYPE};
            ServerPlayer first = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            java.util.UUID id = first.getUUID();
            var sent = TestPlayers.record(first, types);
            ServerPlayer[] there = {first};
            Runnable clean = () -> TestPlayers.remove(there[0]);
            // The senders look once every 20 ticks: 22 ticks hold one look, and a second finds nothing changed.
            helper.runAfterDelay(22, () -> {
                try {
                    for (var type : types) {
                        helper.assertTrue(sends(sent, type) == 1, "a player come was told " + sends(sent, type) + " of " + type.id() + ", not one: " + sent);
                    }
                    TestPlayers.remove(first);
                } catch (RuntimeException e) {
                    clean.run();
                    throw e;
                }
                var again = TestPlayers.record(id, types);
                there[0] = TestPlayers.joinAs(helper, id);
                helper.runAfterDelay(22, () -> {
                    try {
                        for (var type : types) {
                            helper.assertTrue(sends(again, type) == 1, "a player who came back was told " + sends(again, type) + " of " + type.id()
                                    + " again, not one: " + again);
                        }
                    } catch (RuntimeException e) {
                        clean.run();
                        throw e;
                    }
                    clean.run();
                    helper.succeed();
                });
            });
        });
    }

    private static long sends(TestPlayers.Recorder got,
            net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<?> type) {
        return got.everySent().stream().filter(payload -> payload.type() == type).count();
    }

    /** What {@code debug gravsync <player>} prints, run as a command, one entry a line. */
    private static java.util.List<String> gravsync(ServerPlayer player) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                if (message.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents line) {
                    lines.add(line.text());
                }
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
        var source = player.createCommandSourceStack().withSource(capture).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer debug gravsync " + player.getScoreboardName());
        return lines;
    }

    /**
     * {@code debug gravsync} (the owner's idea n1119f-debug-gravsync): a player not yet sent anything is told so; after the empty list a
     * player is sent on coming and the one a Dense Core's field brings, it says two lists went, the last a few ticks ago and after the
     * first, holding the core's field where the core is.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugGravsyncSaysWhatAPlayerWasLastSent(GameTestHelper helper) {
        BlockPos pos = new BlockPos(348_400, 230, 13_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            Vec3 core = Vec3.atCenterOf(pos);
            double radius = com.voidreclaimer.Config.DENSE_CORE_RADIUS.get();
            var player = TestPlayers.survivalInDeepSpace(helper, core.x + radius + 10.0, core.y - 0.5, core.z);
            var told = TestPlayers.record(player, com.voidreclaimer.network.GravityFieldsPayload.TYPE);
            java.util.List<String> before = gravsync(player);
            Runnable clean = () -> {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            };
            if (!(before.size() == 1 && before.get(0).startsWith("Nothing sent to " + player.getScoreboardName() + " about gravity fields"))) {
                clean.run();
                helper.fail("before its first tick debug gravsync says " + before);
                return;
            }
            helper.runAfterDelay(2, () -> {
                level.setBlock(pos, ModBlocks.DENSE_CORE.get().defaultBlockState(), 3);
                helper.runAfterDelay(10, () -> {
                    java.util.List<String> lines = gravsync(player);
                    long now = level.getServer().getTickCount();
                    clean.run();
                    helper.assertTrue(told.count(com.voidreclaimer.network.GravityFieldsPayload.class) == 2, "the player was sent " + told.count(com.voidreclaimer.network.GravityFieldsPayload.class) + " lists, not the empty one and the core's");
                    java.util.regex.Matcher head = java.util.regex.Pattern.compile("Last sent to " + player.getScoreboardName()
                            + " on tick (\\d+) \\((\\d+) ticks ago\\), in void_reclaimer:deep_space: 1 field, 0 far vessel places\\. 2 lists since tick (\\d+), one every ")
                            .matcher(lines.isEmpty() ? "" : lines.get(0));
                    helper.assertTrue(lines.size() == 2 && head.lookingAt(), "debug gravsync says " + lines);
                    long tick = Long.parseLong(head.group(1));
                    long ago = Long.parseLong(head.group(2));
                    long first = Long.parseLong(head.group(3));
                    helper.assertTrue(ago == now - tick && ago < 10 && first < tick, "the last list went on tick " + tick + ", " + ago + " ago at " + now
                            + ", the first on tick " + first);
                    String at = String.format(java.util.Locale.ROOT, "field in the world at %.1f %.1f %.1f,", core.x, core.y, core.z);
                    helper.assertTrue(lines.get(1).contains(at) && lines.get(1).contains(String.format(java.util.Locale.ROOT, "reach %.1f,", radius)),
                            "the field line is " + lines.get(1) + ", not the core's");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Gravity sync PR 2 (its review): the server keeps its fields in {@code GravityFields.ORDER}, as a client keeps the list it was sent,
     * so overlapping fields, which add up capped one by one, sum alike on both sides. Six running generators, kept in a hash set in no
     * order, come back sorted.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theServersFieldsComeInOneOrder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(340_800, 230, 9_400);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            int[] xs = {5, -3, 1, -5, 3, -1};
            for (int i = 0; i < xs.length; i++) {
                running(level, pos.offset(xs[i], 0, i % 2 == 0 ? 2 : -2), i % 2 == 0 ? Direction.UP : Direction.DOWN, i % 3 == 0 ? GravityMode.POINT : GravityMode.PLANE, 6, 0.5);
            }
            helper.runAfterDelay(2, () -> {
                Vec3 middle = Vec3.atCenterOf(pos);
                var fields = com.voidreclaimer.space.GravityFields.fields(level);
                var ours = fields.stream().filter(field -> field.centre().distanceTo(middle) < 8.0).toList();
                var sorted = new java.util.ArrayList<>(fields);
                sorted.sort(com.voidreclaimer.space.GravityFields.ORDER);
                clear(level, pos, 14);
                helper.assertTrue(ours.size() == xs.length, "six running generators made " + ours);
                helper.assertTrue(fields.equals(sorted), "the server's fields are not in ORDER: " + ours);
                helper.succeed();
            });
        });
    }

    /** Track G1: a point field with a negative strength pushes an item and an XP orb out from the generator, and leaves alone what is outside it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aNegativePointFieldPushesItemsOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(334_800, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.POINT, 8, -1.0);
            helper.assertTrue(generator.strength() == -1.0 && generator.energyPerTick() == running(level, pos.above(12), Direction.UP, GravityMode.POINT, 8, 1.0).energyPerTick(),
                    "a pushing field of the same size costs " + generator.energyPerTick());
            level.setBlock(pos.above(12), Blocks.AIR.defaultBlockState(), 3);
            var item = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 3.5, pos.getY() + 0.25, pos.getZ() + 0.5);
            var orb = add(level, new net.minecraft.world.entity.ExperienceOrb(level, 0, 0, 0, 5), pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() - 2.5);
            var far = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() - 11.5, pos.getY() + 0.25, pos.getZ() + 0.5);
            for (var entity : java.util.List.of(item, orb, far)) {
                entity.setDeltaMovement(Vec3.ZERO);
            }
            Vec3 farStart = far.position();
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(item.getX() > pos.getX() + 4.5, "the item was not pushed out to the east: " + item.position());
                helper.assertTrue(orb.getZ() < pos.getZ() - 3.5, "the orb was not pushed out to the north: " + orb.position());
                helper.assertTrue(far.position().distanceTo(farStart) < 0.01, "an item outside the field moved from " + farStart + " to " + far.position());
                for (var entity : java.util.List.of(item, orb, far)) {
                    entity.discard();
                }
                clear(level, pos, 14);
                helper.succeed();
            });
        });
    }

    /**
     * Track G1: a floor field with a negative strength lifts an item off its face, and its down turns with it: a Mech in it is held
     * in the world's frame with the generator's face as its ceiling, and with the strength back above zero as its floor.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aNegativePlaneFieldLiftsThingsAndHoldsBodiesToTheFarSide(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_000, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 8, -1.0);
            var item = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 2.5, pos.getY() + 1.25, pos.getZ() + 0.5);
            item.setDeltaMovement(Vec3.ZERO);
            double itemStart = item.getY();
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 2.5);
            Runnable clean = () -> {
                com.voidreclaimer.space.hold.Holds.release(player);
                TestPlayers.remove(player);
                item.discard();
                clear(level, pos, 14);
            };
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
            helper.runAfterDelay(20, () -> {
                com.voidreclaimer.space.hold.Holds.decide(player);
                com.voidreclaimer.space.hold.Hold pushed = com.voidreclaimer.space.hold.Holds.of(player);
                Direction pushedUp = pushed == null ? null : pushed.up;
                boolean world = pushed != null && com.voidreclaimer.space.hold.Holds.isWorld(pushed.ship);
                double rose = item.getY() - itemStart;
                com.voidreclaimer.space.hold.Holds.release(player);
                generator.setStrength(1.0);
                helper.runAfterDelay(3, () -> {
                    com.voidreclaimer.space.hold.Holds.decide(player);
                    com.voidreclaimer.space.hold.Hold pulled = com.voidreclaimer.space.hold.Holds.of(player);
                    Direction pulledUp = pulled == null ? null : pulled.up;
                    clean.run();
                    helper.assertTrue(rose > 1.0, "the pushing floor field lifted the item " + rose);
                    helper.assertTrue(world && pushedUp == Direction.DOWN, "a Mech in the pushing floor field has up " + pushedUp + ", in the world's frame: " + world);
                    helper.assertTrue(pulledUp == Direction.UP, "with the strength back at 1 the Mech has up " + pulledUp);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Track G2: a plane field set to a box pulls what is inside its sides and leaves alone what is past its width or over its height,
     * though the sphere it had would have reached it. The shape and sides last through a save and reach the client; a point field
     * stays a sphere; and a box costs by its volume.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBoxFieldPullsOnlyInsideItsBox(GameTestHelper helper) {
        BlockPos pos = new BlockPos(335_200, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 12, 1.0);
            generator.setBoxShape(true);
            generator.setBox(4, 6, 12);
            helper.assertTrue(generator.isBox() && generator.width() == 4 && generator.height() == 6 && generator.depth() == 12, "the box was not set");
            helper.assertTrue(generator.energyPerTick() == com.voidreclaimer.space.GravityField.fePerTickBox(4, 6, 12, 1.0,
                    com.voidreclaimer.Config.GRAVITY_FE_BASE.get(), com.voidreclaimer.Config.GRAVITY_FE_PER_RADIUS_SQUARED.get()), "a box costs " + generator.energyPerTick());
            BlockState state = level.getBlockState(pos);
            for (var tag : java.util.List.of(generator.saveWithoutMetadata(level.registryAccess()), generator.getUpdateTag(level.registryAccess()))) {
                GravityGeneratorBlockEntity again = new GravityGeneratorBlockEntity(pos, state);
                again.loadWithComponents(tag, level.registryAccess());
                helper.assertTrue(again.boxShape() && again.width() == 4 && again.height() == 6 && again.depth() == 12,
                        "a box read back as " + again.boxShape() + " " + again.width() + " " + again.height() + " " + again.depth());
            }
            GravityGeneratorBlockEntity old = new GravityGeneratorBlockEntity(pos, state);
            var before = generator.saveWithoutMetadata(level.registryAccess());
            for (String key : java.util.List.of("box", "width", "height", "depth")) {
                before.remove(key);
            }
            old.loadWithComponents(before, level.registryAccess());
            helper.assertTrue(!old.boxShape() && old.radius() == 12, "a generator saved before the box shape is not the sphere it was");
            generator.setMode(GravityMode.POINT);
            helper.assertTrue(generator.boxShape() && !generator.isBox(), "a point field became a box");
            generator.setMode(GravityMode.PLANE);
            Object size = ((TranslatableContents) generator.readout().getContents()).getArgs()[1];
            helper.assertTrue(size instanceof net.minecraft.network.chat.Component sides && sides.getContents() instanceof TranslatableContents words
                    && words.getKey().equals("gravity_size.void_reclaimer.box"), "the readout does not give the box's sides: " + size);

            var inside = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 2.0, pos.getY() + 3.0, pos.getZ() + 0.5);
            var deep = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 5.5);
            var wide = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 4.0, pos.getY() + 3.0, pos.getZ() + 0.5);
            var high = add(level, new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)),
                    pos.getX() + 0.5, pos.getY() + 7.5, pos.getZ() + 0.5);
            for (var entity : java.util.List.of(inside, deep, wide, high)) {
                entity.setDeltaMovement(Vec3.ZERO);
            }
            Vec3 wideStart = wide.position();
            Vec3 highStart = high.position();
            helper.runAfterDelay(15, () -> {
                double fell = pos.getY() + 3.0 - inside.getY();
                double deepFell = pos.getY() + 3.0 - deep.getY();
                double wideMoved = wide.position().distanceTo(wideStart);
                double highMoved = high.position().distanceTo(highStart);
                for (var entity : java.util.List.of(inside, deep, wide, high)) {
                    entity.discard();
                }
                clear(level, pos, 14);
                helper.assertTrue(fell > 0.5 && deepFell > 0.5, "items inside the box fell " + fell + " and " + deepFell);
                helper.assertTrue(wideMoved < 0.01, "an item past the box's width moved " + wideMoved);
                helper.assertTrue(highMoved < 0.01, "an item over the box's height moved " + highMoved);
                helper.succeed();
            });
        });
    }

    /**
     * A pig that has drifted down a long way through zero-G (vanilla counts every move down as falling) enters a floor field and lands:
     * only the fall inside the field hurts it, not the forty blocks before.
     */
    /**
     * The screen (the owner's answer of 2026-11-10): a right-click opens it, never for a spectator; its buttons swap the shape and the
     * mode and step the radius, each side of a box and the strength, by one or by a shift-click's big step, each kept in its range;
     * a button it does not have changes nothing; it closes for a player who has gone; and a sneaking wrench picks the block up.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aScreenSetsTheGenerator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(336_600, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 4);
            GravityGeneratorBlockEntity generator = running(level, pos, Direction.UP, GravityMode.PLANE, 12, 1.0);
            generator.setBox(4, 6, 12);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            try {
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                boolean spectator = player.openMenu(generator).isPresent();
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                level.getBlockState(pos).useWithoutItem(level, player, hit);
                helper.assertTrue(!spectator && player.containerMenu instanceof com.voidreclaimer.station.GravityGeneratorMenu && player.containerMenu.stillValid(player),
                        "a right-click did not open the screen, or a spectator opened it (" + spectator + "): " + player.containerMenu);
                var menu = (com.voidreclaimer.station.GravityGeneratorMenu) player.containerMenu;
                var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                generator.writeClientSideData(menu, written);
                helper.assertTrue(written.readBlockPos().equals(pos), "the client's menu is not told where the generator is");
                // The screen's power bar (the UI redo's status strip): the menu carries what it holds and can hold, past 16 bits too.
                helper.assertTrue(generator.storedEnergy() > 0 && menu.storedEnergy() == generator.storedEnergy() && menu.energyCapacity() == generator.energyCapacity(),
                        "the menu reads " + menu.storedEnergy() + " / " + menu.energyCapacity() + " FE for a generator holding " + generator.storedEnergy() + " / " + generator.energyCapacity());
                java.util.function.IntConsumer press = button -> helper.assertTrue(menu.clickMenuButton(player, button), "button " + button + " did nothing");
                press.accept(com.voidreclaimer.station.GravityGeneratorMenu.SHAPE);
                press.accept(com.voidreclaimer.station.GravityGeneratorMenu.button(com.voidreclaimer.station.GravityGeneratorMenu.WIDTH, true, false));
                press.accept(com.voidreclaimer.station.GravityGeneratorMenu.button(com.voidreclaimer.station.GravityGeneratorMenu.HEIGHT, false, true));
                press.accept(com.voidreclaimer.station.GravityGeneratorMenu.button(com.voidreclaimer.station.GravityGeneratorMenu.DEPTH, true, true));
                helper.assertTrue(generator.isBox() && generator.width() == 5 && generator.height() == 1 && generator.depth() == 20,
                        "the box's buttons left it " + generator.boxShape() + " " + generator.width() + " " + generator.height() + " " + generator.depth());
                press.accept(com.voidreclaimer.station.GravityGeneratorMenu.button(com.voidreclaimer.station.GravityGeneratorMenu.RADIUS, false, false));
                int down = com.voidreclaimer.station.GravityGeneratorMenu.button(com.voidreclaimer.station.GravityGeneratorMenu.STRENGTH, false, false);
                int downBig = com.voidreclaimer.station.GravityGeneratorMenu.button(com.voidreclaimer.station.GravityGeneratorMenu.STRENGTH, false, true);
                press.accept(downBig);
                press.accept(downBig);
                boolean zero = generator.strength() == 0.0;
                press.accept(down);
                press.accept(down);
                press.accept(down);
                double pushes = generator.strength();
                press.accept(downBig);
                press.accept(downBig);
                helper.assertTrue(generator.radius() == 11 && zero && Math.abs(pushes + 0.3) < 1.0E-9 && generator.strength() == -1.0,
                        "radius " + generator.radius() + "; strength reached zero " + zero + ", then " + pushes + ", then " + generator.strength());
                press.accept(com.voidreclaimer.station.GravityGeneratorMenu.MODE);
                helper.assertTrue(generator.mode() == GravityMode.POINT && !generator.isBox(), "the mode button left " + generator.mode());
                var before = generator.saveWithoutMetadata(level.registryAccess());
                helper.assertTrue(!menu.clickMenuButton(player, 99) && !menu.clickMenuButton(player, -1) && before.equals(generator.saveWithoutMetadata(level.registryAccess())),
                        "a button the screen does not have changed the generator");
                player.teleportTo(pos.getX() + 40.5, pos.getY() + 2, pos.getZ() + 0.5);
                helper.assertTrue(!menu.stillValid(player), "the screen stays open for a player 40 blocks away");
                player.teleportTo(pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
                player.closeContainer();
                // No shape swap on a sneaking wrench any more: it picks the block up, as Create's wrench does everywhere.
                ((com.simibubi.create.content.equipment.wrench.IWrenchable) level.getBlockState(pos).getBlock()).onSneakWrenched(level.getBlockState(pos),
                        new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
                boolean carried = player.getInventory().contains(new net.minecraft.world.item.ItemStack(ModBlocks.GRAVITY_GENERATOR.get()));
                helper.assertTrue(level.getBlockState(pos).isAir() && carried, "a sneaking wrench did not pick the generator up: " + level.getBlockState(pos) + ", carried " + carried);
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFallFromZeroGIsNotChargedInAField(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 14);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, -1, 3))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            running(level, pos, Direction.UP, GravityMode.PLANE, 6, 1.0);
            var pig = add(level, net.minecraft.world.entity.EntityType.PIG.create(level), pos.getX() + 0.5, pos.getY() + 11, pos.getZ() + 2.5);
            pig.fallDistance = 40f;
            pig.setDeltaMovement(0, -0.3, 0);
            helper.runAfterDelay(100, () -> {
                helper.assertTrue(pig.isAlive() && pig.onGround(), "the pig did not land: alive " + pig.isAlive() + " at " + pig.position());
                helper.assertTrue(pig.getHealth() >= pig.getMaxHealth() - 4, "the pig took " + (pig.getMaxHealth() - pig.getHealth()) + " damage for a fall of six blocks");
                pig.discard();
                clear(level, pos, 14);
                helper.succeed();
            });
        });
    }

    /** In a field of a tenth of normal gravity a pig that falls seven blocks lands as if it fell less than one: a weak field's falls are soft. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWeakFieldsFallsAreSoft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 8);
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, -1, 3))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            running(level, pos, Direction.UP, GravityMode.PLANE, 6, 0.1);
            var pig = add(level, net.minecraft.world.entity.EntityType.PIG.create(level), pos.getX() + 2.5, pos.getY() + 0.3, pos.getZ() + 0.5);
            pig.fallDistance = 7f;
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(pig.onGround(), "the pig did not land: " + pig.position());
                helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), "a seven-block fall in a tenth of gravity did " + (pig.getMaxHealth() - pig.getHealth()) + " damage");
                pig.discard();
                clear(level, pos, 8);
                helper.succeed();
            });
        });
    }

    /** {@code void_reclaimer:pulled_by_gravity_fields} decides what else a field pulls: the GameTest pack adds snowballs, and one is pulled in. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEntityTypeInTheTagIsPulled(GameTestHelper helper) {
        BlockPos pos = new BlockPos(292_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 10);
            running(level, pos, Direction.UP, GravityMode.POINT, 8, 1.0);
            var snowball = add(level, new net.minecraft.world.entity.projectile.Snowball(net.minecraft.world.entity.EntityType.SNOWBALL, level),
                    pos.getX() + 6.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            snowball.setDeltaMovement(Vec3.ZERO);
            double start = snowball.getX();
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(snowball.isRemoved() || snowball.getX() < start - 1.0, "a snowball in the tag was not pulled: from " + start + " to " + snowball.getX());
                snowball.discard();
                clear(level, pos, 10);
                helper.succeed();
            });
        });
    }

    /** The ship whose blocks hold a Gravity Generator, nearest {@code pos}, and that generator, in the ship's plot. */
    @org.jetbrains.annotations.Nullable
    private static GravityGeneratorBlockEntity aboard(ServerLevel level, BlockPos pos) {
        GravityGeneratorBlockEntity best = null;
        double bestDistance = 32.0 * 32.0;
        for (dev.ryanhcode.sable.sublevel.ServerSubLevel ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (ship.isRemoved()) {
                continue;
            }
            for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(level, ship)) {
                if (level.getBlockEntity(at) instanceof GravityGeneratorBlockEntity generator) {
                    double distance = ship.logicalPose().transformPosition(Vec3.atCenterOf(at)).distanceToSqr(Vec3.atCenterOf(pos));
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = generator;
                    }
                }
            }
        }
        return best;
    }

    /** The one field within two blocks of where the ship now has {@code generator}, which must be on it. */
    private static com.voidreclaimer.space.GravityFields.Field fieldOf(GameTestHelper helper, ServerLevel level, GravityGeneratorBlockEntity generator) {
        var ship = com.voidreclaimer.ship.Ships.shipAt(level, generator.getBlockPos());
        helper.assertTrue(ship != null, "the generator is not on a ship");
        Vec3 where = ship.logicalPose().transformPosition(Vec3.atCenterOf(generator.getBlockPos()));
        var found = com.voidreclaimer.space.GravityFields.fields(level).stream().filter(field -> field.centre().distanceTo(where) < 2.0).toList();
        helper.assertTrue(found.size() == 1, "fields by the generator at " + where + ": " + found);
        var field = found.get(0);
        Vec3 up = ship.logicalPose().transformNormal(new Vec3(0, 1, 0));
        helper.assertTrue(field.centre().distanceTo(where) < 1.0E-3 && field.up().distanceTo(up) < 1.0E-3,
                "the field is at " + field.centre() + " facing " + field.up() + ", the ship has the generator at " + where + " facing " + up);
        return field;
    }

    /**
     * A field on a ship moves and turns with it: on a deck turned on its side, a plane field pulls toward the deck, which now faces
     * sideways, so nothing stands; set upright again, turned about the vertical, it stands things on the deck again.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "gravity_on_a_ship")
    public static void aFieldTurnsWithItsShip(GameTestHelper helper) {
        net.minecraft.server.MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(292_000, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        GravityGeneratorBlockEntity[] generator = new GravityGeneratorBlockEntity[1];
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " "
                    + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            running(space, pos, Direction.UP, GravityMode.PLANE, 8, 1.0);
            helper.startSequence()
                    .thenExecute(() -> AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> {
                        generator[0] = aboard(space, pos);
                        helper.assertTrue(generator[0] != null && generator[0].isLit(), "no running generator went aboard");
                    })
                    .thenExecute(() -> {
                        AeronauticsGameTests.nameShip(server, space, pos);
                        var field = fieldOf(helper, space, generator[0]);
                        Vec3 above = field.centre().add(0, 3, 0);
                        helper.assertTrue(com.voidreclaimer.space.ZeroGravity.stands(com.voidreclaimer.space.GravityFields.pull(space, above)), "a level deck's field does not stand things");
                        var shapes = new com.voidreclaimer.debug.DebugShapes();
                        var facts = new java.util.ArrayList<String>();
                        com.voidreclaimer.debug.GravityOverlay.add(space, field.centre(), 16, shapes, facts, null);
                        helper.assertTrue(facts.stream().anyMatch(line -> line.startsWith("Gravity field: plane")) && shapes.lines().size() > 100,
                                "the overlay shows " + facts + " in " + shapes.lines().size() + " lines");
                        var ship = com.voidreclaimer.ship.Ships.shipAt(space, generator[0].getBlockPos());
                        var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
                        body.teleport(new org.joml.Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond().rotateX(Math.PI / 2));
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        var field = fieldOf(helper, space, generator[0]);
                        helper.assertTrue(field.up().distanceTo(new Vec3(0, 0, 1)) < 1.0E-3, "turned on its side, the deck faces " + field.up());
                        Vec3 off = field.centre().add(field.up().scale(3));
                        Vec3 pull = com.voidreclaimer.space.GravityFields.pull(space, off);
                        helper.assertTrue(pull.distanceTo(new Vec3(0, 0, -GravityField.NORMAL)) < 1.0E-6, "off a deck on its side the pull is " + pull);
                        helper.assertTrue(com.voidreclaimer.space.ZeroGravity.isZeroG(space, BlockPos.containing(off)), "a sideways pull let things stand");
                        var ship = com.voidreclaimer.ship.Ships.shipAt(space, generator[0].getBlockPos());
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship)
                                .teleport(new org.joml.Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond().rotateY(Math.PI / 2));
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        var field = fieldOf(helper, space, generator[0]);
                        helper.assertTrue(field.up().distanceTo(new Vec3(0, 1, 0)) < 1.0E-3, "set upright again, the deck faces " + field.up());
                        helper.assertTrue(!com.voidreclaimer.space.ZeroGravity.isZeroG(space, BlockPos.containing(field.centre().add(0, 3, 0))), "upright again, nothing stands");
                        AeronauticsGameTests.removeShip(server, space, pos);
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    })
                    .thenSucceed();
        });
    }

    /** The far places in the last gravity fields list {@code player} was sent, or null for none sent yet. */
    @org.jetbrains.annotations.Nullable
    private static java.util.List<com.voidreclaimer.space.GravitySync.Far> lastFar(TestPlayers.Recorder told) {
        com.voidreclaimer.network.GravityFieldsPayload last = told.lastSent(com.voidreclaimer.network.GravityFieldsPayload.class);
        return last == null ? null : last.far();
    }

    /**
     * The owner's answer of 2026-11-19 (Running page row {@code n1119f-grav-unseen-vessel}): a field on a vessel outside the chunks a
     * player is sent comes with the vessel's place, sent again when the vessel moves, so a game that hasn't got the vessel still feels
     * the field; once the player is sent the vessel's chunks, its place no longer goes. A test player's game asks for two chunks round
     * it, so a ship 68 blocks off is outside them.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "gravity_on_a_ship")
    public static void aFieldOnAFarVesselComesWithTheVesselsPlace(GameTestHelper helper) {
        net.minecraft.server.MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(342_800, 230, 11_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        GravityGeneratorBlockEntity[] generator = new GravityGeneratorBlockEntity[1];
        net.minecraft.server.level.ServerPlayer[] player = new net.minecraft.server.level.ServerPlayer[1];
        java.util.List<TestPlayers.Recorder> told = new java.util.ArrayList<>();
        java.util.UUID[] ship = new java.util.UUID[1];
        int[] sends = new int[1];
        Runnable clean = () -> {
            if (player[0] != null) {
                TestPlayers.remove(player[0]);
            }
            AeronauticsGameTests.removeShip(server, space, pos);
            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
        };
        java.util.function.BiConsumer<Boolean, String> check = (ok, message) -> {
            if (!ok) {
                clean.run();
                helper.fail(message);
            }
        };
        java.util.function.Supplier<dev.ryanhcode.sable.sublevel.SubLevel> theShip = () -> {
            var found = ship[0] == null ? null : com.voidreclaimer.space.hold.Holds.ship(space, ship[0]);
            helper.assertTrue(found != null, "the test ship is gone");
            return found;
        };
        java.util.function.Function<Vec3, Boolean> sentAt = at -> {
            var far = lastFar(told.get(0));
            return far != null && far.size() == 1 && far.get(0).ship().equals(ship[0]) && far.get(0).position().distanceTo(at) < 0.3;
        };
        java.util.function.Supplier<Vec3> shipAt = () -> {
            var at = theShip.get().logicalPose().position();
            return new Vec3(at.x(), at.y(), at.z());
        };
        Runnable creep = () -> {
            var pose = theShip.get().logicalPose();
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of((dev.ryanhcode.sable.sublevel.ServerSubLevel) theShip.get())
                    .teleport(new org.joml.Vector3d(pose.position()).add(0.0, 0.1, 0.0), new org.joml.Quaterniond(pose.orientation()));
        };
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + (pos.getX() - 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() - 1) + " "
                    + (pos.getX() + 1) + " " + (pos.getY() - 1) + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            running(space, pos, Direction.UP, GravityMode.PLANE, 8, 1.0);
            // Every wait only asserts, so a timeout fails the test; every check that cleans up runs in a step of its own, never in a wait,
            // which would run it again on a ship already removed (the review of this PR).
            helper.startSequence()
                    .thenExecute(() -> AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + pos.getX() + " " + (pos.getY() - 1) + " " + pos.getZ()))
                    .thenWaitUntil(() -> {
                        generator[0] = aboard(space, pos);
                        helper.assertTrue(generator[0] != null && generator[0].isLit(), "no running generator went aboard");
                    })
                    .thenExecute(() -> {
                        AeronauticsGameTests.nameShip(server, space, pos);
                        var field = fieldOf(helper, space, generator[0]);
                        ship[0] = field.ship();
                        Vec3 spot = field.centre().add(field.radius() + com.voidreclaimer.space.GravitySync.NEAR - 4.0, -0.5, 0.0);
                        player[0] = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y, spot.z);
                        farPlayer = player[0];
                        told.add(TestPlayers.record(player[0], com.voidreclaimer.network.GravityFieldsPayload.TYPE));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(sentAt.apply(shipAt.get()), "the player was sent " + told.get(0) + " for the ship at " + shipAt.get()))
                    .thenExecute(() -> {
                        Vec3 at = shipAt.get();
                        check.accept(!player[0].getChunkTrackingView().contains(net.minecraft.core.SectionPos.blockToSectionCoord(at.x),
                                net.minecraft.core.SectionPos.blockToSectionCoord(at.z)), "the ship's chunk is among those the test player is sent: nothing here is far");
                        var fields = told.get(0).lastSent(com.voidreclaimer.network.GravityFieldsPayload.class).fields();
                        check.accept(fields.size() == 1 && fields.get(0).ship().equals(java.util.Optional.of(ship[0])), "the far vessel's field was not sent: " + fields);
                        sends[0] = told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class);
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        check.accept(told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class) == sends[0], "a still far vessel's place was sent " + (told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class) - sends[0]) + " more times in 10 ticks");
                        var pose = theShip.get().logicalPose();
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of((dev.ryanhcode.sable.sublevel.ServerSubLevel) theShip.get())
                                .teleport(new org.joml.Vector3d(pose.position()).add(0.0, 3.0, 0.0), new org.joml.Quaterniond(pose.orientation()));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class) > sends[0] && sentAt.apply(shipAt.get()),
                            "the far vessel moved 3 blocks to " + shipAt.get() + " and its place was not sent again: " + lastFar(told.get(0))))
                    // A vessel creeping a tenth of a block a tick is sent again once its creep from the place last sent adds up, at the third.
                    .thenExecute(() -> sends[0] = told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class))
                    .thenExecute(creep)
                    .thenIdle(1)
                    .thenExecute(creep)
                    .thenIdle(1)
                    .thenExecute(() -> check.accept(told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class) == sends[0], "a far vessel crept 0.2 blocks and its place was sent again"))
                    .thenExecute(creep)
                    .thenWaitUntil(() -> helper.assertTrue(told.get(0).count(com.voidreclaimer.network.GravityFieldsPayload.class) > sends[0] && sentAt.apply(shipAt.get()),
                            "the far vessel crept 0.3 blocks, a tenth a tick, to " + shipAt.get() + " and its place was not sent again: " + lastFar(told.get(0))))
                    .thenExecute(() -> {
                        check.accept(generator[0] != null, "no generator to stand by");
                        Vec3 by = theShip.get().logicalPose().transformPosition(Vec3.atCenterOf(generator[0].getBlockPos()));
                        player[0].teleportTo(by.x + 2.0, by.y + 3.0, by.z);
                    })
                    .thenWaitUntil(() -> {
                        var far = lastFar(told.get(0));
                        helper.assertTrue(far != null && far.isEmpty(), "beside the vessel, its place is still sent: " + far);
                    })
                    .thenExecute(() -> farPlayer = null)
                    .thenExecute(clean)
                    .thenSucceed();
        });
    }

    /** The far-vessel test's player while the test runs, for {@link #afterShipBatch} to take away if a wait times out. */
    private static net.minecraft.server.level.ServerPlayer farPlayer;

    /**
     * After the ship batch, pass or fail: the far-vessel test's player, and both tests' ships, so a test that timed out leaves nothing
     * for the rest of the run (the review of grav-far-pose).
     */
    @net.minecraft.gametest.framework.AfterBatch(batch = "gravity_on_a_ship")
    public static void afterShipBatch(ServerLevel level) {
        if (farPlayer != null) {
            TestPlayers.remove(farPlayer);
            farPlayer = null;
        }
        net.minecraft.server.MinecraftServer server = level.getServer();
        ServerLevel space = server.getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        for (BlockPos pos : new BlockPos[] {new BlockPos(292_000, 230, 3_000), new BlockPos(342_800, 230, 11_000)}) {
            AeronauticsGameTests.removeShip(server, space, pos);
            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
        }
    }

    /** A source an addon might write: a block entity, not placed, that makes whatever field the test sets. */
    private static final class TestSource extends net.minecraft.world.level.block.entity.BlockEntity implements com.voidreclaimer.api.gravity.GravitySource {
        private Made made;

        private TestSource(ServerLevel level, BlockPos pos) {
            super(com.voidreclaimer.registry.ModBlockEntities.DENSE_CORE.get(), pos, ModBlocks.DENSE_CORE.get().defaultBlockState());
            setLevel(level);
        }

        @Override
        public Made made() {
            return made;
        }
    }

    /**
     * The extension point {@code api.gravity.GravitySource} (the owner's answer of 2026-11-10): a block entity an addon wrote makes a
     * field through the API alone. It comes with {@code add}, follows {@code changed}, makes none while {@code made} is null, goes
     * with {@code remove}, and numbers past a generator's limits are held to them.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsSourceMakesAFieldHeldToAGeneratorsLimits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(337_200, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 10);
            Vec3 middle = Vec3.atCenterOf(pos);
            Vec3 inside = middle.add(3.0, 0.0, 0.0);
            Vec3 outside = middle.add(9.0, 0.0, 0.0);
            java.util.function.Supplier<Vec3> pull = () -> com.voidreclaimer.space.GravityFields.pull(level, inside);
            helper.assertTrue(pull.get().lengthSqr() == 0.0, "something pulls at " + inside + " before the source is added");
            TestSource source = new TestSource(level, pos);
            int before = com.voidreclaimer.space.GravityFields.generators(level);
            source.made = com.voidreclaimer.api.gravity.GravitySource.Made.point(8.0, 0.5);
            com.voidreclaimer.api.gravity.GravitySource.add(source);
            helper.assertTrue(com.voidreclaimer.space.GravityFields.generators(level) == before + 1, "the added source is not listed");
            Vec3 half = new Vec3(-0.5 * GravityField.NORMAL, 0.0, 0.0);
            helper.assertTrue(pull.get().distanceTo(half) < 1.0E-9, "an added source at 0.5 pulls " + pull.get() + ", not " + half);
            helper.assertTrue(com.voidreclaimer.space.GravityFields.pull(level, outside).lengthSqr() == 0.0, "past its radius the source pulls");

            // Past a generator's limits: a strength of 5 is 1, a radius of 10,000 is the most a field reaches.
            source.made = com.voidreclaimer.api.gravity.GravitySource.Made.point(10_000.0, 5.0);
            com.voidreclaimer.api.gravity.GravitySource.changed(level);
            var fields = com.voidreclaimer.space.GravityFields.fields(level).stream().filter(field -> field.centre().distanceTo(middle) < 0.01).toList();
            helper.assertTrue(fields.size() == 1, "the source makes " + fields.size() + " fields, not one");
            helper.assertTrue(fields.get(0).strength() == 1.0 && fields.get(0).radius() == com.voidreclaimer.space.GravityFields.MOST_REACH,
                    "a source asking for strength 5 and radius 10,000 got " + fields.get(0).strength() + " and " + fields.get(0).radius());

            // A push, a plane field, and none at all.
            source.made = com.voidreclaimer.api.gravity.GravitySource.Made.plane(Direction.WEST, 8.0, -0.25);
            com.voidreclaimer.api.gravity.GravitySource.changed(level);
            Vec3 west = middle.add(-3.0, 0.0, 0.0);
            Vec3 pushed = com.voidreclaimer.space.GravityFields.pull(level, west);
            helper.assertTrue(pushed.distanceTo(new Vec3(-0.25 * GravityField.NORMAL, 0.0, 0.0)) < 1.0E-9, "a plane source at -0.25 facing west pulls " + pushed + " on its west side");
            source.made = null;
            com.voidreclaimer.api.gravity.GravitySource.changed(level);
            helper.assertTrue(com.voidreclaimer.space.GravityFields.pull(level, west).lengthSqr() == 0.0, "a source that makes nothing still pulls");

            source.made = com.voidreclaimer.api.gravity.GravitySource.Made.point(8.0, 0.5);
            com.voidreclaimer.api.gravity.GravitySource.changed(level);
            helper.assertTrue(pull.get().distanceTo(half) < 1.0E-9, "the source set anew pulls " + pull.get());
            com.voidreclaimer.api.gravity.GravitySource.remove(source);
            helper.assertTrue(pull.get().lengthSqr() == 0.0 && com.voidreclaimer.space.GravityFields.generators(level) == before, "the field stayed after its source was removed");
            helper.succeed();
        });
    }

    /**
     * The extension point {@code GravityFieldEvent} (the owner's answer of 2026-11-11): as a source's field is made, a listener gives
     * it another (half the strength and radius), cancels it (no field), asks for more than a generator may have (held to the limits),
     * or throws (the source keeps its own field); and left alone, the source's own field stands.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aListenerChangesOrCancelsAFieldAsItIsMade(GameTestHelper helper) {
        BlockPos pos = TestEventListeners.FIELD_AT;
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 10);
            Vec3 middle = Vec3.atCenterOf(pos);
            Vec3 near = middle.add(3.0, 0.0, 0.0);
            Vec3 far = middle.add(6.0, 0.0, 0.0);
            java.util.function.Function<String, Vec3[]> pulls = answer -> {
                TestEventListeners.fieldAnswer = answer;
                com.voidreclaimer.api.gravity.GravitySource.changed(level);
                return new Vec3[] {com.voidreclaimer.space.GravityFields.pull(level, near), com.voidreclaimer.space.GravityFields.pull(level, far)};
            };
            TestSource source = new TestSource(level, pos);
            source.made = com.voidreclaimer.api.gravity.GravitySource.Made.point(8.0, 0.5);
            com.voidreclaimer.api.gravity.GravitySource.add(source);
            try {
                int before = TestEventListeners.FIELD_ASKS.get();
                Vec3[] own = pulls.apply(TestEventListeners.FIELD_NONE);
                int asked = TestEventListeners.FIELD_ASKS.get() - before;
                Vec3[] halved = pulls.apply(TestEventListeners.FIELD_HALVE);
                Vec3[] cancelled = pulls.apply(TestEventListeners.FIELD_CANCEL);
                pulls.apply(TestEventListeners.FIELD_TOO_MUCH);
                var most = com.voidreclaimer.space.GravityFields.fields(level).stream().filter(field -> field.centre().distanceTo(middle) < 0.01).toList();
                Vec3[] thrown = pulls.apply(TestEventListeners.FIELD_THROW);
                Vec3[] again = pulls.apply(TestEventListeners.FIELD_NONE);
                Vec3 half = new Vec3(-0.5 * GravityField.NORMAL, 0.0, 0.0);
                Vec3 quarter = new Vec3(-0.25 * GravityField.NORMAL, 0.0, 0.0);
                String text = "own " + own[0] + " and " + own[1] + " (asked " + asked + " times); halved " + halved[0] + " and " + halved[1] + "; cancelled " + cancelled[0]
                        + "; too much made " + most + "; thrown " + thrown[0] + "; left alone again " + again[0];
                helper.assertTrue(asked >= 1 && own[0].distanceTo(half) < 1.0E-9 && own[1].distanceTo(half) < 1.0E-9, "a listener that does nothing changed the field, or was not asked: " + text);
                helper.assertTrue(halved[0].distanceTo(quarter) < 1.0E-9 && halved[1].lengthSqr() == 0.0, "a listener's field of half the strength and radius was not made: " + text);
                helper.assertTrue(cancelled[0].lengthSqr() == 0.0, "a cancelled field still pulls: " + text);
                helper.assertTrue(most.size() == 1 && most.get(0).strength() == 1.0 && most.get(0).radius() == com.voidreclaimer.space.GravityFields.MOST_REACH,
                        "a listener's strength of 5 and radius of 10,000 were not held to a generator's limits: " + text);
                helper.assertTrue(thrown[0].distanceTo(half) < 1.0E-9, "a listener that throws did not leave the source its own field: " + text);
                helper.assertTrue(again[0].distanceTo(half) < 1.0E-9, "the source's own field did not come back: " + text);
            } finally {
                TestEventListeners.fieldAnswer = TestEventListeners.FIELD_NONE;
                com.voidreclaimer.api.gravity.GravitySource.remove(source);
            }
            helper.succeed();
        });
    }
}
