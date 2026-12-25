package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
     * half its block, a double slab the whole, straight stairs three quarters. Hardness against the crash rules: light alloy goes to fast debris, armored stands up to
     * the fastest debris even flown into, and a heavy ship's hard crash still breaks it, as nothing is crash-proof.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hullGradesWeighAndBreakAsDesigned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
                helper.assertTrue(Math.abs(slab - block / 2) < 1e-6 && Math.abs(doubled - block) < 1e-6 && Math.abs(stairs - block * 0.75) < 1e-6, "shapes' masses: " + seen);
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
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
        TestAreas.inLoadedArea(helper, floor, 3, () -> {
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
        TestAreas.inLoadedArea(helper, corner.offset(1, 1, 0), 4, () -> {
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
                helper.assertTrue(handFinds(level, at, state.getValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS)),
                        "open, a hand's look still finds the hatch to shut it: " + at);
                var hatch = (com.voidreclaimer.hull.SlidingHatchBlockEntity) level.getBlockEntity(at);
                helper.assertTrue(hatch.travel() == 3 && hatch.movedAt() == level.getGameTime(), "each panel slides the door's width, 3: " + hatch.travel());
                int beyond = com.voidreclaimer.hull.SlidingHatches.beyond(level, at, state);
                helper.assertTrue(beyond == corner.getX() + 2 - at.getX(), "a panel is drawn as far as the frame, past the rest of its row and no other hatch: "
                        + beyond + " blocks at " + at);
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
                helper.assertTrue(com.voidreclaimer.hull.SlidingHatches.beyond(level, corner, level.getBlockState(corner)) == 1, "and its frame is a block nearer");
            } finally {
                TestPlayers.remove(player);
            }
            BlockPos.betweenClosed(corner.offset(-1, -1, 0), corner.offset(3, 2, 0)).forEach(p -> level.removeBlock(p, false));
            helper.succeed();
        });
    }

    /**
     * A Hangar Door (the owner's answers of 2026-12-25), three wide and four high, folding up: open, its whole opening is clear, half open its lower
     * two rows are; it joins no Sliding Hatch. A plate in hand paints every block of it and is kept, a leaf placed into it folds and looks as
     * the rest, a wrench sets two halves, and with a block in front of the door they fold in a zigzag instead until it is gone.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHangarDoorClearsItsOpeningAndTakesPaint(GameTestHelper helper) {
        BlockPos corner = new BlockPos(276_640, 80, 0);
        TestAreas.inLoadedArea(helper, corner.offset(1, 1, 0), 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState up = ModBlocks.HANGAR_DOOR.get().defaultBlockState().setValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS, net.minecraft.core.Direction.Axis.Z)
                    .setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, net.minecraft.core.Direction.UP);
            for (int y = 3; y >= 0; y--) {
                for (int x = 0; x < 3; x++) {
                    if (x + y > 0) {
                        level.setBlock(corner.offset(x, y, 0), up, 3);
                        up.getBlock().setPlacedBy(level, corner.offset(x, y, 0), up, null, net.minecraft.world.item.ItemStack.EMPTY);
                    }
                }
            }
            level.setBlock(corner.west(), ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS,
                    net.minecraft.core.Direction.Axis.Z).setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, net.minecraft.core.Direction.UP), 3);
            // In the door's own world: a wrench acts in the world its player is in.
            var player = TestPlayers.survivalInDeepSpace(helper, corner.getX() + 1.5, corner.getY() + 1, corner.getZ() + 3.5);
            BlockPos middle = corner.offset(1, 1, 0);
            var hit = new net.minecraft.world.phys.BlockHitResult(middle.getCenter(), net.minecraft.core.Direction.SOUTH, middle, false);
            var plate = new net.minecraft.world.item.ItemStack(ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.CYAN.name()).block().get(), 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, plate);
            level.getBlockState(middle).useItemOn(plate, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(plate.getCount() == 2, "the plate is kept");
            // Clicked on its south side, a wrench folds it out to the north, away from the hand.
            // The whole click, as the game gives it: the door is asked before the wrench is, and must not open.
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.simibubi.create.AllItems.WRENCH.asStack());
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(com.voidreclaimer.hull.SlidingHatches.target(level, middle) == 0f, "the wrench opened the door");
            TestPlayers.remove(player);
            level.setBlock(corner, up, 3);
            up.getBlock().setPlacedBy(level, corner, up, null, net.minecraft.world.item.ItemStack.EMPTY);
            var door = com.voidreclaimer.hull.SlidingHatches.door(level, corner);
            helper.assertTrue(door.size() == 12, "twelve leaves are one door, and no Sliding Hatch joins it: " + door.size());
            for (BlockPos at : door) {
                helper.assertTrue(level.getBlockState(at).getValue(com.voidreclaimer.hull.HangarDoorBlock.FOLD) == com.voidreclaimer.hull.DoorFold.HALVES_BACK, "all of it folds in halves to the north: " + at);
                helper.assertTrue(level.getBlockEntity(at) instanceof com.voidreclaimer.hull.HangarDoorBlockEntity leaf && leaf.paint().equals(com.voidreclaimer.hull.HullGrade.CYAN.name()), "all of it is cyan: " + at);
            }
            com.voidreclaimer.hull.SlidingHatches.setOpenness(level, corner, 0.5f, null);
            helper.assertTrue(level.getBlockState(corner.above()).getCollisionShape(level, corner.above()).isEmpty()
                    && !level.getBlockState(corner.above(2)).getCollisionShape(level, corner.above(2)).isEmpty(), "half open, its lower two rows are clear");
            com.voidreclaimer.hull.SlidingHatches.setOpenness(level, corner, 1f, null);
            for (BlockPos at : door) {
                helper.assertTrue(level.getBlockState(at).getCollisionShape(level, at).isEmpty(), "open, nothing is left in the opening: " + at);
            }
            helper.assertTrue(level.getBlockEntity(corner) instanceof com.voidreclaimer.hull.HangarDoorBlockEntity leaf && leaf.fold().halves(), "with nothing in front it folds in halves");
            com.voidreclaimer.hull.SlidingHatches.setOpen(level, corner, false, null);
            helper.runAfterDelay(80, () -> {
                BlockPos ahead = corner.offset(2, 2, -2);
                level.setBlock(ahead, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                com.voidreclaimer.hull.SlidingHatches.setOpen(level, corner, true, null);
                helper.assertTrue(level.getBlockEntity(corner) instanceof com.voidreclaimer.hull.HangarDoorBlockEntity leaf && !leaf.fold().halves(), "a block two in front is in the way of halves");
                level.removeBlock(ahead, false);
                BlockPos.betweenClosed(corner.offset(-1, 0, 0), corner.offset(3, 4, 0)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /**
     * A Sliding Hatch door is drawn by the chunk mesh, as a model, only while it is shut and still (the owner's answer of 2026-12-01, row
     * n1201d-perf-hatch-mesh): from the start, and again once its slide back is done, not while it is open, at rest partway or on its way
     * shut. Its panels hide the edges they share with the next block of their door, never their faces, nor an edge against a hatch of
     * another door or one letting things through.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSlidingHatchDoorIsShutAndStillOnlyOnceItsSlideIsDone(GameTestHelper helper) {
        BlockPos corner = new BlockPos(277_400, 80, 0);
        TestAreas.inLoadedArea(helper, corner.offset(1, 1, 0), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState east = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS, net.minecraft.core.Direction.Axis.Z)
                    .setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, net.minecraft.core.Direction.EAST);
            List<BlockPos> door = List.of(corner, corner.east(), corner.above(), corner.east().above());
            door.forEach(at -> level.setBlock(at, east, 3));
            BlockPos otherDoor = corner.west();
            level.setBlock(otherDoor, east.setValue(com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, net.minecraft.core.Direction.WEST), 3);
            java.util.function.Function<BlockPos, com.voidreclaimer.hull.SlidingHatchBlockEntity> hatch =
                    at -> (com.voidreclaimer.hull.SlidingHatchBlockEntity) level.getBlockEntity(at);
            java.util.function.LongPredicate shutAndStill = tick -> door.stream().allMatch(at -> hatch.apply(at).isShutAndStill(tick));
            java.util.function.LongPredicate noneShutAndStill = tick -> door.stream().noneMatch(at -> hatch.apply(at).isShutAndStill(tick));

            helper.assertTrue(level.getBlockState(corner).getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL,
                    "a hatch is a model, so the chunk mesh can draw it");
            helper.assertTrue(shutAndStill.test(level.getGameTime()), "a door set down shut is shut and still");
            BlockState left = level.getBlockState(corner);
            helper.assertTrue(left.skipRendering(level.getBlockState(corner.east()), net.minecraft.core.Direction.EAST)
                    && left.skipRendering(level.getBlockState(corner.above()), net.minecraft.core.Direction.UP), "edges shared within a door are hidden");
            helper.assertTrue(!left.skipRendering(level.getBlockState(otherDoor), net.minecraft.core.Direction.WEST),
                    "an edge against a hatch of another door is drawn");
            helper.assertTrue(!left.skipRendering(left, net.minecraft.core.Direction.NORTH) && !left.skipRendering(left, net.minecraft.core.Direction.SOUTH),
                    "a panel's faces are never hidden");

            helper.assertTrue(com.voidreclaimer.hull.SlidingHatches.setOpen(level, corner, true, null), "the door opens");
            long opened = level.getGameTime();
            float slide = com.voidreclaimer.hull.DoorGroups.duration(2, 1f);
            helper.assertTrue(noneShutAndStill.test(opened) && noneShutAndStill.test(opened + (long) slide + 5), "opening, and open, it is not");
            BlockState openLeft = level.getBlockState(corner);
            helper.assertTrue(!openLeft.skipRendering(level.getBlockState(corner.east()), net.minecraft.core.Direction.EAST),
                    "open, the door's blocks hide no edges: " + openLeft);
            helper.runAfterDelay((long) slide + 2, () -> {
                long now = level.getGameTime();
                helper.assertTrue(noneShutAndStill.test(now), "open and at rest, it is not shut and still");
                helper.assertTrue(com.voidreclaimer.hull.SlidingHatches.setOpenness(level, corner, 0.5f, null), "sent halfway shut");
                helper.assertTrue(noneShutAndStill.test(level.getGameTime() + (long) slide * 4), "at rest partway, it is not");
                helper.assertTrue(com.voidreclaimer.hull.SlidingHatches.setOpen(level, corner, false, null), "then shut");
                long shut = level.getGameTime();
                float back = hatch.apply(corner).opennessAt(shut, 0f) * slide;
                helper.assertTrue(noneShutAndStill.test(shut) && noneShutAndStill.test(shut + (long) Math.ceil(back) - 1),
                        "on its way shut it is not, to the last tick of its slide back (" + back + " ticks)");
                helper.runAfterDelay((long) Math.ceil(back) + 1, () -> {
                    helper.assertTrue(shutAndStill.test(level.getGameTime()), "once its slide back is done it is shut and still again");
                    BlockPos.betweenClosed(corner.offset(-1, 0, 0), corner.offset(1, 1, 0)).forEach(p -> level.removeBlock(p, false));
                    helper.succeed();
                });
            });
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
        TestAreas.inLoadedArea(helper, corner.offset(8, 0, 8), 8, () -> {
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
                    helper.assertTrue(handFinds(level, at, level.getBlockState(at).getValue(com.voidreclaimer.hull.IrisHatchBlock.AXIS)),
                            "fully open, a hand's look still finds the segment to shut it: " + at);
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
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
                        && Math.abs(stairs - plate * 0.75) < 1e-6, "paint should weigh as a plate's " + plate + ": " + seen);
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
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
        TestAreas.inLoadedArea(helper, start.offset(4, 0, 0), 5, () -> {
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

    /**
     * A wired hull plate carries power (i007): a cable at one end of a run of plates lights a lamp that touches the far end and one on top of a
     * middle plate, and a lamp past a gap gets none. Power runs down the run, never back. A client is told a plate's charge.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRunOfWiredPlatesCarriesPowerToTheLampsItTouches(GameTestHelper helper) {
        BlockPos start = new BlockPos(276_500, 80, 0);
        TestAreas.inLoadedArea(helper, start.offset(5, 0, 0), 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<com.voidreclaimer.hull.WiredPlateBlockEntity> run = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                level.setBlock(start.offset(i, 0, 0), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                run.add((com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.offset(i, 0, 0)));
            }
            BlockPos far = start.offset(8, 0, 0);
            BlockPos side = start.offset(3, 1, 0);
            BlockPos gap = start.offset(10, 0, 0);
            for (BlockPos lamp : List.of(far, side, gap)) {
                level.setBlock(lamp, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            }
            // A cable feeds the first plate, as much as it takes, every tick.
            feedPlate(helper, run.get(0), 260);
            helper.runAfterDelay(260, () -> {
                var farLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(far);
                var sideLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(side);
                var gapLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(gap);
                List<Integer> stored = run.stream().map(com.voidreclaimer.hull.WiredPlateBlockEntity::storedEnergy).toList();
                helper.assertTrue(farLamp.isLit(), "the lamp at the far end of the run should shine: " + stored + ", the lamp holds " + farLamp.storedEnergy());
                helper.assertTrue(sideLamp.isLit(), "the lamp on a middle plate should shine: " + stored + ", the lamp holds " + sideLamp.storedEnergy());
                helper.assertTrue(!gapLamp.isLit() && gapLamp.storedEnergy() == 0, "a lamp past a gap gets nothing: " + gapLamp.storedEnergy());
                helper.assertTrue(stored.get(0) >= stored.get(7), "power runs down the run, not back: " + stored);
                // Create's goggles read the client's copy, which is told the charge (the known issue of 2026-11-14).
                var told = run.get(0).getUpdateTag(level.registryAccess());
                helper.assertTrue(stored.get(0) > 0 && told.getInt("energy") == stored.get(0), "the client is not told the plate's charge: " + told + ", it holds " + stored.get(0));
                BlockPos.betweenClosed(start, gap).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /**
     * A wired plate gives each lamp it touches an equal share (the owner's Build it on n1222z-idea-wired-plate-shares): with too little for
     * all of them, five lamps round one plate each get a fifth, and every one shines. The one below took it all before, and the rest were dark.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWiredPlateGivesEachLampItTouchesAnEqualShare(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_794_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2)).forEach(p -> level.removeBlock(p, false));
            level.setBlock(at, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            List<com.voidreclaimer.hull.ShipLightBlockEntity> lamps = new ArrayList<>();
            for (Direction side : Direction.values()) {
                if (side != Direction.WEST) {
                    level.setBlock(at.relative(side), ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
                    lamps.add((com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(at.relative(side)));
                }
            }
            var plate = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(at);
            // A lamp burns 1 FE a tick, so 80 each outlasts the wait.
            int given = 400;
            helper.assertTrue(plate.energy().receiveEnergy(given, false) == given, "the plate has no room for " + given);
            helper.runAfterDelay(20, () -> {
                List<Integer> held = lamps.stream().map(com.voidreclaimer.hull.ShipLightBlockEntity::storedEnergy).toList();
                int most = held.stream().mapToInt(Integer::intValue).max().orElse(0);
                int least = held.stream().mapToInt(Integer::intValue).min().orElse(0);
                int burnt = 20;
                helper.assertTrue(plate.storedEnergy() == 0, "the plate keeps " + plate.storedEnergy() + " from its lamps: " + held);
                // Each light burns in steps, on a tick of its own, so two may differ by one step's burning.
                int step = com.voidreclaimer.hull.LightPower.STEP;
                helper.assertTrue(most - least <= step && least >= given / 5 - burnt - step && most <= given / 5, "five lamps should share " + given + " evenly: " + held);
                helper.assertTrue(lamps.stream().allMatch(com.voidreclaimer.hull.ShipLightBlockEntity::isLit), "each of them should shine: " + held);
                BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /**
     * A wired conduit carries power round a bend (i007): a cable at one end of a run that goes along and then up lights a lamp on top of
     * its far end and a lamp beside a middle conduit, and not one past a gap. A conduit has an arm to each neighbour it joins (a conduit, a
     * lamp), whichever of the two was placed first, none to an empty side, and is the width of a post alone.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aBentRunOfWiredConduitsCarriesPowerAndHasArmsToWhatItJoins(GameTestHelper helper) {
        BlockPos start = new BlockPos(276_540, 80, 0);
        TestAreas.inLoadedArea(helper, start.offset(3, 0, 0), 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos top = start.offset(4, 4, 0);
            BlockPos side = start.offset(2, 0, 1);
            BlockPos gap = start.offset(6, 0, 0);
            BlockPos alone = start.offset(0, 0, -3);
            // The lamp over the far end is there before its conduit is, the one beside the middle comes after: an arm either way.
            level.setBlock(top, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            List<com.voidreclaimer.hull.WiredPlateBlockEntity> run = new ArrayList<>();
            List<BlockPos> cells = new ArrayList<>();
            for (int i = 0; i <= 4; i++) {
                cells.add(start.offset(i, 0, 0));
            }
            for (int up = 1; up <= 3; up++) {
                cells.add(start.offset(4, up, 0));
            }
            for (BlockPos cell : cells) {
                putConduit(level, cell);
                run.add((com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(cell));
            }
            level.setBlock(side, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            level.setBlock(gap, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            putConduit(level, alone);
            net.minecraft.world.level.block.state.BlockState corner = level.getBlockState(start.offset(4, 0, 0));
            net.minecraft.world.level.block.state.BlockState middle = level.getBlockState(start.offset(2, 0, 0));
            net.minecraft.world.level.block.state.BlockState end = level.getBlockState(start.offset(4, 3, 0));
            net.minecraft.world.level.block.state.BlockState first = level.getBlockState(start);
            helper.assertTrue(arms(corner).equals("up west"), "the corner joins the way up and the way back: " + arms(corner));
            helper.assertTrue(arms(first).equals("east"), "the first conduit joins only the next: " + arms(first));
            helper.assertTrue(arms(middle).equals("south west east"), "a conduit beside a lamp placed after it joins the lamp too: " + arms(middle));
            helper.assertTrue(arms(end).equals("down up"), "a conduit under a lamp placed before it joins it: " + arms(end));
            helper.assertTrue(arms(level.getBlockState(alone)).isEmpty(), "a conduit alone has no arms: " + arms(level.getBlockState(alone)));
            net.minecraft.world.phys.AABB post = level.getBlockState(alone).getShape(level, alone).bounds();
            helper.assertTrue(Math.abs(post.getXsize() - 0.375) < 1.0E-6 && Math.abs(post.getYsize() - 0.375) < 1.0E-6, "alone it is a post, not a block: " + post);
            // A cable feeds the first conduit, as much as it takes, every tick.
            feedPlate(helper, run.get(0), 300);
            helper.runAfterDelay(300, () -> {
                var topLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(top);
                var sideLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(side);
                var gapLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(gap);
                List<Integer> stored = run.stream().map(com.voidreclaimer.hull.WiredPlateBlockEntity::storedEnergy).toList();
                helper.assertTrue(topLamp.isLit(), "the lamp over the end of the bend should shine: " + stored + ", the lamp holds " + topLamp.storedEnergy());
                helper.assertTrue(sideLamp.isLit(), "the lamp beside a middle conduit should shine: " + stored + ", the lamp holds " + sideLamp.storedEnergy());
                helper.assertTrue(!gapLamp.isLit() && gapLamp.storedEnergy() == 0, "a lamp past a gap gets nothing: " + gapLamp.storedEnergy());
                BlockPos.betweenClosed(start.offset(-1, 0, -3), start.offset(7, 4, 1)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /**
     * A Hull Battery feeds what it touches (i099): a charged one lights a lamp on it and, through a run of wired plates, a lamp at the run's
     * far end, and evens out with an empty battery beside it. The plates fill only to the battery's share, so no power is traded back.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHullBatteryFeedsWhatItTouchesAndEvensOutWithAnother(GameTestHelper helper) {
        BlockPos start = new BlockPos(276_570, 80, 0);
        TestAreas.inLoadedArea(helper, start.offset(3, 0, 0), 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(start.offset(-1, -1, -1), start.offset(7, 2, 2)).forEach(p -> level.removeBlock(p, false));
            level.setBlock(start, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            level.setBlock(start.south(), ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            var full = (com.voidreclaimer.hull.HullBatteryBlockEntity) level.getBlockEntity(start);
            var empty = (com.voidreclaimer.hull.HullBatteryBlockEntity) level.getBlockEntity(start.south());
            full.changeStored(60_000);
            List<com.voidreclaimer.hull.WiredPlateBlockEntity> run = new ArrayList<>();
            for (int i = 1; i <= 4; i++) {
                level.setBlock(start.offset(i, 0, 0), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                run.add((com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.offset(i, 0, 0)));
            }
            BlockPos onTop = start.above();
            BlockPos far = start.offset(5, 0, 0);
            level.setBlock(onTop, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            level.setBlock(far, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            helper.runAfterDelay(200, () -> {
                var topLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(onTop);
                var farLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(far);
                List<Integer> stored = run.stream().map(com.voidreclaimer.hull.WiredPlateBlockEntity::storedEnergy).toList();
                String seen = "batteries " + full.storedEnergy() + " and " + empty.storedEnergy() + ", plates " + stored + ", lamps " + topLamp.storedEnergy() + " and " + farLamp.storedEnergy();
                helper.assertTrue(topLamp.isLit(), "the lamp on the battery should shine: " + seen);
                helper.assertTrue(farLamp.isLit(), "the lamp at the far end of the run should shine: " + seen);
                helper.assertTrue(empty.storedEnergy() > 15_000 && Math.abs(full.storedEnergy() - empty.storedEnergy()) <= 500, "the two batteries even out: " + seen);
                double share = (double) full.storedEnergy() / full.energyCapacity();
                for (var plate : run) {
                    helper.assertTrue((double) plate.storedEnergy() / plate.energyCapacity() <= share + 0.02, "a plate fills only to the battery's share, " + share + ": " + seen);
                }
                helper.assertTrue(stored.get(3) > 0, "the far plate is fed: " + seen);
                BlockPos.betweenClosed(start.offset(-1, -1, -1), start.offset(7, 2, 2)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /**
     * A run of wired plates charges a Hull Battery on it (i099) and still feeds the plates past it: the battery hangs off a middle plate on
     * a side that plate looks at before the next plate, and takes only what the plate leaves, so a lamp and a second battery at the far end
     * get their share too. It never fills past the plate it hangs on.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aRunOfWiredPlatesChargesAHullBatteryAndStillLightsTheLampPastIt(GameTestHelper helper) {
        BlockPos start = new BlockPos(276_700, 80, 0);
        TestAreas.inLoadedArea(helper, start.offset(4, 0, 0), 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(start.offset(-1, -1, -2), start.offset(9, 1, 1)).forEach(p -> level.removeBlock(p, false));
            List<com.voidreclaimer.hull.WiredPlateBlockEntity> run = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                level.setBlock(start.offset(i, 0, 0), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                run.add((com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.offset(i, 0, 0)));
            }
            // North of the fourth plate: a plate hands on in the order down, up, north, south, west, east, so the battery comes before the
            // next plate unless batteries are left to last.
            BlockPos at = start.offset(3, 0, -1);
            level.setBlock(at, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            var battery = (com.voidreclaimer.hull.HullBatteryBlockEntity) level.getBlockEntity(at);
            BlockPos far = start.offset(8, 0, 0);
            level.setBlock(far, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            BlockPos end = start.offset(7, 0, -1);
            level.setBlock(end, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            var endBattery = (com.voidreclaimer.hull.HullBatteryBlockEntity) level.getBlockEntity(end);
            // A cable feeds the first plate, as much as it takes, every tick.
            feedPlate(helper, run.get(0), 300);
            helper.runAfterDelay(300, () -> {
                var farLamp = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(far);
                List<Integer> stored = run.stream().map(com.voidreclaimer.hull.WiredPlateBlockEntity::storedEnergy).toList();
                String seen = "batteries " + battery.storedEnergy() + " (middle) and " + endBattery.storedEnergy() + " (end), plates " + stored + ", lamp " + farLamp.storedEnergy();
                helper.assertTrue(farLamp.isLit(), "the lamp past the battery should shine: " + seen);
                helper.assertTrue(battery.storedEnergy() > 2_000, "the run charges the battery: " + seen);
                helper.assertTrue(endBattery.storedEnergy() > 1_000, "the battery in the middle leaves the end its share: " + seen);
                double share = (double) battery.storedEnergy() / battery.energyCapacity();
                var hung = run.get(3);
                helper.assertTrue(share <= (double) hung.storedEnergy() / hung.energyCapacity() + 0.02, "the battery fills only to the plate's share: " + seen);
                BlockPos.betweenClosed(start.offset(-1, -1, -2), start.offset(9, 1, 1)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /**
     * A Hull Battery and a wired plate even out once and then trade nothing (i099): a plate that pushed into the battery as into a lamp, or
     * a battery that pushed into the plate, would hand the same power back and forth every step, and the plate's charge would never stand
     * still.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHullBatteryAndAPlateSettleAndThenStayStill(GameTestHelper helper) {
        BlockPos start = new BlockPos(276_900, 80, 0);
        TestAreas.inLoadedArea(helper, start, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(start.offset(-1, -1, -1), start.offset(1, 2, 1)).forEach(p -> level.removeBlock(p, false));
            level.setBlock(start, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            level.setBlock(start.above(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            var battery = (com.voidreclaimer.hull.HullBatteryBlockEntity) level.getBlockEntity(start);
            var plate = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.above());
            battery.changeStored(90_000);
            helper.runAfterDelay(60, () -> watchPlate(helper, plate, 40, new ArrayList<>(), seen -> {
                String text = "plate " + seen + ", battery " + battery.storedEnergy();
                int low = seen.stream().mapToInt(Integer::intValue).min().orElse(0);
                int high = seen.stream().mapToInt(Integer::intValue).max().orElse(0);
                helper.assertTrue(low > 1_500, "the battery fills the plate: " + text);
                helper.assertTrue(high - low <= 2, "once even, nothing is handed back and forth: " + text);
                double batteryShare = (double) battery.storedEnergy() / battery.energyCapacity();
                double plateShare = (double) plate.storedEnergy() / plate.energyCapacity();
                helper.assertTrue(Math.abs(batteryShare - plateShare) <= 0.01, "both end as full: " + text);
                BlockPos.betweenClosed(start.offset(-1, -1, -1), start.offset(1, 2, 1)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            }));
        });
    }

    /**
     * A wired plate serves the plates and lamps it touches before its batteries (i099), whatever side the battery is on: a plate with an
     * empty battery north of it (a side it looks at before east) still hands the next plate east its half first, so a battery being charged
     * never takes all a plate has while the run past it goes without.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWiredPlateServesTheNextPlateBeforeItsBattery(GameTestHelper helper) {
        BlockPos start = new BlockPos(277_100, 80, 0);
        TestAreas.inLoadedArea(helper, start, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(start.offset(-1, -1, -2), start.offset(2, 1, 1)).forEach(p -> level.removeBlock(p, false));
            level.setBlock(start, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            level.setBlock(start.east(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            level.setBlock(start.north(), ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            var first = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start);
            var next = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.east());
            var battery = (com.voidreclaimer.hull.HullBatteryBlockEntity) level.getBlockEntity(start.north());
            first.changeStored(400);
            helper.runAfterDelay(1, () -> watchPlate(helper, next, 12, new ArrayList<>(), seen -> {
                String text = "next plate " + seen + ", first plate " + first.storedEnergy() + ", battery " + battery.storedEnergy();
                int peak = seen.stream().mapToInt(Integer::intValue).max().orElse(0);
                // The next plate takes half of the 400 (about 200, or about 100 if it stepped back on the same tick). A plate that
                // charged its battery first would leave it about 4.
                helper.assertTrue(peak >= 80, "the next plate gets its share before the battery takes the rest: " + text);
                helper.assertTrue(battery.storedEnergy() > 0, "the battery is charged with what is left: " + text);
                BlockPos.betweenClosed(start.offset(-1, -1, -2), start.offset(2, 1, 1)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            }));
        });
    }

    /**
     * A wired plate pulls from a generator it touches (the owner's answer of 2026-11-16, "a run also pulls from a neighbour that offers
     * energy, at the rate it passes it on"): a stand-in that only gives, west of the first plate of two, fills the run at no more than the
     * rate a step, and all that leaves the generator is in the plates. A stand-in that gives and also takes, beside a plate of its own, is
     * never drained: pulling from it would trade the same power back and forth.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWiredPlatePullsFromAGeneratorButNotFromABatteryThatTakesToo(GameTestHelper helper) {
        BlockPos start = new BlockPos(277_300, 80, 0);
        TestAreas.inLoadedArea(helper, start, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(start.offset(-1, -1, -1), start.offset(5, 1, 2)).forEach(p -> level.removeBlock(p, false));
            BlockPos generator = start;
            level.setBlock(generator, net.minecraft.world.level.block.Blocks.LODESTONE.defaultBlockState(), 3);
            level.setBlock(start.east(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            putConduit(level, start.east(2));
            var first = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.east());
            var second = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(start.east(2));
            // Apart from the run, a plate with a stand-in beside it that both gives and takes.
            BlockPos lone = start.east(4);
            BlockPos battery = lone.south();
            level.setBlock(lone, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            level.setBlock(battery, net.minecraft.world.level.block.Blocks.LODESTONE.defaultBlockState(), 3);
            var alone = (com.voidreclaimer.hull.WiredPlateBlockEntity) level.getBlockEntity(lone);
            GameTestPack.HELD_ENERGY.put(generator.immutable(), 100_000);
            GameTestPack.GIVES_ONLY.add(generator.immutable());
            GameTestPack.HELD_ENERGY.put(battery.immutable(), 5_000);
            // Soon after the first steps: the plate asks for no more than the rate a step (a plate holds far more, so an ask for all its room is seen here)
            helper.runAfterDelay(6, () -> {
                int early = 100_000 - GameTestPack.HELD_ENERGY.getOrDefault(generator, 0);
                helper.assertTrue(early <= 2 * first.energyPerStep(), "two steps in, no more than the rate a step is pulled: the generator gave " + early
                        + " of a rate of " + first.energyPerStep() + " a step");
            });
            helper.runAfterDelay(60, () -> {
                int pulled = 100_000 - GameTestPack.HELD_ENERGY.getOrDefault(generator, 0);
                String seen = "generator gave " + pulled + ", plates " + first.storedEnergy() + " and " + second.storedEnergy() + ", lone plate " + alone.storedEnergy()
                        + ", battery " + GameTestPack.HELD_ENERGY.getOrDefault(battery, 0);
                helper.assertTrue(first.storedEnergy() > 0 && second.storedEnergy() > 0, "the run is filled from the generator, and hands it on: " + seen);
                helper.assertTrue(pulled == first.storedEnergy() + second.storedEnergy(), "all the generator gave is in the plates: " + seen);
                // 60 ticks are 15 steps, and the first plate steps at most 16 times in them
                helper.assertTrue(pulled <= 16 * first.energyPerStep(), "no more than the rate a step is pulled: " + seen);
                // Pulled from and handed straight back, it would end as it began: so what it was ever made to give out is counted, and is nothing.
                helper.assertTrue(alone.storedEnergy() == 0 && GameTestPack.HELD_ENERGY.getOrDefault(battery, 0) == 5_000
                        && GameTestPack.EXTRACTED.getOrDefault(battery, 0) == 0,
                        "a neighbour that also takes power is not pulled from: " + seen + ", it gave out " + GameTestPack.EXTRACTED.getOrDefault(battery, 0));
                GameTestPack.HELD_ENERGY.remove(generator.immutable());
                GameTestPack.HELD_ENERGY.remove(battery.immutable());
                GameTestPack.EXTRACTED.remove(generator.immutable());
                GameTestPack.EXTRACTED.remove(battery.immutable());
                GameTestPack.GIVES_ONLY.remove(generator.immutable());
                BlockPos.betweenClosed(start.offset(-1, -1, -1), start.offset(5, 1, 2)).forEach(p -> level.removeBlock(p, false));
                helper.succeed();
            });
        });
    }

    /** Reads {@code plate}'s charge every tick for {@code ticks} ticks into {@code seen}, then hands the list to {@code then}. */
    private static void watchPlate(GameTestHelper helper, com.voidreclaimer.hull.WiredPlateBlockEntity plate, int ticks, List<Integer> seen,
            java.util.function.Consumer<List<Integer>> then) {
        seen.add(plate.storedEnergy());
        if (ticks > 0) {
            helper.runAfterDelay(1, () -> watchPlate(helper, plate, ticks - 1, seen, then));
        } else {
            then.accept(seen);
        }
    }

    /** Puts a wired conduit at {@code pos} as a player's hand does: in the state placement gives it, with the arms to what is there. */
    private static void putConduit(ServerLevel level, BlockPos pos) {
        var context = new net.minecraft.world.item.context.BlockPlaceContext(level, null, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.WIRED_CONDUIT.get()),
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
        level.setBlock(pos, ModBlocks.WIRED_CONDUIT.get().getStateForPlacement(context), 3);
    }

    /** The sides {@code conduit} has an arm to, as words in the order of {@link net.minecraft.core.Direction#values()} (down, up, north, south, west, east). */
    private static String arms(net.minecraft.world.level.block.state.BlockState conduit) {
        List<String> sides = new ArrayList<>();
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            if (conduit.getValue(com.voidreclaimer.hull.WiredConduitBlock.side(direction))) {
                sides.add(direction.getName());
            }
        }
        return String.join(" ", sides);
    }

    /**
     * A dye colours a ship light (i008): it takes the dye's colour and uses one up in survival, the same dye again changes nothing and uses
     * none, a creative player keeps theirs, what is no dye does nothing, and the Light Strip takes a dye the same way. The light keeps what
     * it was: its lit state, its power and its block entity. Its goggles name the colour, each light its own, and a white light names none.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDyeColoursAShipLight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_960, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
            BlockPos strip = pos.east(2);
            level.setBlock(pos, ModBlocks.HULL_LAMP.get().defaultBlockState().setValue(com.voidreclaimer.hull.ShipLightBlock.LIT, true), 3);
            level.setBlock(strip, ModBlocks.LIGHT_STRIP.get().defaultBlockState(), 3);
            var light = (com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(pos);
            light.energy().receiveEnergy(300, false);
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.WHITE && colour(level, strip) == net.minecraft.world.item.DyeColor.WHITE, "a new light is white");
            helper.assertTrue(goggleColour(level, pos) == null, "a white light's goggles name no colour: " + goggleColour(level, pos));

            net.minecraft.world.item.ItemStack reds = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RED_DYE, 3);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, reds);
            helper.assertTrue(dye(player, level, pos).consumesAction(), "a dye used on a light is an action taken");
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.RED && reds.getCount() == 2, "red dye colours it and uses one up: " + colour(level, pos) + ", " + reds.getCount());
            helper.assertTrue(level.getBlockState(pos).getValue(com.voidreclaimer.hull.ShipLightBlock.LIT) && level.getBlockEntity(pos) == light && light.storedEnergy() == 300,
                    "dyeing keeps it lit, its block entity and its power: " + light.storedEnergy());
            helper.assertTrue("color.minecraft.red".equals(goggleColour(level, pos)), "the goggles name the light's colour: " + goggleColour(level, pos));

            helper.assertTrue(dye(player, level, pos).consumesAction(), "the same dye falls through to the readout, which takes the click");
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.RED && reds.getCount() == 2, "the same dye again changes nothing and is not used up: " + reds.getCount());

            net.minecraft.world.item.ItemStack blue = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BLUE_DYE);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, blue);
            dye(player, level, pos);
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.BLUE && blue.isEmpty(), "another dye recolours it, and the last one is used up");
            helper.assertTrue("color.minecraft.blue".equals(goggleColour(level, pos)), "the goggles follow a new colour: " + goggleColour(level, pos));

            net.minecraft.world.item.ItemStack stick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stick);
            dye(player, level, pos);
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.BLUE && stick.getCount() == 1, "what is no dye does nothing");

            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            net.minecraft.world.item.ItemStack limes = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LIME_DYE, 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, limes);
            dye(player, level, pos);
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.LIME && limes.getCount() == 2, "a creative player's dye is not used up: " + limes.getCount());

            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.ADVENTURE);
            net.minecraft.world.item.ItemStack purples = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PURPLE_DYE, 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, purples);
            dye(player, level, pos);
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.LIME && purples.getCount() == 2, "a player who may not build cannot dye it: " + colour(level, pos) + ", " + purples.getCount());

            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.world.item.ItemStack yellow = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.YELLOW_DYE, 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, yellow);
            dye(player, level, strip);
            helper.assertTrue(colour(level, strip) == net.minecraft.world.item.DyeColor.YELLOW && yellow.getCount() == 1 && colour(level, pos) == net.minecraft.world.item.DyeColor.LIME,
                    "a Light Strip takes a dye too, and only the one it was used on: " + colour(level, strip));
            helper.assertTrue("color.minecraft.yellow".equals(goggleColour(level, strip)) && "color.minecraft.lime".equals(goggleColour(level, pos)),
                    "each light's goggles name its own colour: " + goggleColour(level, strip) + ", " + goggleColour(level, pos));
            TestPlayers.remove(player);
            level.removeBlock(pos, false);
            level.removeBlock(strip, false);
            helper.succeed();
        });
    }

    /**
     * A pack makes another item a dye by tagging it {@code c:dyes/green}, which NeoForge's {@code DyeColor.getColor} reads: the GameTest pack tags
     * flint, and flint dyes a light and is used up as a dye is (the extension point in {@code docs/design/extension-points.md}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anItemTaggedAsADyeDyesAShipLight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_980, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
            level.setBlock(pos, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            net.minecraft.world.item.ItemStack flints = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FLINT, 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, flints);
            helper.assertTrue(dye(player, level, pos).consumesAction(), "a click with an item tagged as a dye is an action taken");
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.GREEN && flints.getCount() == 1,
                    "flint, tagged c:dyes/green by the GameTest pack, dyes the light green and is used up: " + colour(level, pos) + ", " + flints.getCount());
            TestPlayers.remove(player);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A dye in the off hand, with the main hand empty, dyes a light: a click tries the main hand first and the off hand only when that passes, so
     * the empty hand's readout must let it through. With nothing to dye, the empty hand still reads the light, and a dye of the light's own colour
     * in the off hand changes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDyeInTheOffHandDyesAShipLight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(276_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
            level.setBlock(pos, ModBlocks.HULL_LAMP.get().defaultBlockState(), 3);
            helper.assertTrue(click(player, level, pos) == net.minecraft.world.InteractionHand.MAIN_HAND, "an empty hand with nothing in the other did not read the light");

            net.minecraft.world.item.ItemStack reds = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RED_DYE, 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, reds);
            helper.assertTrue(click(player, level, pos) == net.minecraft.world.InteractionHand.OFF_HAND, "the click did not reach the off hand's dye");
            helper.assertTrue(colour(level, pos) == net.minecraft.world.item.DyeColor.RED && reds.getCount() == 1,
                    "a dye in the off hand did not colour the light and get used up: " + colour(level, pos) + ", " + reds.getCount());
            helper.assertTrue(click(player, level, pos) == net.minecraft.world.InteractionHand.MAIN_HAND && reds.getCount() == 1,
                    "a dye of the light's own colour in the off hand kept the empty hand from reading it, or was used: " + reds.getCount());
            TestPlayers.remove(player);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * A right-click on the block at {@code pos} as the game makes one: the main hand, then the off hand if the main hand's use took no action.
     * Which hand took it, or null if neither did.
     */
    private static net.minecraft.world.InteractionHand click(net.minecraft.server.level.ServerPlayer player, ServerLevel level, BlockPos pos) {
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.NORTH, pos, false);
        for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
            if (player.gameMode.useItemOn(player, level, player.getItemInHand(hand), hand, hit).consumesAction()) {
                return hand;
            }
        }
        return null;
    }

    /** What the player's main hand does to the block at {@code pos}, through the game mode as a click does. */
    private static net.minecraft.world.InteractionResult dye(net.minecraft.server.level.ServerPlayer player, ServerLevel level, BlockPos pos) {
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.NORTH, pos, false);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        return player.gameMode.useItemOn(player, level, player.getItemInHand(hand), hand, hit);
    }

    private static net.minecraft.world.item.DyeColor colour(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(com.voidreclaimer.hull.ShipLightBlock.COLOR);
    }

    /** The colour a light's goggles "Colour:" line names, as the colour's lang key, or null when the light has no such line. */
    private static String goggleColour(ServerLevel level, BlockPos pos) {
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        ((com.voidreclaimer.hull.ShipLightBlockEntity) level.getBlockEntity(pos)).addMachineLines(lines);
        String named = null;
        for (net.minecraft.network.chat.Component line : lines) {
            if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents found
                    && found.getKey().equals("goggles.void_reclaimer.ship_light.colour")) {
                named = found.getArgs().length == 1 && found.getArgs()[0] instanceof net.minecraft.network.chat.Component colour
                        && colour.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents name ? name.getKey() : "unnamed";
            }
        }
        return named;
    }

    /**
     * A world saved before lights had a colour still loads (the rule of 2026-11-12 for a change to saved data): a lamp or strip written
     * with only the properties it had then reads back white, with what it had kept, and a coloured one writes and reads its colour.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLightSavedBeforeColoursLoadsWhite(GameTestHelper helper) {
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup();
        net.minecraft.nbt.CompoundTag lamp = new net.minecraft.nbt.CompoundTag();
        lamp.putString("Name", "void_reclaimer:hull_lamp");
        net.minecraft.nbt.CompoundTag lampProperties = new net.minecraft.nbt.CompoundTag();
        lampProperties.putString("lit", "true");
        lampProperties.putString("powered", "false");
        lamp.put("Properties", lampProperties);
        BlockState oldLamp = net.minecraft.nbt.NbtUtils.readBlockState(blocks, lamp);
        helper.assertTrue(oldLamp.is(ModBlocks.HULL_LAMP.get()) && oldLamp.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT)
                && !oldLamp.getValue(com.voidreclaimer.hull.ShipLightBlock.POWERED)
                && oldLamp.getValue(com.voidreclaimer.hull.ShipLightBlock.COLOR) == net.minecraft.world.item.DyeColor.WHITE, "an old lamp reads white and as it was: " + oldLamp);

        net.minecraft.nbt.CompoundTag strip = new net.minecraft.nbt.CompoundTag();
        strip.putString("Name", "void_reclaimer:light_strip");
        net.minecraft.nbt.CompoundTag stripProperties = new net.minecraft.nbt.CompoundTag();
        stripProperties.putString("facing", "north");
        stripProperties.putString("lit", "false");
        stripProperties.putString("powered", "true");
        strip.put("Properties", stripProperties);
        BlockState oldStrip = net.minecraft.nbt.NbtUtils.readBlockState(blocks, strip);
        helper.assertTrue(oldStrip.is(ModBlocks.LIGHT_STRIP.get()) && oldStrip.getValue(com.voidreclaimer.hull.LightStripBlock.FACING) == net.minecraft.core.Direction.NORTH
                && oldStrip.getValue(com.voidreclaimer.hull.ShipLightBlock.POWERED)
                && oldStrip.getValue(com.voidreclaimer.hull.ShipLightBlock.COLOR) == net.minecraft.world.item.DyeColor.WHITE, "an old strip reads white and as it was: " + oldStrip);

        BlockState red = ModBlocks.HULL_LAMP.get().defaultBlockState().setValue(com.voidreclaimer.hull.ShipLightBlock.COLOR, net.minecraft.world.item.DyeColor.RED);
        BlockState back = net.minecraft.nbt.NbtUtils.readBlockState(blocks, net.minecraft.nbt.NbtUtils.writeBlockState(red));
        helper.assertTrue(back == red, "a red lamp is written and read back red: " + back);
        net.minecraft.nbt.CompoundTag written = net.minecraft.nbt.NbtUtils.writeBlockState(red);
        helper.assertTrue("red".equals(written.getCompound("Properties").getString("color")), "the color is saved as the property color, which a rename would turn white in every old world: " + written);

        // A chunk reads its palette through the block state codec and not through NbtUtils, which structure templates use: the same old tags, the same answer.
        BlockState chunkLamp = BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, lamp).result().orElse(null);
        BlockState chunkStrip = BlockState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, strip).result().orElse(null);
        helper.assertTrue(chunkLamp == oldLamp && chunkStrip == oldStrip, "a chunk's palette reads an old lamp and strip the same way: " + chunkLamp + ", " + chunkStrip);
        helper.succeed();
    }

    /** Fills {@code plate} every tick for {@code ticks} ticks, as a cable would. */
    private static void feedPlate(GameTestHelper helper, com.voidreclaimer.hull.WiredPlateBlockEntity plate, int ticks) {
        plate.energy().receiveEnergy(Integer.MAX_VALUE, false);
        if (ticks > 0) {
            helper.runAfterDelay(1, () -> feedPlate(helper, plate, ticks - 1));
        }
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

    /** TFMG's steel is a second route to Armored Plating (the owner, 2026-12-07 and 2026-12-08, IDEA-006): one steel ingot where the
     * iron recipe takes two, the rest the same; the iron recipe stays. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void armoredPlatingTakesOneSteelOrTwoIron(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        var iron = com.voidreclaimer.fabricator.Fabricator.fabricating(level, VoidReclaimer.id("fabricator/armored_plating"));
        var steel = com.voidreclaimer.fabricator.Fabricator.fabricating(level, VoidReclaimer.id("fabricator/armored_plating_from_steel"));
        helper.assertTrue(iron != null && steel != null, "no Fabricator Armored Plating from iron (" + iron + ") or from steel (" + steel + ")");
        var a = iron.value();
        var b = steel.value();
        helper.assertTrue(net.minecraft.world.item.ItemStack.matches(a.results().get(0), b.results().get(0)), "the two routes give " + a.results() + " and " + b.results());
        helper.assertTrue(a.cost().equals(b.cost()) && a.energy() == b.energy() && a.ticks() == b.ticks() && a.milestone().equals(b.milestone()),
                "the steel route's dust, energy, time or milestone differs from the iron route's");
        net.minecraft.world.item.ItemStack steelIngot = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("tfmg:steel_ingot")));
        helper.assertTrue(!steelIngot.isEmpty(), "no tfmg:steel_ingot: TFMG is a required mod");
        var steelInput = b.inputs().stream().filter(input -> input.ingredient().test(steelIngot)).findFirst().orElse(null);
        helper.assertTrue(steelInput != null && steelInput.count() == 1, "the steel route does not take one steel ingot: " + steelInput);
        var ironInput = a.inputs().stream().filter(input -> input.ingredient().test(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT))).findFirst().orElse(null);
        helper.assertTrue(ironInput != null && ironInput.count() == 2, "the iron route no longer takes two iron ingots: " + ironInput);
        helper.assertTrue(a.inputs().stream().noneMatch(input -> input.ingredient().test(steelIngot)), "the iron route takes steel");
        helper.succeed();
    }

    /**
     * Whether a player's look along {@code axis} at {@code at}, from either side, hits that block, as the game's pick does (the outline,
     * {@code ClipContext.Block.OUTLINE}): an open hatch must still be found to be shut by hand (hatch-open-clickable).
     */
    private static boolean handFinds(ServerLevel level, BlockPos at, net.minecraft.core.Direction.Axis axis) {
        net.minecraft.world.phys.Vec3 middle = net.minecraft.world.phys.Vec3.atCenterOf(at);
        for (net.minecraft.core.Direction.AxisDirection way : net.minecraft.core.Direction.AxisDirection.values()) {
            net.minecraft.world.phys.Vec3 eye = middle.relative(net.minecraft.core.Direction.fromAxisAndDirection(axis, way), 1.5);
            net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(eye, middle,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getBlockPos().equals(at)) {
                return true;
            }
        }
        return false;
    }
}
