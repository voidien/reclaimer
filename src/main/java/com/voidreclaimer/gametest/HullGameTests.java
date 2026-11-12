package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hull plating: our blocks to build ships and stations from, in three grades (the owner's answers of 2026-11-04). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HullGameTests {
    private static double mass(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 3);
        return PhysicsBlockPropertyHelper.getMass(level, pos, level.getBlockState(pos));
    }

    /**
     * Each grade weighs and breaks as designed. Sable reads our masses: every grade lighter than stone, light alloy the lightest; a slab
     * half its block and a double slab the whole. Hardness against the crash rules: light alloy goes to fast debris, armored stands up to
     * the fastest debris even flown into, and a heavy ship's hard crash still breaks it, as nothing is crash-proof.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hullGradesWeighAndBreakAsDesigned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double stone = mass(level, pos, Blocks.STONE.defaultBlockState());
            double safe = Config.CRASH_SAFE_SPEED.get();
            double fastDebris = CrashRules.hardness(DebrisRock.FASTEST, DebrisRock.MASS, safe);
            double debrisFlownInto = CrashRules.hardness(DebrisRock.FASTEST + 10.0, DebrisRock.MASS, safe);
            double heavyCrash = CrashRules.hardness(30.0, 1000.0, safe);
            List<String> seen = new ArrayList<>();
            double lastMass = 0.0;
            float lastHardness = 0f;
            for (HullGrade grade : HullGrade.ALL) {
                var set = ModBlocks.HULL.get(grade.name());
                double block = mass(level, pos, set.block().get().defaultBlockState());
                float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
                double slab = mass(level, pos, set.slab().get().defaultBlockState());
                double doubled = mass(level, pos, set.slab().get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
                double stairs = mass(level, pos, set.stairs().get().defaultBlockState());
                seen.add(grade.name() + ": mass " + block + " (slab " + slab + ", double " + doubled + ", stairs " + stairs + "), hardness " + hardness);
                helper.assertTrue(block < stone && block > lastMass, "masses against stone " + stone + ": " + seen);
                helper.assertTrue(Math.abs(slab - block / 2) < 1e-6 && Math.abs(doubled - block) < 1e-6 && Math.abs(stairs - block) < 1e-6, "shapes' masses: " + seen);
                helper.assertTrue(hardness > lastHardness && hardness < heavyCrash && !level.getBlockState(pos).is(ModBlocks.CRASH_PROOF),
                        "hardness against a heavy crash's " + heavyCrash + ": " + seen);
                lastMass = block;
                lastHardness = hardness;
            }
            float light = ModBlocks.HULL.get(HullGrade.LIGHT_ALLOY.name()).block().get().defaultBlockState().getDestroySpeed(level, pos);
            helper.assertTrue(light < fastDebris, "light alloy (" + light + ") should go to fast debris (" + fastDebris + ")");
            helper.assertTrue(lastHardness > debrisFlownInto, "armored (" + lastHardness + ") should stand up to debris flown into (" + debrisFlownInto + ")");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * Viewports and grating weigh little and let light and sight through: each lighter than a Hull Plate, a pane lighter than its viewport,
     * a grating slab half its block; none blocks light or view, and nothing spawns on them. A viewport is sturdier than glass.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void viewportsAndGratingAreLightAndSeeThrough(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_940, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double plate = mass(level, pos, ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState());
            double viewport = mass(level, pos, ModBlocks.VIEWPORT.get().defaultBlockState());
            double pane = mass(level, pos, ModBlocks.VIEWPORT_PANE.get().defaultBlockState());
            double grating = mass(level, pos, ModBlocks.DECK_GRATING.get().defaultBlockState());
            double slab = mass(level, pos, ModBlocks.DECK_GRATING_SLAB.get().defaultBlockState());
            double doubled = mass(level, pos, ModBlocks.DECK_GRATING_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
            String masses = "plate " + plate + ", viewport " + viewport + ", pane " + pane + ", grating " + grating + " (slab " + slab + ", double " + doubled + ")";
            helper.assertTrue(viewport < plate && pane > 0 && pane < viewport && grating > 0 && grating < plate, "masses: " + masses);
            helper.assertTrue(Math.abs(slab - grating / 2) < 1e-6 && Math.abs(doubled - grating) < 1e-6, "grating slab: " + masses);
            for (BlockState state : List.of(ModBlocks.VIEWPORT.get().defaultBlockState(), ModBlocks.VIEWPORT_PANE.get().defaultBlockState(),
                    ModBlocks.DECK_GRATING.get().defaultBlockState(), ModBlocks.DECK_GRATING_SLAB.get().defaultBlockState())) {
                level.setBlock(pos, state, 3);
                BlockState placed = level.getBlockState(pos);
                helper.assertTrue(!placed.canOcclude() && placed.getLightBlock(level, pos) == 0 && !placed.isViewBlocking(level, pos)
                        && !placed.isValidSpawn(level, pos, net.minecraft.world.entity.EntityType.ZOMBIE), placed + " should let light and sight through and spawn nothing");
            }
            float viewportHardness = ModBlocks.VIEWPORT.get().defaultBlockState().getDestroySpeed(level, pos);
            helper.assertTrue(viewportHardness > Blocks.GLASS.defaultBlockState().getDestroySpeed(level, pos), "a viewport (" + viewportHardness + ") should outlast glass");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * Hull Doors and Hatches open by hand, by redstone and by a script, and a script never against redstone. A door opens and shuts as
     * one from either half; a hatch on a wall lies against its side shut and against its hinge open.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void hullDoorsOpenByHandRedstoneAndScript(GameTestHelper helper) {
        BlockPos floor = new BlockPos(275_836, 80, 0);
        NaniteGameTests.inLoadedArea(helper, floor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState(), 3);
            BlockPos lower = floor.above();
            BlockPos upper = lower.above();
            level.setBlock(lower, ModBlocks.HULL_DOOR.get().defaultBlockState(), 3);
            level.setBlock(upper, ModBlocks.HULL_DOOR.get().defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, lower.getX() + 0.5, lower.getY(), lower.getZ() + 2.5);
            try {
                helper.assertTrue(!com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(lower)), "a new door is shut");
                level.getBlockState(lower).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(lower), net.minecraft.core.Direction.SOUTH, lower, false));
                helper.assertTrue(com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(lower)) && com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(upper)),
                        "a hand opens both halves");
                helper.assertTrue(com.voidreclaimer.hull.HullDoors.setOpen(level, upper, false) && !com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(lower)),
                        "a script shuts it from either half");
                level.setBlock(lower.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.assertTrue(com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(lower)) && com.voidreclaimer.hull.HullDoors.isPowered(level.getBlockState(lower)),
                        "redstone opens it");
                helper.assertTrue(!com.voidreclaimer.hull.HullDoors.setOpen(level, lower, false) && com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(lower)),
                        "a script can't shut it against redstone");
                level.removeBlock(lower.east(), false);
                helper.assertTrue(!com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(lower)), "without the signal it shuts");

                // A hatch on a wall: shut against the north face, hinged at the top.
                BlockPos hatch = floor.offset(-2, 1, 0);
                level.setBlock(hatch, ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(com.voidreclaimer.hull.HullHatchBlock.SIDE, net.minecraft.core.Direction.NORTH)
                        .setValue(com.voidreclaimer.hull.HullHatchBlock.HINGE, net.minecraft.core.Direction.UP), 3);
                var shut = level.getBlockState(hatch).getShape(level, hatch);
                helper.assertTrue(shut.max(net.minecraft.core.Direction.Axis.Z) <= 3.0 / 16 + 1e-6 && shut.max(net.minecraft.core.Direction.Axis.Y) >= 1 - 1e-6,
                        "a shut wall hatch lies against its wall: " + shut.bounds());
                level.getBlockState(hatch).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(hatch), net.minecraft.core.Direction.SOUTH, hatch, false));
                var open = level.getBlockState(hatch).getShape(level, hatch);
                helper.assertTrue(com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(hatch)) && open.min(net.minecraft.core.Direction.Axis.Y) >= 13.0 / 16 - 1e-6,
                        "an open wall hatch swings up against its hinge: " + open.bounds());
                helper.assertTrue(com.voidreclaimer.hull.HullDoors.setOpen(level, hatch, false) && !com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(hatch)), "a script shuts it");
                level.setBlock(hatch.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.assertTrue(com.voidreclaimer.hull.HullDoors.isOpen(level.getBlockState(hatch)) && !com.voidreclaimer.hull.HullDoors.setOpen(level, hatch, false),
                        "redstone opens a hatch and holds it");
                level.removeBlock(hatch.west(), false);

                // Placing: it lies across the look, on the near side, and hinges on the block it went against.
                player.setYRot(180f);
                player.setYHeadRot(180f);
                player.setXRot(90f);
                var downward = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HULL_HATCH.get()), new net.minecraft.world.phys.BlockHitResult(
                                net.minecraft.world.phys.Vec3.atCenterOf(floor), net.minecraft.core.Direction.EAST, floor, false));
                BlockState inFloor = ModBlocks.HULL_HATCH.get().getStateForPlacement(downward);
                helper.assertTrue(inFloor.getValue(com.voidreclaimer.hull.HullHatchBlock.SIDE) == net.minecraft.core.Direction.UP
                        && inFloor.getValue(com.voidreclaimer.hull.HullHatchBlock.HINGE) == net.minecraft.core.Direction.WEST,
                        "looking down into a floor it lies flush on top, hinged on the floor beside it: " + inFloor);
                player.setXRot(0f);
                var ahead = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HULL_HATCH.get()), new net.minecraft.world.phys.BlockHitResult(
                                net.minecraft.world.phys.Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false));
                BlockState inWall = ModBlocks.HULL_HATCH.get().getStateForPlacement(ahead);
                helper.assertTrue(inWall.getValue(com.voidreclaimer.hull.HullHatchBlock.SIDE) == net.minecraft.core.Direction.SOUTH
                        && inWall.getValue(com.voidreclaimer.hull.HullHatchBlock.HINGE) == net.minecraft.core.Direction.DOWN,
                        "looking north at a wall it stands on the near side, hinged on the block below: " + inWall);
            } finally {
                TestPlayers.remove(player);
            }
            BlockPos.betweenClosed(floor.offset(-3, 0, -1), floor.offset(2, 3, 1)).forEach(p -> level.removeBlock(p, false));
            helper.succeed();
        });
    }

    /**
     * Sliding Hatches join into one door (the owner's answer of 2026-11-04): touching hatches across the same axis that slide the same
     * way open and shut as one, and open they are empty, so a ship passes. One with another slide or axis stays apart. A signal at any
     * block holds the door open, and a script can't shut it then. A hatch placed beside a door slides as the door does.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void slidingHatchesJoinIntoOneDoor(GameTestHelper helper) {
        BlockPos corner = new BlockPos(275_844, 80, 0);
        NaniteGameTests.inLoadedArea(helper, corner.offset(1, 1, 0), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState east = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS, net.minecraft.core.Direction.Axis.Z)
                    .setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, net.minecraft.core.Direction.EAST);
            List<BlockPos> door = new ArrayList<>();
            for (int x = 0; x < 3; x++) {
                for (int y = 0; y < 2; y++) {
                    door.add(corner.offset(x, y, 0));
                    level.setBlock(corner.offset(x, y, 0), east, 3);
                }
            }
            BlockPos otherSlide = corner.west();
            level.setBlock(otherSlide, east.setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, net.minecraft.core.Direction.WEST), 3);
            BlockPos otherAxis = corner.east(3);
            level.setBlock(otherAxis, east.setValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS, net.minecraft.core.Direction.Axis.X), 3);
            helper.assertTrue(com.voidreclaimer.hull.SlidingHatches.door(level, corner).size() == 6, "the door should be six hatches: "
                    + com.voidreclaimer.hull.SlidingHatches.door(level, corner));
            helper.assertTrue(com.voidreclaimer.hull.HullDoors.setOpen(level, corner.offset(2, 1, 0), true), "a script opens the door from any block");
            for (BlockPos at : door) {
                BlockState state = level.getBlockState(at);
                helper.assertTrue(state.getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN) && state.getCollisionShape(level, at).isEmpty(),
                        "every block of the door opens and lets a ship through: " + at);
                var hatch = (com.voidreclaimer.hull.SlidingHatchBlockEntity) level.getBlockEntity(at);
                helper.assertTrue(hatch.travel() == 3 && hatch.movedAt() == level.getGameTime(), "each panel slides the door's width, 3: " + hatch.travel());
            }
            helper.assertTrue(!level.getBlockState(otherSlide).getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN)
                    && !level.getBlockState(otherAxis).getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN), "hatches with another slide or axis stay shut");
            level.setBlock(corner.offset(1, -1, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(com.voidreclaimer.hull.HullDoors.isPowered(level, corner.offset(2, 1, 0)) && !com.voidreclaimer.hull.HullDoors.setOpen(level, corner, false),
                    "a signal at one block holds the whole door open against a script");
            level.removeBlock(corner.offset(1, -1, 0), false);
            helper.assertTrue(door.stream().noneMatch(at -> level.getBlockState(at).getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN)),
                    "when the last signal goes the door shuts");
            helper.assertTrue(!level.getBlockState(corner).getCollisionShape(level, corner).isEmpty(), "shut, it stops a ship again");

            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, corner.getX() + 0.5, corner.getY(), corner.getZ() + 3.5);
            try {
                level.getBlockState(corner).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(corner), net.minecraft.core.Direction.SOUTH, corner, false));
                helper.assertTrue(door.stream().allMatch(at -> level.getBlockState(at).getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN)), "a hand opens the whole door");
                player.setYRot(180f);
                player.setYHeadRot(180f);
                player.setXRot(0f);
                var above = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SLIDING_HATCH.get()), new net.minecraft.world.phys.BlockHitResult(
                                net.minecraft.world.phys.Vec3.atCenterOf(corner.above()), net.minecraft.core.Direction.UP, corner.above(), false));
                BlockState placed = ModBlocks.SLIDING_HATCH.get().getStateForPlacement(above);
                helper.assertTrue(placed.getValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS) == net.minecraft.core.Direction.Axis.Z
                        && placed.getValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE) == net.minecraft.core.Direction.EAST,
                        "a hatch placed on a door slides as the door does: " + placed);
                // Take the column nearest the wall out: the rest of the door, still open, now slides two blocks.
                level.removeBlock(corner.offset(2, 0, 0), false);
                level.removeBlock(corner.offset(2, 1, 0), false);
                var left = (com.voidreclaimer.hull.SlidingHatchBlockEntity) level.getBlockEntity(corner);
                helper.assertTrue(left.travel() == 2 && left.target() == 1f && level.getBlockState(corner).getValue(com.voidreclaimer.hull.SlidingHatchBlock.OPEN),
                        "a door that loses a column works out its new width and stays open: travel " + left.travel() + ", target " + left.target());
            } finally {
                TestPlayers.remove(player);
            }
            BlockPos.betweenClosed(corner.offset(-1, -1, 0), corner.offset(3, 2, 0)).forEach(p -> level.removeBlock(p, false));
            helper.succeed();
        });
    }

    /**
     * A 16 x 16 Iris Hatch on a floor, the biggest there is (the owner's answer of 2026-11-04: big enough for a shuttle): its 256
     * segments are one iris, drawn by one of them; half open, the middle lets things through and the corners don't; fully open, every
     * segment is clear. A signal at one segment holds it open against a script.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSixteenBySixteenIrisClearsForAShuttle(GameTestHelper helper) {
        BlockPos corner = new BlockPos(275_872, 80, 0);
        NaniteGameTests.inLoadedArea(helper, corner.offset(8, 0, 8), 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState floor = ModBlocks.IRIS_HATCH.get().defaultBlockState().setValue(com.voidreclaimer.hull.IrisHatchBlock.AXIS, net.minecraft.core.Direction.Axis.Y);
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    level.setBlock(corner.offset(x, 0, z), floor, 3);
                }
            }
            helper.assertTrue(com.voidreclaimer.hull.IrisHatches.door(level, corner).size() == 256, "256 segments should be one iris");
            helper.assertTrue(com.voidreclaimer.hull.IrisHatches.setOpenness(level, corner.offset(5, 0, 9), 0.5f, null), "a script opens it halfway");
            BlockPos middle = corner.offset(7, 0, 7);
            helper.assertTrue(level.getBlockState(middle).getValue(com.voidreclaimer.hull.IrisHatchBlock.OPEN)
                    && level.getBlockState(middle).getCollisionShape(level, middle).isEmpty(), "half open, the middle lets things through");
            helper.assertTrue(!level.getBlockState(corner).getValue(com.voidreclaimer.hull.IrisHatchBlock.OPEN), "half open, a corner is still shut");
            long drawers = 0;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    var segment = (com.voidreclaimer.hull.IrisHatchBlockEntity) level.getBlockEntity(corner.offset(x, 0, z));
                    helper.assertTrue(segment.width() == 16 && segment.height() == 16 && segment.across() == x && segment.up() == z,
                            "each segment knows its place in the 16 x 16: " + x + ", " + z + " reads " + segment.across() + ", " + segment.up());
                    drawers += segment.drawer() ? 1 : 0;
                }
            }
            helper.assertTrue(drawers == 1, "one segment draws the whole iris, not " + drawers);
            helper.assertTrue(com.voidreclaimer.hull.HullDoors.setOpen(level, middle, true), "a script opens it fully");
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    BlockPos at = corner.offset(x, 0, z);
                    helper.assertTrue(level.getBlockState(at).getCollisionShape(level, at).isEmpty(), "fully open, every segment is clear for a shuttle: " + at);
                }
            }
            helper.assertTrue(com.voidreclaimer.hull.HullDoors.setOpen(level, middle, false), "and shuts");
            level.setBlock(corner.offset(15, 1, 15), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(com.voidreclaimer.hull.HullDoors.isOpen(level, middle) && com.voidreclaimer.hull.HullDoors.isPowered(level, middle)
                    && !com.voidreclaimer.hull.HullDoors.setOpen(level, middle, false), "a signal at one corner holds the whole iris open");
            level.removeBlock(corner.offset(15, 1, 15), false);
            helper.assertTrue(!com.voidreclaimer.hull.HullDoors.isOpen(level, middle), "without it the iris shuts");
            BlockPos.betweenClosed(corner, corner.offset(15, 0, 15)).forEach(p -> level.removeBlock(p, false));
            helper.succeed();
        });
    }

    /** The paints are paint only: each weighs and breaks as a Hull Plate does, in every shape, and eight plates and a dye make eight. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void paintedPlatesAreHullPlatesInColour(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_920, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var standard = ModBlocks.HULL.get(HullGrade.STANDARD.name());
            double plate = mass(level, pos, standard.block().get().defaultBlockState());
            float hardness = standard.block().get().defaultBlockState().getDestroySpeed(level, pos);
            List<String> seen = new ArrayList<>();
            for (HullGrade paint : HullGrade.PAINTS) {
                var set = ModBlocks.HULL.get(paint.name());
                double block = mass(level, pos, set.block().get().defaultBlockState());
                double slab = mass(level, pos, set.slab().get().defaultBlockState());
                double doubled = mass(level, pos, set.slab().get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
                double stairs = mass(level, pos, set.stairs().get().defaultBlockState());
                seen.add(paint.name() + ": " + block + " (slab " + slab + ", double " + doubled + ", stairs " + stairs + ")");
                helper.assertTrue(Math.abs(block - plate) < 1e-6 && Math.abs(slab - plate / 2) < 1e-6 && Math.abs(doubled - plate) < 1e-6
                        && Math.abs(stairs - plate) < 1e-6, "paint should weigh as a plate's " + plate + ": " + seen);
                helper.assertTrue(set.block().get().defaultBlockState().getDestroySpeed(level, pos) == hardness, paint.name() + " should break as a plate does");
                var recipe = level.getRecipeManager().byKey(VoidReclaimer.id("hull/" + paint.name())).orElse(null);
                helper.assertTrue(recipe != null && recipe.value().getResultItem(level.registryAccess()).getCount() == 8, "no dye recipe for " + paint.name());
            }
            var hazard = level.getRecipeManager().byKey(VoidReclaimer.id("replicator/hazard_plating")).orElse(null);
            helper.assertTrue(hazard != null && hazard.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe recipe
                    && recipe.milestone().equals(com.voidreclaimer.replicator.Milestones.FIRST_STRUCTURE), "no Replicator hazard plate at First Structure");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * Frames and trusses, a ship's skeleton: a frame is lighter than a Hull Plate and harder, and lies along the axis it was placed on;
     * a truss is lighter still and see-through. Neither is crash-proof.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void framesAreStrongAndTrussesLight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_828, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState plateState = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState();
            double plate = mass(level, pos, plateState);
            float plateHardness = plateState.getDestroySpeed(level, pos);
            BlockState sideways = ModBlocks.HULL_FRAME.get().defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X);
            double frame = mass(level, pos, sideways);
            helper.assertTrue(level.getBlockState(pos).getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) == net.minecraft.core.Direction.Axis.X, "a frame keeps its axis");
            float frameHardness = level.getBlockState(pos).getDestroySpeed(level, pos);
            double truss = mass(level, pos, ModBlocks.HULL_TRUSS.get().defaultBlockState());
            BlockState placed = level.getBlockState(pos);
            String seen = "plate " + plate + " (" + plateHardness + "), frame " + frame + " (" + frameHardness + "), truss " + truss;
            helper.assertTrue(frame < plate && frameHardness > plateHardness, "a frame should be lighter and harder than a plate: " + seen);
            helper.assertTrue(truss > 0 && truss < frame, "a truss should be lighter than a frame: " + seen);
            helper.assertTrue(!placed.canOcclude() && placed.getLightBlock(level, pos) == 0, "a truss should be see-through");
            double heavyCrash = CrashRules.hardness(30.0, 1000.0, Config.CRASH_SAFE_SPEED.get());
            helper.assertTrue(frameHardness < heavyCrash && !sideways.is(ModBlocks.CRASH_PROOF), "a frame is not crash-proof: " + seen);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A ship light shines only on Forge Energy (the owner's answer of 2026-11-04): dark when new, lit on a little power and dark again
     * when it runs out; a redstone signal holds it off and costs nothing; switched off it goes dark at once.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShipLightShinesOnlyOnPower(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_808, 80, 0);
        int step = com.voidreclaimer.hull.LightPower.STEP;
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            var light = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(pos);
            int perStep = com.voidreclaimer.hull.LightPower.stepCost(light.energyPerTick());
            helper.runAfterDelay(2 * step, () -> {
                helper.assertTrue(!light.isLit() && level.getBlockState(pos).getLightEmission(level, pos) == 0, "a new light should be dark");
                light.energy().receiveEnergy(perStep * 2 + perStep / 2, false);
                helper.runAfterDelay(step + 1, () -> {
                    helper.assertTrue(light.isLit() && level.getBlockState(pos).getLightEmission(level, pos) == 15, "two steps' power should light it: " + light.storedEnergy());
                    helper.runAfterDelay(3 * step, () -> {
                        helper.assertTrue(!light.isLit() && light.storedEnergy() < perStep, "it should go dark when the power runs out: " + light.storedEnergy());
                        light.energy().receiveEnergy(light.energyCapacity(), false);
                        helper.runAfterDelay(step + 1, () -> {
                            helper.assertTrue(light.isLit(), "full, it should shine");
                            level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                            int held = light.storedEnergy();
                            helper.assertTrue(!light.isLit() && light.heldByRedstone(), "a redstone signal should switch it off at once");
                            helper.runAfterDelay(2 * step + 1, () -> {
                                helper.assertTrue(!light.isLit() && light.storedEnergy() == held, "held off, it stays dark and spends nothing: " + held + " -> " + light.storedEnergy());
                                level.removeBlock(pos.above(), false);
                                helper.runAfterDelay(step + 1, () -> {
                                    helper.assertTrue(light.isLit() && !light.heldByRedstone(), "without the signal it shines again");
                                    light.setOn(false);
                                    helper.assertTrue(!light.isLit(), "switched off, it goes dark at once");
                                    helper.runAfterDelay(step + 1, () -> {
                                        helper.assertTrue(!light.isLit(), "switched off, it stays dark");
                                        level.removeBlock(pos, false);
                                        helper.succeed();
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /** Touching lights share their power, so one cable at the end lights a row; a light past a gap gets none. Strips are thin and light. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void lightsShareTheirPowerAlongARow(GameTestHelper helper) {
        BlockPos start = new BlockPos(275_812, 80, 0);
        NaniteGameTests.inLoadedArea(helper, start.offset(4, 0, 0), 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double plate = mass(level, start, ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState());
            double lamp = mass(level, start, ModBlocks.HULL_LAMP.get().defaultBlockState());
            double strip = mass(level, start, ModBlocks.LIGHT_STRIP.get().defaultBlockState());
            helper.assertTrue(lamp < plate && strip < lamp && strip > 0, "masses: plate " + plate + ", lamp " + lamp + ", strip " + strip);
            BlockState flat = ModBlocks.LIGHT_STRIP.get().defaultBlockState();
            level.setBlock(start, flat, 3);
            helper.assertTrue(level.getBlockState(start).getShape(level, start).max(net.minecraft.core.Direction.Axis.Y) <= 2.0 / 16.0 + 1e-6, "a strip should be thin");
            List<com.voidreclaimer.hull.ShipLightBlockEntity> row = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                level.setBlock(start.offset(i, 0, 0), flat, 3);
                row.add((com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(start.offset(i, 0, 0)));
            }
            BlockPos past = start.offset(7, 0, 0);
            level.setBlock(past, flat, 3);
            var alone = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(past);
            // A cable feeds the first light, as much as it takes, every tick. (Not helper.onEachTick: called from a scheduled task, its
            // 400 new entries rehash the map GameTestInfo is walking, and the running task runs again.)
            feed(helper, row.get(0), 15 * com.voidreclaimer.hull.LightPower.STEP);
            helper.runAfterDelay(15 * com.voidreclaimer.hull.LightPower.STEP, () -> {
                List<Integer> stored = row.stream().map(com.voidreclaimer.hull.ShipLightBlockEntity::storedEnergy).toList();
                helper.assertTrue(row.stream().allMatch(com.voidreclaimer.hull.ShipLightBlockEntity::isLit), "the whole row should shine: " + stored);
                helper.assertTrue(!alone.isLit() && alone.storedEnergy() == 0, "a light past a gap gets nothing: " + alone.storedEnergy());
                BlockPos.betweenClosed(start, past).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /** Fills {@code light} every tick for {@code ticks} ticks, as a cable would. */
    private static void feed(GameTestHelper helper, com.voidreclaimer.hull.ShipLightBlockEntity light, int ticks) {
        light.energy().receiveEnergy(Integer.MAX_VALUE, false);
        if (ticks > 0) {
            helper.runAfterDelay(1, () -> feed(helper, light, ticks - 1));
        }
    }

    /** Where they come from: basic plates, viewports and grating from the Replicator at First Structure, the better plates from the Fabricator at Expansion. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hullPlatingRecipesOpenAsPlanned(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        var replicated = level.getRecipeManager().byKey(VoidReclaimer.id("replicator/hull_plating")).orElse(null);
        helper.assertTrue(replicated != null && replicated.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe recipe
                && recipe.milestone().equals(com.voidreclaimer.replicator.Milestones.FIRST_STRUCTURE), "no Replicator plating at First Structure: " + replicated);
        for (String name : List.of("light_alloy_plating", "armored_plating")) {
            var holder = com.voidreclaimer.fabricator.Fabricator.fabricating(level, VoidReclaimer.id("fabricator/" + name));
            helper.assertTrue(holder != null && holder.value().milestone().equals(java.util.Optional.of(com.voidreclaimer.replicator.Milestones.EXPANSION)),
                    "no Fabricator " + name + " at Expansion");
        }
        var lamp = level.getRecipeManager().byKey(VoidReclaimer.id("replicator/hull_lamp")).orElse(null);
        helper.assertTrue(lamp != null && lamp.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe recipe
                && recipe.milestone().equals(com.voidreclaimer.replicator.Milestones.DIVERSIFIED), "no Replicator lamp at Diversified: " + lamp);
        for (String name : List.of("viewport", "deck_grating", "hull_frame", "hull_truss")) {
            var holder = level.getRecipeManager().byKey(VoidReclaimer.id("replicator/" + name)).orElse(null);
            helper.assertTrue(holder != null && holder.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe recipe
                    && recipe.milestone().equals(com.voidreclaimer.replicator.Milestones.FIRST_STRUCTURE), "no Replicator " + name + " at First Structure: " + holder);
        }
        helper.assertTrue(level.getRecipeManager().byKey(VoidReclaimer.id("create/hull/deck_grating")).isPresent()
                && level.getRecipeManager().byKey(VoidReclaimer.id("create/hull/hull_truss")).isPresent()
                && level.getRecipeManager().byKey(VoidReclaimer.id("hull/viewport_pane")).isPresent(), "no saw grating or truss, or viewport panes");
        helper.assertTrue(level.getRecipeManager().byKey(VoidReclaimer.id("hull/hull_plating_slab")).isPresent()
                && level.getRecipeManager().byKey(VoidReclaimer.id("hull/armored_plating_stairs_cut")).isPresent(), "no slab or stairs recipes");
        helper.succeed();
    }
}
