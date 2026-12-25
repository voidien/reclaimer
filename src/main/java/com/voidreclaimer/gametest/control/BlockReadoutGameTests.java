package com.voidreclaimer.gametest.control;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.compat.create.HoloDisplaySetup;
import com.voidreclaimer.control.BlockReadouts;
import com.voidreclaimer.display.ReadoutKinds;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.SpinnerBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModRegistries;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The block data map {@code void_reclaimer:readout} ({@link HoloReadout#BLOCK_MAP_ID}) and its resolver {@link BlockReadouts}: what one
 * block reads for a Control Panel row and the Create Display Link source. The test pack maps a Target to the stand-in addon kind
 * {@code void_reclaimer_test:gauge}, a Fletching Table to {@code spinner}, a Cartography Table to {@code void_reclaimer_test:status}
 * (no title) and a Stonecutter to {@code void_reclaimer_test:titled_status}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockReadoutGameTests {
    /** The eight kinds the Machine source tried in turn before it read the data map: the reference the map must agree with. */
    private static final List<Supplier<? extends HoloReadout<?>>> FORMER_MACHINE_KINDS = List.of(ReadoutKinds.HELM, ReadoutKinds.THRUSTER,
            ReadoutKinds.SIPHON, ReadoutKinds.ELECTROLYZER, ReadoutKinds.SPINNER, ReadoutKinds.LAUNCH, ReadoutKinds.SPIRE, ReadoutKinds.BACKUP_CORE);

    private BlockReadoutGameTests() {}

    private static void set(ServerLevel level, BlockPos at, Block block) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, block.defaultBlockState(), 3);
    }

    private static SpinnerBlockEntity spinner(ServerLevel level, BlockPos at, int input) {
        set(level, at, ModBlocks.SPINNER.get());
        SpinnerBlockEntity spinner = (SpinnerBlockEntity) level.getBlockEntity(at);
        spinner.inventory().setStackInSlot(0, new ItemStack(Items.STRING, input));
        return spinner;
    }

    /**
     * A mapped block reads its own block, not the nearest of its kind: two Spinners side by side each read their own input, and a
     * Fletching Table the test pack maps to {@code spinner}, right beside one, reads nothing (it is no Spinner). A row's lines drop the
     * kind's title, which the row's name shows; the Display Link's keep it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMappedBlockReadsItselfNotTheNearestOfItsKind(GameTestHelper helper) {
        BlockPos first = new BlockPos(534_000, 80, 0);
        TestAreas.inLoadedArea(helper, first, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos second = first.east();
            BlockPos table = first.south();
            spinner(level, first, 3);
            spinner(level, second, 7);
            set(level, table, Blocks.FLETCHING_TABLE);
            try {
                helper.assertTrue(BlockReadouts.kind(level, first) == ReadoutKinds.SPINNER.get(), "a Spinner's kind: " + BlockReadouts.kind(level, first));
                List<String> own = BlockReadouts.lines(level, first);
                helper.assertTrue(own.size() == 4 && own.get(0).equals("SPINNER") && own.get(3).equals("In 3  Out 0"), "the first Spinner reads " + own);
                List<String> other = BlockReadouts.lines(level, second);
                helper.assertTrue(other.size() == 4 && other.get(3).equals("In 7  Out 0"), "the second Spinner reads " + other);
                List<String> row = BlockReadouts.rowLines(level, first);
                helper.assertTrue(row.equals(own.subList(1, own.size())), "a row's lines keep the title: " + row);
                helper.assertTrue(BlockReadouts.kind(level, table) == ReadoutKinds.SPINNER.get(), "the test pack's Fletching Table is not mapped to spinner");
                helper.assertTrue(BlockReadouts.lines(level, table).isEmpty(), "a Fletching Table mapped to spinner read the Spinner beside it: "
                        + BlockReadouts.lines(level, table));
            } finally {
                for (BlockPos at : List.of(first, second, table)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    /**
     * An addon's kind reads its block through its sampler's {@code sampleBlock}: the stand-in gauge overrides it, so a Target the test
     * pack maps to the gauge reads the number put at the block for {@code sampleBlock}, not the one its projector sampler would read
     * there; with no number for {@code sampleBlock} it reads nothing. Its kind says nothing of a title, so a row keeps its one line, and the Create Machine
     * source sends it too (it reads the same map).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAddonKindReadsItsBlockThroughSampleBlock(GameTestHelper helper) {
        BlockPos target = new BlockPos(534_400, 80, 0);
        TestAreas.inLoadedArea(helper, target, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            set(level, target, Blocks.TARGET);
            GameTestPack.GAUGE_READINGS.put(target, 1);
            try {
                helper.assertTrue(BlockReadouts.kind(level, target) == ModRegistries.HOLO_READOUTS.get(GameTestPack.GAUGE.location()),
                        "the test pack's Target is not mapped to the gauge: " + BlockReadouts.kind(level, target));
                helper.assertTrue(BlockReadouts.lines(level, target).isEmpty(), "a gauge with nothing for sampleBlock read " + BlockReadouts.lines(level, target));
                GameTestPack.GAUGE_BLOCK_READINGS.put(target, 7);
                helper.assertTrue(BlockReadouts.lines(level, target).equals(List.of("gauge 7")), "the gauge's block reads " + BlockReadouts.lines(level, target));
                helper.assertTrue(BlockReadouts.rowLines(level, target).equals(List.of("gauge 7")), "a row of the gauge reads " + BlockReadouts.rowLines(level, target));
                // The Create Machine source reads the same map: the Target sends the gauge's line, though no machine kind reads it.
                BlockPos linkAt = target.above();
                level.setBlock(linkAt, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(DisplayLinkBlock.FACING, Direction.UP), 3);
                List<String> sent = HoloDisplaySetup.MACHINE.get().provideText(new DisplayLinkContext(level, (DisplayLinkBlockEntity) level.getBlockEntity(linkAt)), null)
                        .stream().map(Component::getString).toList();
                helper.assertTrue(sent.equals(List.of("gauge 7")), "the Machine source sends the Target " + sent);
            } finally {
                GameTestPack.GAUGE_READINGS.remove(target);
                GameTestPack.GAUGE_BLOCK_READINGS.remove(target);
                level.setBlock(target.above(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * A block with no entry reads as {@code device} when it stores energy or fluid (a Heater: its name and its energy, and a row keeps the
     * name, which is no title), and as nothing when it stores neither (stone).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUnmappedBlockReadsAsADeviceOrNothing(GameTestHelper helper) {
        BlockPos heater = new BlockPos(534_800, 80, 0);
        TestAreas.inLoadedArea(helper, heater, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos stone = heater.east(2);
            set(level, heater, ModBlocks.HEATER.get());
            set(level, stone, Blocks.STONE);
            try {
                level.getCapability(Capabilities.EnergyStorage.BLOCK, heater, null).receiveEnergy(1234, false);
                helper.assertTrue(BlockReadouts.kind(level, heater) == null, "a Heater has an entry: " + BlockReadouts.kind(level, heater));
                List<String> lines = BlockReadouts.lines(level, heater);
                String name = ModBlocks.HEATER.get().getName().getString();
                helper.assertTrue(lines.size() == 2 && lines.get(0).equals(name) && lines.get(1).startsWith("Energy 1234 / "), "a Heater reads " + lines);
                helper.assertTrue(BlockReadouts.rowLines(level, heater).equals(lines), "a Heater's row reads " + BlockReadouts.rowLines(level, heater));
                helper.assertTrue(BlockReadouts.kind(level, stone) == null && BlockReadouts.lines(level, stone).isEmpty(),
                        "stone reads " + BlockReadouts.lines(level, stone));
            } finally {
                level.setBlock(heater, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * Every block of {@code #void_reclaimer:display_machines} has an entry, and what the Machine source sends a Display Link for it is
     * what the resolver reads and what the first of the eight kinds the source tried before reads, title and all, and not nothing; its
     * Control Panel row reads the same less the title, as it did when a row guessed the title from its capitals.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void everyDisplayMachineReadsAsItDidBeforeTheMap(GameTestHelper helper) {
        BlockPos corner = new BlockPos(535_200, 80, 0);
        TestAreas.inLoadedArea(helper, corner, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<BlockPos> placed = new ArrayList<>();
            try {
                List<Block> machines = BuiltInRegistries.BLOCK.getTag(ModBlocks.DISPLAY_MACHINES).orElseThrow().stream().map(Holder::value).toList();
                helper.assertTrue(machines.size() >= 9, "the tag holds " + machines.size() + " blocks");
                for (int i = 0; i < machines.size(); i++) {
                    Block block = machines.get(i);
                    BlockPos at = corner.offset(i % 3 * 4, 0, i / 3 * 4);
                    set(level, at, block);
                    placed.add(at);
                    String name = BuiltInRegistries.BLOCK.getKey(block).toString();
                    helper.assertTrue(BlockReadouts.kind(level, at) != null, name + " has no readout entry");
                    List<String> before = List.of();
                    for (int k = 0; k < FORMER_MACHINE_KINDS.size() && before.isEmpty(); k++) {
                        before = ReadoutKinds.lines(FORMER_MACHINE_KINDS.get(k).get(), level, at, at);
                    }
                    helper.assertTrue(!before.isEmpty(), name + " read nothing before the map");
                    helper.assertTrue(BlockReadouts.lines(level, at).equals(before), name + " reads " + BlockReadouts.lines(level, at) + ", before " + before);
                    List<String> row = BlockReadouts.rowLines(level, at);
                    helper.assertTrue(row.equals(before.subList(1, before.size())), name + "'s row reads " + row + ", its lines " + before);

                    BlockPos linkAt = at.above();
                    level.setBlock(linkAt, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(DisplayLinkBlock.FACING, Direction.UP), 3);
                    placed.add(linkAt);
                    DisplayLinkBlockEntity link = (DisplayLinkBlockEntity) level.getBlockEntity(linkAt);
                    List<String> sent = HoloDisplaySetup.MACHINE.get().provideText(new DisplayLinkContext(level, link), null).stream()
                            .map(Component::getString).toList();
                    helper.assertTrue(sent.equals(before), name + " sends " + sent + ", before " + before);
                }
            } finally {
                for (BlockPos at : placed.reversed()) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    /**
     * A kind says whether its first line is a title (the owner's answer n1205c-readout-for-block-q3): an addon's kind made with the
     * two-argument constructor keeps every line in a row, an all-capitals status ("ONLINE") included, and its only line too; one that
     * says it is titled loses its first line in a row and keeps it for the Display Link.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRowLeavesOutAFirstLineOnlyWhenItsKindSaysItIsATitle(GameTestHelper helper) {
        BlockPos plain = new BlockPos(535_600, 80, 0);
        TestAreas.inLoadedArea(helper, plain, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos titled = plain.east(2);
            set(level, plain, Blocks.CARTOGRAPHY_TABLE);
            set(level, titled, Blocks.STONECUTTER);
            List<String> status = List.of("ONLINE", "64 RPM");
            GameTestPack.STATUS_LINES.put(plain, status);
            GameTestPack.STATUS_LINES.put(titled, status);
            try {
                HoloReadout<?> plainKind = BlockReadouts.kind(level, plain);
                HoloReadout<?> titledKind = BlockReadouts.kind(level, titled);
                helper.assertTrue(plainKind == ModRegistries.HOLO_READOUTS.get(GameTestPack.STATUS.location()) && !plainKind.titled(),
                        "the test pack's Cartography Table is not read by the untitled status kind: " + plainKind);
                helper.assertTrue(titledKind == ModRegistries.HOLO_READOUTS.get(GameTestPack.TITLED_STATUS.location()) && titledKind.titled(),
                        "the test pack's Stonecutter is not read by the titled status kind: " + titledKind);
                helper.assertTrue(BlockReadouts.lines(level, plain).equals(status), "the status kind reads " + BlockReadouts.lines(level, plain));
                helper.assertTrue(BlockReadouts.rowLines(level, plain).equals(status), "a row of a kind with no title reads " + BlockReadouts.rowLines(level, plain));
                helper.assertTrue(BlockReadouts.lines(level, titled).equals(status), "the titled kind reads " + BlockReadouts.lines(level, titled));
                helper.assertTrue(BlockReadouts.rowLines(level, titled).equals(List.of("64 RPM")), "a row of a titled kind reads "
                        + BlockReadouts.rowLines(level, titled));
                GameTestPack.STATUS_LINES.put(plain, List.of("ONLINE"));
                helper.assertTrue(BlockReadouts.rowLines(level, plain).equals(List.of("ONLINE")), "a row of a kind with no title and one line reads "
                        + BlockReadouts.rowLines(level, plain));
            } finally {
                GameTestPack.STATUS_LINES.remove(plain);
                GameTestPack.STATUS_LINES.remove(titled);
                level.setBlock(plain, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(titled, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * Each of our kinds that starts with its title in capitals says it is titled, so our rows read as they did when a row guessed the
     * title: all but {@code device} and {@code player}, which start with a block's or a body's name and keep it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void ourKindsWithATitleSayTheyHaveOne(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int ours = 0;
        for (var entry : ReadoutKinds.KINDS.getEntries()) {
            String path = entry.getId().getPath();
            boolean named = path.equals("device") || path.equals("player");
            ours++;
            if (entry.get().titled() == named) {
                wrong.add(path + (named ? " says it has a title" : " says it has none"));
            }
        }
        helper.assertTrue(ours >= 14, "only " + ours + " kinds of ours");
        helper.assertTrue(wrong.isEmpty(), "our kinds: " + wrong);
        helper.succeed();
    }

    /**
     * A Gravity Generator reads its own kind: running, its field and its use; its lines follow its setters (a new radius, a box, a
     * push), and switched off it says so, with redstone named when a signal holds it too, as its goggles do. A projector beside it,
     * unpinned, reads the same lines.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGravityGeneratorsReadoutFollowsItsSettingsAndItsSwitch(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
            set(level, at, ModBlocks.GRAVITY_GENERATOR.get());
            GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) level.getBlockEntity(at);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                try {
                    helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.GRAVITY_GENERATOR.get(), "the generator's kind: " + BlockReadouts.kind(level, at));
                    List<String> running = BlockReadouts.lines(level, at);
                    helper.assertTrue(generator.isLit(), "a powered generator is dark");
                    helper.assertTrue(running.size() == 6 && running.get(0).equals("GRAVITY GENERATOR") && running.get(1).equals("On")
                            && running.get(2).equals("Plane field, radius 16") && running.get(5).equals("Uses " + generator.energyPerTick() + " FE/t"),
                            "a running generator reads " + running);
                    helper.assertTrue(ReadoutKinds.lines(ReadoutKinds.GRAVITY_GENERATOR.get(), level, at.above(), null).equals(running),
                            "a projector above it reads " + ReadoutKinds.lines(ReadoutKinds.GRAVITY_GENERATOR.get(), level, at.above(), null));

                    generator.setRadius(9);
                    generator.setStrength(-0.5);
                    List<String> set = BlockReadouts.lines(level, at);
                    helper.assertTrue(set.get(2).equals("Plane field, radius 9") && set.get(3).equals("Strength -50%, pushing"), "after its setters it reads " + set);
                    generator.setBoxShape(true);
                    generator.setBox(10, 4, 6);
                    helper.assertTrue(BlockReadouts.lines(level, at).get(2).equals("Plane field, 10 x 4 x 6 box"), "a box reads " + BlockReadouts.lines(level, at));

                    generator.setOn(false);
                    List<String> off = BlockReadouts.rowLines(level, at);
                    helper.assertTrue(off.get(0).equals("Switched off") && off.get(4).startsWith("Needs "), "switched off, its row reads " + off);
                    level.setBlock(at.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    helper.runAfterDelay(3, () -> {
                        try {
                            helper.assertTrue(generator.isPowered(), "the redstone block gives no signal");
                            List<String> both = BlockReadouts.lines(level, at);
                            helper.assertTrue(both.get(1).equals("Switched off by redstone"), "off by both, it reads " + both);
                        } finally {
                            level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        helper.succeed();
                    });
                } catch (RuntimeException failed) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    throw failed;
                }
            });
        });
    }

    /**
     * An Artificial Mass reads its own kind: its mass follows {@code setMass}, powered it runs and says so with its use, and a
     * redstone block beside it switches it off, named as its goggles name it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anArtificialMassReadoutFollowsItsMassAndItsPower(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 2_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
            set(level, at, ModBlocks.ARTIFICIAL_MASS.get());
            ArtificialMassBlockEntity mass = (ArtificialMassBlockEntity) level.getBlockEntity(at);
            helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.ARTIFICIAL_MASS.get(), "the mass's kind: " + BlockReadouts.kind(level, at));
            List<String> dark = BlockReadouts.lines(level, at);
            helper.assertTrue(dark.get(0).equals("ARTIFICIAL MASS") && dark.get(1).equals("Dark: needs FE") && dark.get(5).startsWith("Needs "),
                    "an unpowered mass reads " + dark);
            mass.setMass(0.25);
            helper.assertTrue(BlockReadouts.lines(level, at).get(2).equals("Mass 25%"), "after setMass it reads " + BlockReadouts.lines(level, at));
            mass.energy().receiveEnergy(mass.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                try {
                    List<String> running = BlockReadouts.lines(level, at);
                    helper.assertTrue(mass.isLit(), "a powered mass is dark");
                    helper.assertTrue(running.get(1).equals("On") && running.get(5).equals("Uses " + mass.energyPerTick() + " FE/t"),
                            "a running mass reads " + running);
                    helper.assertTrue(ReadoutKinds.lines(ReadoutKinds.ARTIFICIAL_MASS.get(), level, at.above(), null).equals(running),
                            "a projector above it reads " + ReadoutKinds.lines(ReadoutKinds.ARTIFICIAL_MASS.get(), level, at.above(), null));
                    level.setBlock(at.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    helper.runAfterDelay(3, () -> {
                        try {
                            List<String> off = BlockReadouts.lines(level, at);
                            helper.assertTrue(off.get(1).equals("Switched off by redstone") && off.get(5).startsWith("Needs "), "switched off, it reads " + off);
                        } finally {
                            level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        helper.succeed();
                    });
                } catch (RuntimeException failed) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    throw failed;
                }
            });
        });
    }

    /**
     * A Station Anchor in the world reads its own kind: not assembled, with the most blocks it may hold; its hold switch and its
     * reserve follow {@code setHoldSwitch} and the energy it is given.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationAnchorsReadoutFollowsItsSwitchAndItsReserve(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 4_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            set(level, at, ModBlocks.STATION_ANCHOR.get());
            StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) level.getBlockEntity(at);
            try {
                helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.STATION_ANCHOR.get(), "the anchor's kind: " + BlockReadouts.kind(level, at));
                anchor.setHoldSwitch(true);
                List<String> first = BlockReadouts.lines(level, at);
                helper.assertTrue(first.get(0).equals("STATION ANCHOR") && first.get(1).equals("Station: " + anchor.stationName())
                        && first.get(2).equals("Reserve 0%") && first.get(3).equals("Hold switch on")
                        && first.get(4).equals("Not assembled: up to " + anchor.maxBlocks() + " blocks"), "a new Anchor reads " + first);
                anchor.setHoldSwitch(false);
                helper.assertTrue(BlockReadouts.lines(level, at).get(3).equals("Hold switch off"), "switched off it reads " + BlockReadouts.lines(level, at));
                anchor.energy().receiveEnergy(anchor.energyCapacity() / 2, false);
                List<String> fed = BlockReadouts.lines(level, at);
                helper.assertTrue(fed.get(2).equals("Reserve 50%") && fed.get(5).equals("Energy " + anchor.energyCapacity() / 2 + " / " + anchor.energyCapacity() + " FE"),
                        "given half its buffer it reads " + fed);
            } finally {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * A Station Core in the world reads its own kind: not assembled, with the most blocks it may hold, and its chest; its name follows
     * {@code setStationName} and its chest line the items put in it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationCoresReadoutFollowsItsNameAndItsChest(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 6_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            set(level, at, ModBlocks.STATION_CORE.get());
            StationCoreBlockEntity core = (StationCoreBlockEntity) level.getBlockEntity(at);
            try {
                helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.STATION_CORE.get(), "the core's kind: " + BlockReadouts.kind(level, at));
                List<String> first = BlockReadouts.lines(level, at);
                helper.assertTrue(first.get(0).equals("STATION CORE") && first.get(1).equals("Station: " + core.stationName())
                        && first.get(2).equals("Not assembled: up to " + core.maxBlocks() + " blocks")
                        && first.get(3).equals("Chest: " + core.chestSlots() + " slots open, 0 filled"), "a new Core reads " + first);
                core.setStationName("Test Kestrel");
                helper.assertTrue(BlockReadouts.lines(level, at).get(1).equals("Station: Test Kestrel"), "renamed it reads " + BlockReadouts.lines(level, at));
                core.chest().insertItem(0, new ItemStack(Items.COBBLESTONE, 3), false);
                core.chest().insertItem(1, new ItemStack(Items.DIRT, 3), false);
                List<String> filled = BlockReadouts.lines(level, at);
                helper.assertTrue(filled.get(3).equals("Chest: " + core.chestSlots() + " slots open, 2 filled"), "given two stacks it reads " + filled);
            } finally {
                core.clearContent();
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * A Fabricator reads its own kind: idle, its queue empty, no energy; a job paid from a chest beside it shows as the job in front and
     * in the queue, and Forge Energy put in shows on its energy line.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFabricatorsReadoutFollowsItsJobAndItsEnergy(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 8_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            set(level, at, ModBlocks.FABRICATOR.get());
            set(level, at.east(), Blocks.CHEST);
            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) level.getBlockEntity(at);
            ((ChestBlockEntity) level.getBlockEntity(at.east())).setItem(0, new ItemStack(Items.OAK_PLANKS, 2));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 2, at.getZ() + 0.5);
            player.getInventory().clearContent();
            try {
                helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.FABRICATOR.get(), "the Fabricator's kind: " + BlockReadouts.kind(level, at));
                int capacity = fabricator.energyCapacity();
                List<String> first = BlockReadouts.lines(level, at);
                helper.assertTrue(first.equals(List.of("FABRICATOR", "Idle", "Queue: 0 of " + com.voidreclaimer.Config.FABRICATOR_QUEUE.get(),
                        "Energy 0 / " + capacity + " FE")), "a new Fabricator reads " + first);
                FabricatorRules.Result queued = Fabricator.queue(player, fabricator, ResourceLocation.withDefaultNamespace("stick"));
                helper.assertTrue(queued == FabricatorRules.Result.QUEUED, "the stick was not queued: " + queued);
                List<String> working = BlockReadouts.lines(level, at);
                helper.assertTrue(working.get(1).startsWith("Making Stick, ") && working.get(2).equals("Queue: 1 of " + com.voidreclaimer.Config.FABRICATOR_QUEUE.get()),
                        "with a job it reads " + working);
                fabricator.energy().receiveEnergy(100, false);
                List<String> powered = BlockReadouts.lines(level, at);
                helper.assertTrue(powered.get(powered.size() - 1).equals("Energy 100 / " + capacity + " FE"), "given 100 FE it reads " + powered);
            } finally {
                fabricator.clearContent();
                level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A Probe Launcher reads its own kind: a new one needs a payload and has no casings or energy; a payload loaded shows by name and the
     * state moves on to the casing it lacks, casings show as counted, and Forge Energy put in shows on its energy line.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aProbeLaunchersReadoutFollowsItsLoadAndItsEnergy(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 10_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            set(level, at, ModBlocks.PROBE_LAUNCHER.get());
            com.voidreclaimer.probe.ProbeLauncherBlockEntity launcher = (com.voidreclaimer.probe.ProbeLauncherBlockEntity) level.getBlockEntity(at);
            try {
                helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.PROBE_LAUNCHER.get(), "the Probe Launcher's kind: " + BlockReadouts.kind(level, at));
                int capacity = launcher.energyCapacity();
                String range = "Range: " + (long) launcher.range() + " blocks, with 0 coils";
                List<String> first = BlockReadouts.lines(level, at);
                helper.assertTrue(first.equals(List.of("PROBE LAUNCHER", "Needs a payload", "0 casings", "Energy 0 / " + capacity + " FE", range)),
                        "a new Probe Launcher reads " + first);
                launcher.payload().setStackInSlot(0, new ItemStack(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()));
                launcher.casings().setStackInSlot(0, new ItemStack(com.voidreclaimer.registry.ModItems.PROBE_CASING.get(), 3));
                String shell = new ItemStack(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()).getHoverName().getString();
                List<String> loaded = BlockReadouts.lines(level, at);
                helper.assertTrue(loaded.subList(1, 4).equals(List.of("Type where to aim", "Payload: " + shell, "3 casings")),
                        "loaded it reads " + loaded);
                launcher.energy().receiveEnergy(100, false);
                launcher.setTarget(at.east(40));
                List<String> powered = BlockReadouts.lines(level, at);
                helper.assertTrue(powered.get(4).equals("Energy 100 / " + capacity + " FE")
                        && powered.get(powered.size() - 1).equals("Aimed at " + (at.getX() + 40) + " " + at.getY() + " " + at.getZ()),
                        "given 100 FE and a target it reads " + powered);
            } finally {
                launcher.clearContent();
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * A Data Monolith reads its own kind: set down, every cell of its shape is left to fill, and a cell filled with its stone takes one off
     * the count its right-click gives.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDataMonolithsReadoutCountsTheCellsLeftToFill(GameTestHelper helper) {
        BlockPos at = new BlockPos(538_000, 80, 12_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            set(level, at, ModBlocks.DATA_MONOLITH.get());
            com.voidreclaimer.api.monolith.MonolithShape shape = com.voidreclaimer.monolith.Monoliths.shape(level);
            BlockPos cell = shape.cells().stream().map(at::offset).filter(level::hasChunkAt).findFirst().orElseThrow();
            try {
                helper.assertTrue(BlockReadouts.kind(level, at) == ReadoutKinds.DATA_MONOLITH.get(), "the Data Monolith's kind: " + BlockReadouts.kind(level, at));
                int cells = shape.cells().size();
                List<String> first = BlockReadouts.lines(level, at);
                helper.assertTrue(first.equals(List.of("DATA MONOLITH", cells + " of " + cells + " blocks left to fill", "with the Nanite Swarm")),
                        "a Data Monolith just set down reads " + first);
                level.setBlock(cell, com.voidreclaimer.monolith.Monoliths.fill(shape).defaultBlockState(), 3);
                List<String> filled = BlockReadouts.lines(level, at);
                helper.assertTrue(filled.get(1).equals((cells - 1) + " of " + cells + " blocks left to fill"), "with a cell filled it reads " + filled);
            } finally {
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }
}
