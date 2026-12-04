package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.Drilling;
import com.voidreclaimer.compat.cc.FuelledToolUpgrade;
import com.voidreclaimer.compat.cc.ProspectorTurtleUpgrade;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeData;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 3: turtle upgrades. A real CC: Tweaked turtle (its block, its upgrade registry, its own {@code dig}) carries our Mechanical Drill and
 * mines asteroid rock, which a turtle's pickaxe cannot, burning fuel for each block it digs, and a player holding the same item in hand digs nothing;
 * one that carries our Ore Prospector has a peripheral that scans the ore round it, for fuel too.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCTurtleGameTests {
    private CCTurtleGameTests() {}

    public static Holder.Reference<ITurtleUpgrade> upgrade(ServerLevel level, ResourceLocation id) {
        return level.registryAccess().registryOrThrow(ITurtleUpgrade.REGISTRY).getHolder(id).orElse(null);
    }

    /** A turtle at the position, as a player's item places it: CC's block and its own block entity, found by the one method it has for its access. */
    public static ITurtleAccess turtle(ServerLevel level, BlockPos pos) throws ReflectiveOperationException {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "turtle_normal"));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        BlockEntity entity = level.getBlockEntity(pos);
        return (ITurtleAccess) entity.getClass().getMethod("getAccess").invoke(entity);
    }

    private static int holding(ITurtleAccess turtle, ServerLevel level, BlockPos around, ItemStack kind) {
        int count = 0;
        Container inventory = turtle.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            count += ItemStack.isSameItem(stack, kind) ? stack.getCount() : 0;
        }
        for (ItemEntity dropped : level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(6))) {
            count += ItemStack.isSameItem(dropped.getItem(), kind) ? dropped.getItem().getCount() : 0;
        }
        return count;
    }

    /** Every item the turtle holds or has dropped round it. */
    private static int everything(ITurtleAccess turtle, ServerLevel level, BlockPos around) {
        int count = 0;
        Container inventory = turtle.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            count += inventory.getItem(slot).getCount();
        }
        for (ItemEntity dropped : level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(6))) {
            count += dropped.getItem().getCount();
        }
        return count;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTurtleWithTheMechanicalDrillMinesAsteroidRockAndAPickaxeCannot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(520_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Holder.Reference<ITurtleUpgrade> drill = upgrade(level, VoidReclaimer.id("mechanical_drill"));
            Holder.Reference<ITurtleUpgrade> pickaxe = upgrade(level, ResourceLocation.withDefaultNamespace("diamond_pickaxe"));
            helper.assertTrue(drill != null, "CC has no turtle upgrade void_reclaimer:mechanical_drill: the datapack entry is not loaded");
            helper.assertTrue(pickaxe != null, "CC has no diamond pickaxe turtle upgrade, so there is nothing to compare the drill with");
            helper.assertTrue(ItemStack.isSameItem(drill.value().getCraftingItem(), new ItemStack(ModItems.MECHANICAL_DRILL.get())),
                    "the upgrade's item is not the Mechanical Drill: " + drill.value().getCraftingItem());
            helper.assertTrue(drill.value() instanceof FuelledToolUpgrade fuelled && fuelled.fuel() == 1,
                    "the drill's upgrade is not a fuelled tool at 1 fuel a block: " + drill.value());

            ITurtleAccess turtle;
            try {
                turtle = turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            helper.assertTrue(turtle.isFuelNeeded(), "the test turtle needs no fuel (CC's need_fuel is off), so the drill's cost cannot be seen");
            BlockPos rock = pos.north();

            // A pickaxe turtle cannot touch asteroid rock: it reads as an unbreakable block.
            level.setBlock(rock, asteroidRock().defaultBlockState(), 3);
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(pickaxe));
            TurtleCommandResult withPickaxe = pickaxe.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.NORTH);
            helper.assertFalse(withPickaxe.isSuccess(), "a pickaxe turtle dug asteroid rock");
            helper.assertTrue(level.getBlockState(rock).is(ModTags.NEEDS_DRILL), "the pickaxe turtle's dig changed the rock");

            // With no fuel the drill digs nothing: a new turtle has none.
            turtle.setUpgrade(TurtleSide.RIGHT, UpgradeData.ofDefault(drill));
            helper.assertTrue(turtle.getFuelLevel() == 0, "a new turtle has fuel: " + turtle.getFuelLevel());
            TurtleCommandResult unfuelled = drill.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.NORTH);
            helper.assertFalse(unfuelled.isSuccess(), "a drill turtle with no fuel dug asteroid rock");
            helper.assertTrue("Out of fuel".equals(unfuelled.getErrorMessage()), "the empty turtle is not told it is out of fuel: " + unfuelled.getErrorMessage());
            helper.assertTrue(level.getBlockState(rock).is(ModTags.NEEDS_DRILL), "the empty drill turtle's dig changed the rock");

            // Fuelled, the drill's turtle breaks it for one fuel, and the rock comes out whole into its inventory.
            turtle.setFuelLevel(10);
            TurtleCommandResult withDrill = drill.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.NORTH);
            helper.assertTrue(withDrill.isSuccess(), "a drill turtle cannot dig asteroid rock: " + withDrill.getErrorMessage());
            helper.assertTrue(level.getBlockState(rock).isAir(), "the rock is still there after the drill turtle dug it");
            helper.assertTrue(turtle.getFuelLevel() == 9, "digging a block did not cost the turtle 1 fuel: 10 became " + turtle.getFuelLevel());
            ItemStack kind = new ItemStack(asteroidRock());
            helper.assertTrue(holding(turtle, level, pos, kind) >= 1, "the rock did not come out whole to the turtle");

            // Ore comes out of the rock the same way, as something the turtle holds (a drill grinds it for a body, which a turtle has none to be ground for).
            BlockPos ore = pos.south();
            level.setBlock(ore, ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            int before = everything(turtle, level, pos);
            TurtleCommandResult oreDug = drill.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.SOUTH);
            helper.assertTrue(oreDug.isSuccess(), "a drill turtle cannot dig asteroid ore: " + oreDug.getErrorMessage());
            helper.assertTrue(level.getBlockState(ore).isAir(), "the ore is still there after the drill turtle dug it");
            helper.assertTrue(everything(turtle, level, pos) > before, "the ore gave the turtle nothing");
            helper.assertTrue(turtle.getFuelLevel() == 8, "digging the ore did not cost the turtle 1 fuel: 9 became " + turtle.getFuelLevel());

            // A dig that breaks nothing costs nothing.
            TurtleCommandResult intoAir = drill.value().useTool(turtle, TurtleSide.RIGHT, TurtleVerb.DIG, Direction.NORTH);
            helper.assertFalse(intoAir.isSuccess(), "the drill turtle dug air");
            helper.assertTrue(turtle.getFuelLevel() == 8, "a dig that broke nothing cost fuel: 8 became " + turtle.getFuelLevel());

            // The same item in a player's hand is no tool: the drill is a module of a body.
            ServerPlayer player = TestPlayers.join(helper);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            helper.assertFalse(Drilling.canDig(player), "a player digs with the drill held in hand");

            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** The mark of this ore at this offset, or null. */
    private static Map<String, Object> markAt(List<Map<String, Object>> scan, String block, int x, int y, int z) {
        for (Map<String, Object> mark : scan) {
            if (block.equals(mark.get("block")) && Integer.valueOf(x).equals(mark.get("x")) && Integer.valueOf(y).equals(mark.get("y")) && Integer.valueOf(z).equals(mark.get("z"))) {
                return mark;
            }
        }
        return null;
    }

    /** What {@code scan()} threw, or null if it gave a list. */
    @javax.annotation.Nullable
    private static String refused(ProspectorTurtleUpgrade.Peripheral scanner) {
        try {
            scanner.scan();
            return null;
        } catch (LuaException e) {
            return e.getMessage();
        }
    }

    /** What {@code scan()} gave; a refusal fails the test. */
    private static List<Map<String, Object>> scanned(GameTestHelper helper, ProspectorTurtleUpgrade.Peripheral scanner) {
        try {
            return scanner.scan();
        } catch (LuaException e) {
            helper.fail("the prospector refused a scan it had the fuel for: " + e.getMessage());
            return List.of();
        }
    }

    /**
     * A turtle with the Ore Prospector on its side has the peripheral, which marks the nearest ore of each kind in blocks from the turtle, and
     * forgets a mined one; each scan burns the turtle's fuel, and one short of it is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTurtleWithTheOreProspectorScansTheOreAroundIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(521_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Holder.Reference<ITurtleUpgrade> prospector = upgrade(level, VoidReclaimer.id("ore_prospector"));
            helper.assertTrue(prospector != null, "CC has no turtle upgrade void_reclaimer:ore_prospector: the datapack entry is not loaded");
            helper.assertTrue(ItemStack.isSameItem(prospector.value().getCraftingItem(), new ItemStack(ModItems.ORE_PROSPECTOR.get())),
                    "the upgrade's item is not the Ore Prospector: " + prospector.value().getCraftingItem());

            ITurtleAccess turtle;
            try {
                turtle = turtle(level, pos);
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            level.setBlock(pos.north(2), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(pos.east(3).above(), ModBlocks.ASTEROID_GOLD_ORE.get().defaultBlockState(), 3);

            helper.assertTrue(turtle.getPeripheral(TurtleSide.LEFT) == null, "a turtle with no upgrade has a peripheral on its left");
            turtle.setUpgrade(TurtleSide.LEFT, UpgradeData.ofDefault(prospector));
            IPeripheral peripheral = turtle.getPeripheral(TurtleSide.LEFT);
            helper.assertTrue(peripheral instanceof ProspectorTurtleUpgrade.Peripheral && "void_reclaimer:ore_prospector".equals(peripheral.getType()),
                    "the turtle's left is not the Ore Prospector's peripheral: " + peripheral);
            ProspectorTurtleUpgrade.Peripheral scanner = (ProspectorTurtleUpgrade.Peripheral) peripheral;
            helper.assertTrue(scanner.getRange() > 0, "the prospector reaches nowhere");
            helper.assertTrue(turtle.isFuelNeeded(), "the test turtle needs no fuel (CC's need_fuel is off), so the scan's cost cannot be seen");
            int cost = scanner.getScanFuel();
            helper.assertTrue(cost == com.voidreclaimer.Config.PROSPECTOR_TURTLE_FUEL.get() && cost > 0, "a scan's cost is not the config's: " + cost);

            // A new turtle has no fuel, so its scan is refused and costs nothing.
            helper.assertTrue("Out of fuel".equals(refused(scanner)), "a turtle with no fuel was not refused its scan: " + refused(scanner));
            turtle.setFuelLevel(2 * cost + cost / 2);

            List<Map<String, Object>> scan = scanned(helper, scanner);
            helper.assertTrue(turtle.getFuelLevel() == cost + cost / 2, "a scan did not burn " + cost + " fuel: " + turtle.getFuelLevel() + " left");
            Map<String, Object> iron = markAt(scan, "void_reclaimer:asteroid_iron_ore", 0, 0, -2);
            Map<String, Object> gold = markAt(scan, "void_reclaimer:asteroid_gold_ore", 3, 1, 0);
            helper.assertTrue(iron != null && gold != null, "the scan misses the ore beside the turtle: " + scan);
            helper.assertTrue(iron.get("distance") instanceof Double near && Math.abs(near - 2.0) < 1e-6, "the iron is 2 blocks off, not " + iron.get("distance"));
            helper.assertTrue(gold.get("distance") instanceof Double far && far > 3.0 && far < 3.5, "the gold is a little over 3 blocks off, not " + gold.get("distance"));
            helper.assertTrue(scan.indexOf(iron) < scan.indexOf(gold), "the nearer ore does not come first: " + scan);

            // It reads the real blocks: a vein that has been mined is gone from the scan.
            level.setBlock(pos.north(2), Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(markAt(scanned(helper, scanner), "void_reclaimer:asteroid_iron_ore", 0, 0, -2) == null, "the mined ore is still on the scan");
            helper.assertTrue(turtle.getFuelLevel() == cost / 2, "the second scan did not burn " + cost + " fuel: " + turtle.getFuelLevel() + " left");

            // Short of a whole scan's fuel, it is refused, and what fuel is left stays.
            helper.assertTrue("Out of fuel".equals(refused(scanner)), "a turtle short of a scan's fuel was not refused: " + refused(scanner));
            helper.assertTrue(turtle.getFuelLevel() == cost / 2, "a refused scan burnt fuel: " + turtle.getFuelLevel() + " left");

            // Which way it faces, as a compass word in the world axes the marks are in (north is -z), for nothing.
            for (var way : java.util.Map.of(net.minecraft.core.Direction.NORTH, "north", net.minecraft.core.Direction.EAST, "east",
                    net.minecraft.core.Direction.SOUTH, "south", net.minecraft.core.Direction.WEST, "west").entrySet()) {
                turtle.setDirection(way.getKey());
                helper.assertTrue(way.getValue().equals(scanner.getFacing()), "a turtle facing " + way.getKey() + " says it faces " + scanner.getFacing());
            }
            helper.assertTrue(turtle.getFuelLevel() == cost / 2, "reading which way it faces burnt fuel: " + turtle.getFuelLevel() + " left");

            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** Whether {@code turn} and the vessel's own turn are the same turn (a quaternion and its negative are one turn). */
    private static boolean turnedTo(ServerSubLevel ship, Quaterniond turn) {
        var now = ship.logicalPose().orientation();
        return Math.abs(now.x() * turn.x + now.y() * turn.y + now.z() * turn.z + now.w() * turn.w) > 0.9999;
    }

    /** One way a turtle aboard a vessel is turned: the vessel's turn, the way the turtle faces in the vessel, and what the prospector says. */
    private record Aboard(Quaterniond turn, Direction faces, String says) {}

    /**
     * The Ore Prospector's {@code getFacing} on a turtle that is aboard a vessel (known-issues, "The Ore Prospector's facing on a turned vessel
     * has no GameTest"; the owner's answer of 2026-11-16 made it the way the turtle faces in the world, from the vessel's turn). A real CC turtle
     * stands on a deck assembled as a vessel, and the deck is turned, the turtle turned in it, and each time the prospector is asked: a vessel
     * turned a quarter, a half or three quarters about its up turns north to west, south or east (and east to north), one turned 35 degrees
     * names no way (it lies between two), and one tipped on its side has the turtle point up, which has no compass word. The stand-in tests of
     * {@code ProspectorReadingsTest} give the words for a way; this is the way the vessel's pose gives.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTurtlesProspectorSaysWhichWayItFacesInTheWorldWhenItsVesselIsTurned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(522_100, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        Holder.Reference<ITurtleUpgrade> prospector = upgrade(level, VoidReclaimer.id("ore_prospector"));
        helper.assertTrue(prospector != null, "CC has no turtle upgrade void_reclaimer:ore_prospector: the datapack entry is not loaded");
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "turtle_normal"));
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 1, new Quaterniond(), (at, top) -> at.setBlock(top, block.defaultBlockState(), 3));
            ServerSubLevel ship = deck.ship();
            ITurtleAccess turtle = null;
            try {
                for (BlockPos at : Ships.blocksOf(level, ship)) {
                    BlockEntity entity = level.getBlockEntity(at);
                    if (entity != null && entity.getClass().getName().endsWith("TurtleBlockEntity")) {
                        turtle = (ITurtleAccess) entity.getClass().getMethod("getAccess").invoke(entity);
                    }
                }
            } catch (ReflectiveOperationException e) {
                helper.fail("no CC turtle to test with: " + e);
                return;
            }
            helper.assertTrue(turtle != null, "no turtle aboard the vessel");
            ITurtleAccess aboard = turtle;
            aboard.setUpgrade(TurtleSide.LEFT, UpgradeData.ofDefault(prospector));
            helper.assertTrue(aboard.getPeripheral(TurtleSide.LEFT) instanceof ProspectorTurtleUpgrade.Peripheral, "the turtle has no prospector: " + aboard.getPeripheral(TurtleSide.LEFT));
            ProspectorTurtleUpgrade.Peripheral scanner = (ProspectorTurtleUpgrade.Peripheral) aboard.getPeripheral(TurtleSide.LEFT);
            List<Aboard> cases = List.of(
                    new Aboard(new Quaterniond(), Direction.NORTH, "north"),
                    new Aboard(new Quaterniond().rotateY(Math.PI / 2), Direction.NORTH, "west"),
                    new Aboard(new Quaterniond().rotateY(Math.PI / 2), Direction.EAST, "north"),
                    new Aboard(new Quaterniond().rotateY(Math.PI), Direction.NORTH, "south"),
                    new Aboard(new Quaterniond().rotateY(-Math.PI / 2), Direction.NORTH, "east"),
                    new Aboard(new Quaterniond().rotateY(Math.toRadians(35)), Direction.NORTH, null),
                    new Aboard(new Quaterniond().rotateX(Math.PI / 2), Direction.NORTH, null));
            var sequence = helper.startSequence();
            for (Aboard way : cases) {
                sequence = sequence
                        .thenExecute(() -> {
                            RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), way.turn());
                            aboard.setDirection(way.faces());
                        })
                        .thenExecuteAfter(4, () -> {
                            helper.assertTrue(turnedTo(ship, way.turn()), "the vessel has not turned to " + way.turn() + ": " + ship.logicalPose().orientation());
                            helper.assertTrue(aboard.getDirection() == way.faces(), "the turtle faces " + aboard.getDirection() + " in the vessel, not " + way.faces());
                            helper.assertTrue(java.util.Objects.equals(scanner.getFacing(), way.says()),
                                    "a turtle facing " + way.faces() + " in a vessel turned " + way.turn() + " says it faces " + scanner.getFacing() + ", not " + way.says());
                        });
            }
            sequence.thenExecute(() -> SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED)).thenSucceed();
        });
    }

    private static Block asteroidRock() {
        return BuiltInRegistries.BLOCK.getTag(ModBlocks.ASTEROID_BLOCKS).orElseThrow().stream().findFirst().orElseThrow().value();
    }
}
