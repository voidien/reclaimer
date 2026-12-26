package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * CC track, item 6: a computer next to one of our blocks gets CC's own {@code inventory}, {@code tank} and {@code energy_storage} functions
 * (and a cable or a hopper gets the block's items, fluid and energy) only when the block offers the matching capability. This goes
 * through every block of ours that has a block entity, finds what the entity holds (a field of an item, fluid or energy kind, or the
 * entity being a container itself) and requires the capability on all six sides, and CC's built-in functions in its real peripheral for the block. A
 * block that keeps something inside on purpose says so in {@link #KEPT_INSIDE}, with the reason; one that is reached by a single side on
 * purpose is in {@link #ONE_SIDE}, and must offer it there and nowhere else.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StorageCapabilityGameTests {
    private static final BlockPos SPOT = new BlockPos(520_000, 80, 0);

    /** What a block entity holds for itself, with no capability on purpose: {@code "Class.field"} (or {@code "Class"} for all its fields) to why. */
    private static final Map<String, String> KEPT_INSIDE = Map.of(
            "BlueprintPrinterBlockEntity.slot", "one schematic, loaded by hand: a hopper or funnel below would pull it out mid-print (a default taken alone, Running page row n1115b-printer-controls)",
            "ShelfBlockEntity.shown", "what a shelf shows is put there and taken by hand only, as on a table (the owner's pick of 2026-12-25: hands only)",
            "TableBlockEntity.lying", "what lies on a table is laid and taken by hand only (a default taken alone, agent board row n1225h-lived-table-hoppers)");

    /** What is reached by one side only, on purpose: {@code "Class.field"} to that side of the block as {@code defaultBlockState()} places it. */
    private static final Map<String, Direction> ONE_SIDE = Map.of(
            "AirVentBlockEntity.handler", Direction.DOWN); // its back, where its pipe or tank is; the grille faces the room (it is placed facing up)

    private record Kind(String name, BlockCapability<?, Direction> capability, List<Class<?>> types, List<String> ccFunctions) {}

    private static final List<Kind> KINDS = List.of(
            new Kind("items", Capabilities.ItemHandler.BLOCK, List.of(IItemHandler.class, Container.class, NonNullList.class), List.of("size", "list", "getItemDetail", "pushItems", "pullItems")),
            new Kind("fluid", Capabilities.FluidHandler.BLOCK, List.of(IFluidHandler.class), List.of("tanks", "pushFluid", "pullFluid")),
            new Kind("energy", Capabilities.EnergyStorage.BLOCK, List.of(IEnergyStorage.class), List.of("getEnergy", "getEnergyCapacity")));

    private StorageCapabilityGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void everyBlockThatHoldsSomethingShowsItToCablesAndComputers(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<String> gaps = new ArrayList<>();
            List<String> notPlaced = new ArrayList<>();
            TreeSet<String> checked = new TreeSet<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                var id = BuiltInRegistries.BLOCK.getKey(block);
                if (!id.getNamespace().equals(VoidReclaimer.MOD_ID) || !(block instanceof EntityBlock)) {
                    continue;
                }
                BlockEntity entity;
                try {
                    level.setBlock(SPOT, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(SPOT, block.defaultBlockState(), 3);
                    entity = level.getBlockEntity(SPOT);
                } catch (RuntimeException e) {
                    notPlaced.add(id.getPath() + " (" + e + ")");
                    continue;
                }
                if (entity == null) {
                    notPlaced.add(id.getPath() + " (no block entity)");
                    continue;
                }
                checked.add(id.getPath());
                for (Kind kind : KINDS) {
                    String held = holds(entity, kind);
                    if (held == null) {
                        continue;
                    }
                    Direction only = ONE_SIDE.get(held);
                    List<String> blind = new ArrayList<>();
                    List<String> extra = new ArrayList<>();
                    for (Direction side : Direction.values()) {
                        boolean offered = level.getCapability(kind.capability(), SPOT, side) != null;
                        boolean meant = only == null || side == only;
                        if (meant && !offered) {
                            blind.add(side.getName());
                        } else if (!meant && offered) {
                            extra.add(side.getName());
                        }
                    }
                    if (!extra.isEmpty()) {
                        gaps.add(id.getPath() + " (" + held + ") is reached by its " + only.getName() + " side only, but offers " + kind.name() + " on " + String.join(", ", extra));
                    }
                    if (!blind.isEmpty()) {
                        gaps.add(id.getPath() + " holds " + kind.name() + " (" + held + ") but offers no " + kind.name() + " capability on " + String.join(", ", blind));
                        continue;
                    }
                    var lookup = CCPeripheralGameTests.Lookup.whole(level, SPOT, only == null ? Direction.UP : only);
                    List<String> missing = new ArrayList<>(kind.ccFunctions());
                    missing.removeAll(lookup.methods);
                    if (lookup.type == null || !missing.isEmpty()) {
                        gaps.add(id.getPath() + " holds " + kind.name() + " (" + held + ") and CC's peripheral lacks " + missing + ": " + lookup.methods);
                    }
                }
            }
            level.setBlock(SPOT, Blocks.AIR.defaultBlockState(), 3);
            VoidReclaimer.LOGGER.info("STORAGE checked {} blocks: {}; not placed: {}", checked.size(), checked, notPlaced);
            helper.assertTrue(checked.size() >= 20, "only " + checked.size() + " block entities were looked at: " + checked + "; not placed: " + notPlaced);
            helper.assertTrue(gaps.isEmpty(), gaps.size() + " blocks hold what they do not show: " + gaps);
            helper.succeed();
        });
    }

    /** The field (or {@code "itself"}) by which {@code entity} holds something of this kind, or null when it holds none or keeps it inside on purpose. */
    private static String holds(BlockEntity entity, Kind kind) {
        for (Class<?> type : kind.types()) {
            if (type != NonNullList.class && type.isInstance(entity)) {
                return "itself";
            }
        }
        for (Class<?> c = entity.getClass(); c != null && c != BlockEntity.class && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !holdsKind(field, kind)) {
                    continue;
                }
                String name = c.getSimpleName() + "." + field.getName();
                if (KEPT_INSIDE.containsKey(name) || KEPT_INSIDE.containsKey(c.getSimpleName())) {
                    continue;
                }
                return name;
            }
        }
        return null;
    }

    private static boolean holdsKind(Field field, Kind kind) {
        for (Class<?> type : kind.types()) {
            if (type.isAssignableFrom(field.getType())) {
                return type != NonNullList.class || field.getGenericType().getTypeName().contains("ItemStack");
            }
        }
        return false;
    }
}
