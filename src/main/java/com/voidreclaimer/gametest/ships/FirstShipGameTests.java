package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicInstances;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity;
import com.voidreclaimer.fabricator.FabricatingRecipe;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.PilotInput;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The first ship (first-ship): {@code data/void_reclaimer/structure/first_ship.nbt}, a small open vessel a player at Starship could
 * print or build. Its blocks can all be made by then, its Station Anchor joins every one of them, and it flies under its Helm on what its
 * own Solar Panels gather, with its pilot in the sun and its outside lights lit.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class FirstShipGameTests {
    /** How many blocks the schematic holds; the Helm's top grows with its chair and is no block to print. */
    private static final int BLOCKS = 120;
    /** Its outside lights: two lamps in the nose, the front one a slope, and one over each engine, two strips a side by the nose, three along each wing tip. */
    private static final int LIGHTS = 14;
    /** How long its empty stores fill in the sun before it flies: 26 seconds. Its side thrusters fill as fast as its engines (wired-plate-shares). */
    private static final int SUN_TICKS = 520;
    /** The least it turns after two seconds of the keys, in degrees a second, about each of its three axes. */
    private static final double TURNED = 5.0;
    /** What {@link #lights} says once all of them shine. */
    private static final String ALL_LIT = LIGHTS + " of " + LIGHTS + " lit, 3 red, 3 lime";
    /** The least it flies north in 80 ticks from rest, in blocks: more than half its engines' push would take it. They run dry on the way. */
    private static final double FLOWN = 6.0;
    /** The most ticks more a flight waits for them. */
    private static final int LIGHT_TICKS = 80;
    /** Where the Helm and the Anchor stand in the schematic, whose nose points north. */
    private static final BlockPos HELM = new BlockPos(5, 1, 5);
    private static final BlockPos ANCHOR = new BlockPos(5, 1, 9);
    private static final Set<ResourceKey<?>> BY_STARSHIP = Set.of(Milestones.AWAKENING, Milestones.FIRST_DUST, Milestones.FIRST_STRUCTURE, Milestones.DIVERSIFIED,
            Milestones.EXPANSION, Milestones.STARSHIP);

    private FirstShipGameTests() {}

    private static StructureTemplate template(ServerLevel level) {
        return level.getStructureManager().get(VoidReclaimer.id("first_ship")).orElseThrow();
    }

    /** Sets the ship's blocks down with their corner at {@code corner} and says how many it set. */
    private static int place(ServerLevel level, BlockPos corner) {
        StructureTemplate ship = template(level);
        ship.placeInWorld(level, corner, corner, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_ALL);
        int blocks = 0;
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(ship.getSize()).offset(-1, -1, -1))) {
            blocks += level.getBlockState(p).isAir() || level.getBlockState(p).is(ModBlocks.HELM_TOP.get()) ? 0 : 1;
        }
        return blocks;
    }

    /** Hands {@code check} the First Ship, assembled at {@code pos} in deep space and ticking, then takes it away and passes the test. */
    static void whileBuilt(GameTestHelper helper, BlockPos pos, java.util.function.BiConsumer<ServerLevel, dev.ryanhcode.sable.sublevel.ServerSubLevel> check) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                space.setChunkForced((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z, true);
            }
        }
        helper.runAfterDelay(10, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            BlockPos corner = pos.offset(-5, -1, -5);
            place(space, corner);
            var anchor = (StationAnchorBlockEntity) space.getBlockEntity(corner.offset(ANCHOR));
            anchor.setStationName("vr_test_" + pos.getX());
            helper.assertTrue(StationAssembly.assemble(anchor) == StationAssembly.Result.ASSEMBLED, "the First Ship did not assemble");
            AeronauticsGameTests.whenAboardTicks(helper, space, pos, 5, () -> {
                try {
                    check.accept(space, StationGameTests.shipNamed(space, "vr_test_" + pos.getX()));
                } finally {
                    AeronauticsGameTests.removeShip(server, space, pos);
                }
                helper.succeed();
            });
        });
    }

    /** Every block has an item Create prints it with, every item a recipe that is open by Starship, and nothing beside its Anchor charges it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyBlockOfTheFirstShipCanBeMadeByStarship(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_666_000, 200, 8);
        com.voidreclaimer.gametest.TestAreas.inLoadedArea(helper, pos, 10, () -> {
            MinecraftServer server = helper.getLevel().getServer();
            ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
            AeronauticsGameTests.clearArea(server, space, pos);
            BlockPos corner = pos.offset(-5, -1, -5);
            int placed = place(space, corner);
            var needs = new TreeMap<String, Integer>();
            var wrong = new java.util.ArrayList<String>();
            for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(10, 3, 9))) {
                var state = space.getBlockState(p);
                if (state.isAir() || state.is(ModBlocks.HELM_TOP.get())) {
                    continue;
                }
                ItemRequirement needed = ItemRequirement.of(state, space.getBlockEntity(p));
                if (needed.isInvalid() || needed.getRequiredItems().isEmpty()) {
                    wrong.add(state + " has no item to print it with");
                }
                for (var one : needed.getRequiredItems()) {
                    needs.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(one.stack.getItem()).toString(), one.stack.getCount(), Integer::sum);
                    if (!open(space, one.stack.getItem())) {
                        wrong.add(one.stack + " has no recipe open by Starship");
                    }
                }
            }
            // An Anchor that got charge would hold the ship still under its Helm: nothing that carries Forge Energy may touch it.
            for (var side : net.minecraft.core.Direction.values()) {
                BlockPos next = corner.offset(ANCHOR).relative(side);
                if (space.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, next, side.getOpposite()) != null) {
                    wrong.add(space.getBlockState(next) + " beside its Anchor would charge it");
                }
            }
            AeronauticsGameTests.clearArea(server, space, pos);
            com.mojang.logging.LogUtils.getLogger().info("[first ship] {} blocks: {}", placed, needs);
            helper.assertTrue(wrong.isEmpty(), "the first ship: " + wrong);
            helper.assertTrue(placed == BLOCKS, "the first ship set " + placed + " blocks, wanted " + BLOCKS);
            helper.succeed();
        });
    }

    private static boolean open(ServerLevel level, Item item) {
        return level.getRecipeManager().getRecipes().stream().map(net.minecraft.world.item.crafting.RecipeHolder::value).anyMatch(recipe -> switch (recipe) {
            case ReplicatorRecipe made -> made.makes(item) && BY_STARSHIP.contains(made.milestone());
            case FabricatingRecipe made -> made.getResultItem(level.registryAccess()).is(item) && made.milestone().map(BY_STARSHIP::contains).orElse(true);
            default -> recipe.getResultItem(level.registryAccess()).is(item);
        });
    }

    /**
     * Joined by its own Anchor with every store empty, it gathers charge in the sun until its lights shine, then flies: W takes it the way its Helm faces, it can push
     * all six ways, it does not spin off its course, with the keys let go it stops, and it rolls, pitches and yaws by its keys. Every light
     * on its hull shines, red on its left wing tip and green on its right. Its pilot sits under open sky, so sunlight charges the body.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theFirstShipFliesOnItsOwnSunlight(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_666_000, 200, 400);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int x = -1; x <= 1; x++) {
            for (int z = -3; z <= 1; z++) {
                space.setChunkForced((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z, true);
            }
        }
        helper.runAfterDelay(10, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            BlockPos corner = pos.offset(-5, -1, -5);
            place(space, corner);
            var anchor = (StationAnchorBlockEntity) space.getBlockEntity(corner.offset(ANCHOR));
            anchor.setStationName("vr_test_" + pos.getX());
            StationAssembly.Check check = StationAssembly.checkAssembly(anchor);
            var result = StationAssembly.assemble(anchor);
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED && check.blocks() == BLOCKS + 1,
                    "assembly said " + result + " with " + check.blocks() + " blocks, wanted " + (BLOCKS + 1) + " with the Helm's top");
            AeronauticsGameTests.whenAboardTicks(helper, space, pos, SUN_TICKS, () -> whenLit(helper, space, pos, 0, dark -> {
                String before = lights(space, pos);
                HelmBlockEntity helm = AeronauticsGameTests.helmOf(helper, space, pos);
                ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos,
                        PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false));
                Vec start = Vec.of(space, pos);
                helper.runAfterDelay(80, () -> {
                    Vec flown = Vec.of(space, pos);
                    HelmBlockEntity.Readout seen = helm.readout();
                    String lights = lights(space, pos) + ", and " + before + " after " + (SUN_TICKS + dark) + " ticks in the sun";
                    boolean shaded = Ships.hullOverhead(space, player.getEyePosition(), player);
                    player.setData(ModAttachments.PILOT_INPUT, PilotInput.NONE);
                    helper.runAfterDelay(160, () -> {
                        double left = helm.readout().speed();
                        player.setData(ModAttachments.PILOT_INPUT,
                                PilotInput.of(false, false, false, false, false, false, true, false, true, false, false, true));
                        helper.runAfterDelay(40, () -> {
                            double[] turned = helm.readout().spin();
                            AeronauticsGameTests.removeShip(server, space, pos);
                            TestPlayers.remove(player);
                            String said = "from " + start + " to " + flown + ", " + seen.thrusters() + " thrusters, speed " + seen.speed() + ", move " + Arrays.toString(seen.move())
                                    + ", turn " + Arrays.toString(seen.turn()) + ", spin " + Arrays.toString(seen.spin()) + ", " + seen.energy() + " of " + seen.energyCapacity()
                                    + " FE, " + seen.acceleration() + " b/s2, speed left " + left + ", shaded " + shaded + ", lights " + lights;
                            com.mojang.logging.LogUtils.getLogger().info("[first ship] {}", said);
                            helper.assertTrue(start.z - flown.z > FLOWN && Math.abs(start.x - flown.x) < 0.5 && Math.abs(start.y - flown.y) < 0.5, "it did not fly straight north: " + said);
                            helper.assertTrue(Arrays.stream(seen.move()).allMatch(way -> way > 0.0), "it cannot push all six ways: " + said);
                            helper.assertTrue(Arrays.stream(turned).allMatch(way -> way > TURNED), "it does not roll, pitch and yaw by its keys: " + said);
                            helper.assertTrue(Arrays.stream(seen.spin()).allMatch(way -> Math.abs(way) < 3.0), "it spins as it flies: " + said);
                            helper.assertTrue(left < 0.3, "it did not stop with the keys let go: " + said);
                            helper.assertTrue(lights.startsWith(ALL_LIT), "its lights are not all lit, red left and green right: " + said);
                            helper.assertTrue(!shaded, "its pilot sits in its hull's shade: " + said);
                            helper.succeed();
                        });
                    });
                });
            }));
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "first_ship_gift")
    public static void putThePrinterBack(ServerLevel level) {
        Config.PRINTER_TICKS.set(Config.PRINTER_TICKS.getDefault());
    }

    /**
     * What the Codex says of the schematic Starship gives: placed in open space and used on a Blueprint Printer with power and a chest of the
     * blocks against it, it prints the whole ship, takes exactly the ship's blocks, needs no file on the disk, and its own Station Anchor
     * joins it into a vessel that flies.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "first_ship_gift")
    public static void theSchematicStarshipGivesPrintsAShipThatFlies(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_689_000, 200, 400);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        for (int x = -1; x <= 1; x++) {
            for (int z = -3; z <= 1; z++) {
                space.setChunkForced((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z, true);
            }
        }
        helper.runAfterDelay(10, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 8, pos.getZ() + 0.5);
            player.getInventory().clearContent();
            com.voidreclaimer.replicator.Replicator.grant(player, Milestones.STARSHIP);
            ItemStack schematic = player.getInventory().items.stream().filter(stack -> stack.is(com.simibubi.create.AllItems.SCHEMATIC.get())).findFirst()
                    .orElse(ItemStack.EMPTY).copy();
            TestPlayers.remove(player);
            helper.assertTrue(!schematic.isEmpty(), "Starship gave no schematic");
            BlockPos corner = pos.offset(-5, -1, -5);
            // As Create's client places it.
            schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
            schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, corner);
            SchematicInstances.clearHash(schematic);
            helper.assertTrue(!java.nio.file.Files.exists(com.voidreclaimer.blueprint.ShipBlueprints.folder(schematic.get(AllDataComponents.SCHEMATIC_OWNER))),
                    "a schematic file was written for it");
            var plan = SchematicPrint.plan(space, schematic);
            helper.assertTrue(plan != null, "the printers can't read it");
            BlockPos printerAt = pos.offset(8, 0, 0);
            space.setBlock(printerAt, ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
            space.setBlock(printerAt.below(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) space.getBlockEntity(printerAt.below());
            var needs = new java.util.LinkedHashMap<Item, Integer>();
            for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(10, 3, 9))) {
                ItemRequirement.of(plan.getBlockState(p), plan.getBlockEntity(p)).getRequiredItems()
                        .forEach(one -> needs.merge(one.stack.getItem(), one.stack.getCount(), Integer::sum));
            }
            int slot = 0;
            for (var need : needs.entrySet()) {
                chest.setItem(slot++, new ItemStack(need.getKey(), need.getValue()));
            }
            int asked = needs.values().stream().mapToInt(Integer::intValue).sum();
            var printer = (BlueprintPrinterBlockEntity) space.getBlockEntity(printerAt);
            helper.assertTrue(printer.insert(schematic) != null, "the printer did not take it");
            Config.PRINTER_TICKS.set(1);
            whenPrinted(helper, printer, 0, ticks -> {
                String said = printer.status() + " after " + ticks + " ticks, " + printer.printed() + " printed, " + printer.left() + " left, missing " + printer.missing();
                var wrong = new java.util.ArrayList<String>();
                for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(10, 3, 9))) {
                    var want = plan.getBlockState(p);
                    var got = space.getBlockState(p);
                    if (want.isAir() ? !got.isAir() && !got.is(ModBlocks.HELM_TOP.get()) : !same(want, got)) {
                        wrong.add(p.subtract(corner).toShortString() + " is " + got + ", not " + want);
                    }
                }
                boolean empty = chest.isEmpty();
                printer.clearContent();
                chest.clearContent();
                space.setBlock(printerAt, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(printerAt.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(printer.status() == BlueprintPrinterBlockEntity.Status.EMPTY || said.startsWith("DONE"), "the print is not done: " + said);
                helper.assertTrue(asked == BLOCKS, "it asks for " + asked + " blocks, not " + BLOCKS);
                helper.assertTrue(wrong.isEmpty(), "the print differs from the plan: " + wrong + "; " + said);
                helper.assertTrue(empty, "blocks were left in the chest: " + said);
                var anchor = (StationAnchorBlockEntity) space.getBlockEntity(corner.offset(ANCHOR));
                anchor.setStationName("vr_test_" + pos.getX());
                StationAssembly.Check check = StationAssembly.checkAssembly(anchor);
                var result = StationAssembly.assemble(anchor);
                helper.assertTrue(result == StationAssembly.Result.ASSEMBLED && check.blocks() == BLOCKS + 1,
                        "its Anchor said " + result + " with " + check.blocks() + " blocks, wanted " + (BLOCKS + 1) + " with the Helm's top");
                AeronauticsGameTests.whenAboardTicks(helper, space, pos, SUN_TICKS, () -> {
                    ServerPlayer pilot = AeronauticsGameTests.pilot(helper, space, pos,
                            PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false));
                    Vec start = Vec.of(space, pos);
                    helper.runAfterDelay(80, () -> {
                        Vec flown = Vec.of(space, pos);
                        AeronauticsGameTests.removeShip(server, space, pos);
                        TestPlayers.remove(pilot);
                        helper.assertTrue(start.z - flown.z > FLOWN, "the printed ship did not fly north: from " + start + " to " + flown);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Runs {@code then}, told how many ticks went by, once {@code printer}, kept charged, has nothing left to do, or after 300 ticks. */
    private static void whenPrinted(GameTestHelper helper, BlueprintPrinterBlockEntity printer, int waited, java.util.function.IntConsumer then) {
        if (waited >= 300 || printer.status() == BlueprintPrinterBlockEntity.Status.DONE) {
            then.accept(waited);
            return;
        }
        printer.energy().receiveEnergy(Integer.MAX_VALUE, false);
        helper.runAfterDelay(5, () -> whenPrinted(helper, printer, waited + 5, then));
    }

    /** Whether {@code got} is {@code want} as printed: the same block, shaped, turned and coloured the same. A light may shine by now. */
    private static boolean same(net.minecraft.world.level.block.state.BlockState want, net.minecraft.world.level.block.state.BlockState got) {
        if (want.getBlock() instanceof ShipLightBlock && got.getBlock() instanceof ShipLightBlock) {
            return want.setValue(ShipLightBlock.LIT, false).equals(got.setValue(ShipLightBlock.LIT, false));
        }
        return want.getBlock() == got.getBlock() && want.getValues().entrySet().stream()
                .filter(value -> java.util.Set.of("facing", "half", "type", "shape").contains(value.getKey().getName()))
                .allMatch(value -> value.getValue().equals(got.getValue(value.getKey())));
    }

    /** Runs {@code then}, told how many ticks went by, once every light shines, or after {@link #LIGHT_TICKS} whatever they do. */
    private static void whenLit(GameTestHelper helper, ServerLevel level, BlockPos pos, int waited, java.util.function.IntConsumer then) {
        if (waited >= LIGHT_TICKS || lights(level, pos).equals(ALL_LIT)) {
            then.accept(waited);
            return;
        }
        helper.runAfterDelay(20, () -> whenLit(helper, level, pos, waited + 20, then));
    }

    /** How many of its lights shine, and how many are the red of its left wing tip and the green of its right. */
    private static String lights(ServerLevel level, BlockPos pos) {
        int all = 0;
        int lit = 0;
        int red = 0;
        int green = 0;
        var dark = new java.util.ArrayList<String>();
        List<BlockPos> blocks = StationAssembly.blocksOf(level, AeronauticsGameTests.shipNamed(level, pos));
        int helm = blocks.stream().filter(at -> level.getBlockState(at).is(ModBlocks.HELM.get())).findFirst().orElseThrow().getX();
        BlockPos anchor = blocks.stream().filter(at -> level.getBlockState(at).is(ModBlocks.STATION_ANCHOR.get())).findFirst().orElseThrow().subtract(ANCHOR);
        for (BlockPos at : blocks) {
            var state = level.getBlockState(at);
            if (state.getBlock() instanceof ShipLightBlock) {
                all++;
                lit += state.getValue(ShipLightBlock.LIT) ? 1 : 0;
                if (!state.getValue(ShipLightBlock.LIT) && level.getBlockEntity(at) instanceof com.voidreclaimer.hull.ShipLightBlockEntity light) {
                    dark.add(at.subtract(anchor).toShortString() + " holding " + light.storedEnergy());
                }
                red += state.getValue(ShipLightBlock.COLOR) == DyeColor.RED && at.getX() < helm ? 1 : 0;
                green += state.getValue(ShipLightBlock.COLOR) == DyeColor.LIME && at.getX() > helm ? 1 : 0;
            }
        }
        return lit + " of " + all + " lit, " + red + " red, " + green + " lime" + (dark.isEmpty() ? "" : ", dark: " + dark);
    }

    /** Where this test's ship is. */
    private record Vec(double x, double y, double z) {
        static Vec of(ServerLevel level, BlockPos pos) {
            var at = AeronauticsGameTests.shipNamed(level, pos).logicalPose().position();
            return new Vec(at.x(), at.y(), at.z());
        }
    }
}
