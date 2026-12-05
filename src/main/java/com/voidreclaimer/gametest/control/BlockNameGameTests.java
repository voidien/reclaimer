package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Block names kept through breaking and placing (the owner's answers {@code cp-names-kept} and {@code cp-name-store}, 2026-12-03):
 * every block of ours with a block entity drops an item carrying its {@code minecraft:custom_name}, and set down from it gets the name
 * back; the Station Core, Station Anchor and Backup Core, which own their names, give theirs to the item and take it from one. A ship's
 * assembly is {@code BlockNameShipGameTests} (aero), a restart {@code RestartGameTests.aNamedBlockKeepsItsNameOverARestart}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockNameGameTests {
    private static final BlockPos EVERY_SPOT = new BlockPos(772_000, 80, 0);
    private static final BlockPos OWN_SPOT = new BlockPos(773_000, 80, 0);
    private static final BlockPos OLD_SPOT = new BlockPos(774_000, 80, 0);
    private static final BlockPos KEPT_SPOT = new BlockPos(775_000, 80, 0);
    private static final BlockPos BEARING_SPOT = new BlockPos(776_000, 80, 0);

    private BlockNameGameTests() {}

    /**
     * Every block of ours with a block entity and an item, named by its item, drops that item named, and set down from the drop is named
     * again: broken a second time, its item still carries the name. A block whose drop loses the name, or that drops no item of its own,
     * is listed.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void everyBlockOfOursKeepsItsNameThroughBreakingAndPlacing(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, EVERY_SPOT, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<String> problems = new ArrayList<>();
            int checked = 0;
            for (var holder : ModBlocks.BLOCKS.getEntries()) {
                Block block = holder.get();
                Item item = block.asItem();
                if (!(block instanceof EntityBlock) || item == Items.AIR) {
                    continue;
                }
                checked++;
                String name = "Named " + holder.getId().getPath();
                ItemStack first = roundTrip(level, EVERY_SPOT, block, named(item, name), problems);
                if (first != null) {
                    roundTrip(level, EVERY_SPOT, block, first, problems);
                }
            }
            level.setBlock(EVERY_SPOT, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(checked > 40, "only " + checked + " blocks of ours with a block entity were found");
            helper.assertTrue(problems.isEmpty(), "names lost: " + problems);
            helper.succeed();
        });
    }

    /**
     * {@code block} set down at {@code pos} from {@code from} as a placed item does it, then broken: its own drop, which must carry
     * {@code from}'s name; null, and a problem noted, when it does not.
     */
    @Nullable
    private static ItemStack roundTrip(ServerLevel level, BlockPos pos, Block block, ItemStack from, List<String> problems) {
        String name = from.getHoverName().getString();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        BlockState state = block.defaultBlockState();
        level.setBlock(pos, state, 3);
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            problems.add(block + ": no block entity");
            return null;
        }
        be.applyComponentsFromItemStack(from);
        be.setChanged();
        ItemStack own = ownDrop(level, pos, block);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        if (own.isEmpty()) {
            problems.add(block + ": drops no item of its own");
            return null;
        }
        Component kept = own.get(DataComponents.CUSTOM_NAME);
        if (kept == null || !kept.getString().equals(name)) {
            problems.add(block + ": dropped " + own + " named " + kept + ", not " + name);
            return null;
        }
        return own;
    }

    /**
     * The Station Core, Station Anchor and Backup Core, placed from items named in an anvil, take the names as their own (the core's
     * chest title, the Backup Core's row on its owner's respawn list); broken, their items carry them, and placed again by the player
     * they keep them. An unnamed Backup Core is still "Core N", N the owner's count of cores; broken, its item carries no name and stacks
     * with a fresh core, and set down again it is numbered afresh ({@code n1205c-names-core-item-default}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theBlocksThatOwnTheirNamesTakeThemFromTheItemAndGiveThemBack(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, OWN_SPOT, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, OWN_SPOT.getX() + 0.5, OWN_SPOT.getY(), OWN_SPOT.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            try {
                BlockPos core = OWN_SPOT.offset(2, 0, 0);
                BlockPos anchor = OWN_SPOT.offset(4, 0, 0);
                BlockPos backup = OWN_SPOT.offset(6, 0, 0);
                BlockPos plain = OWN_SPOT.offset(8, 0, 0);
                for (BlockPos at : List.of(core, anchor, backup, plain)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                place(player, core, named(ModBlocks.STATION_CORE.get().asItem(), "Harbour"));
                place(player, anchor, named(ModBlocks.STATION_ANCHOR.get().asItem(), "Moor"));
                place(player, backup, named(ModBlocks.BACKUP_CORE.get().asItem(), "Lifeboat"));
                place(player, plain, new ItemStack(ModBlocks.BACKUP_CORE.get()));
                List<String> problems = new ArrayList<>();
                ownNames(player, level, core, anchor, backup, "Harbour", "Moor", "Lifeboat", problems);
                BackupCoreBlockEntity unnamed = (BackupCoreBlockEntity) level.getBlockEntity(plain);
                if (!"Core 2".equals(unnamed.name()) || !listedAs(player, level, plain).equals("Core 2")) {
                    problems.add("the unnamed core is '" + unnamed.name() + "', listed as '" + listedAs(player, level, plain) + "', not Core 2");
                }
                // Broken, each item carries the name; placed again by its owner, each block has it back.
                for (BlockPos at : List.of(core, anchor, backup)) {
                    Block block = level.getBlockState(at).getBlock();
                    ItemStack drop = ownDrop(level, at, block);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    place(player, at.above(2), drop);
                }
                ownNames(player, level, core.above(2), anchor.above(2), backup.above(2), "Harbour", "Moor", "Lifeboat", problems);
                // The default "Core 2" is not a given name: its item is a plain Backup Core, and set down it is a "Core N" afresh.
                ItemStack plainDrop = ownDrop(level, plain, ModBlocks.BACKUP_CORE.get());
                if (plainDrop.has(DataComponents.CUSTOM_NAME) || !ItemStack.isSameItemSameComponents(plainDrop, new ItemStack(ModBlocks.BACKUP_CORE.get()))) {
                    problems.add("the unnamed core's item is " + plainDrop + " named " + plainDrop.get(DataComponents.CUSTOM_NAME) + ", not a plain Backup Core");
                }
                level.setBlock(plain, Blocks.AIR.defaultBlockState(), 3);
                place(player, plain.above(2), plainDrop);
                if (!(level.getBlockEntity(plain.above(2)) instanceof BackupCoreBlockEntity again) || again.nameGiven()
                        || !again.name().matches("Core \\d+") || !again.name().equals(listedAs(player, level, plain.above(2)))) {
                    problems.add("the unnamed core set down again is " + level.getBlockEntity(plain.above(2)) + ", not numbered afresh");
                }
                for (BlockPos at : List.of(core.above(2), anchor.above(2), backup.above(2), plain, plain.above(2))) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** The names the three blocks at {@code core}, {@code anchor} and {@code backup} go by, each checked against what it should be. */
    private static void ownNames(ServerPlayer player, ServerLevel level, BlockPos core, BlockPos anchor, BlockPos backup,
                                 String coreName, String anchorName, String backupName, List<String> problems) {
        if (!(level.getBlockEntity(core) instanceof StationCoreBlockEntity station)) {
            problems.add("no Station Core at " + core);
        } else if (!coreName.equals(station.stationName()) || !coreName.equals(station.getDisplayName().getString())
                || !coreName.equals(ownDrop(level, core, station.getBlockState().getBlock()).getHoverName().getString())) {
            problems.add("the Station Core is '" + station.stationName() + "', its chest '" + station.getDisplayName().getString() + "', not " + coreName);
        }
        if (!(level.getBlockEntity(anchor) instanceof StationAnchorBlockEntity held)) {
            problems.add("no Station Anchor at " + anchor);
        } else if (!anchorName.equals(held.stationName())) {
            problems.add("the Station Anchor is '" + held.stationName() + "', not " + anchorName);
        }
        if (!(level.getBlockEntity(backup) instanceof BackupCoreBlockEntity saved)) {
            problems.add("no Backup Core at " + backup);
        } else if (!backupName.equals(saved.name()) || !backupName.equals(listedAs(player, level, backup))) {
            problems.add("the Backup Core is '" + saved.name() + "', listed as '" + listedAs(player, level, backup) + "', not " + backupName);
        }
    }

    /** The name {@code player}'s respawn list gives the core at {@code pos}, or "" when it does not list one there. */
    private static String listedAs(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return BackupCores.list(player).cores().stream().filter(entry -> entry.pos().dimension().equals(level.dimension()) && entry.pos().pos().equals(pos))
                .map(BackupCoreList.Entry::name).findFirst().orElse("");
    }

    /**
     * Saves from before (L134's rule 9): a Station Core and an Anchor saved with only {@code station_name}, and a Backup Core with only
     * {@code name}, drop items carrying those names. A Station Core renamed by CC after its anvil name, saved with both the container's
     * {@code CustomName} and {@code station_name}, goes by the station's name alone, its chest's title too, and one whose station name
     * was cleared drops an unnamed item, never the stale container name. A block entity saved with a gone mod's component beside its name
     * still drops its item named.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void namesSavedTheOldWayStillRead(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, OLD_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            List<String> problems = new ArrayList<>();
            CompoundTag station = new CompoundTag();
            station.putString("station_name", "Old Port");
            oldSave(level, OLD_SPOT, ModBlocks.STATION_CORE.get(), station, "Old Port", problems);
            oldSave(level, OLD_SPOT, ModBlocks.STATION_ANCHOR.get(), station, "Old Port", problems);
            CompoundTag core = new CompoundTag();
            core.putString("name", "Old Core");
            oldSave(level, OLD_SPOT, ModBlocks.BACKUP_CORE.get(), core, "Old Core", problems);
            // A core saved before name_given with a default's shape drops a plain item; one saved since keeps the flag it was saved with.
            CompoundTag numbered = new CompoundTag();
            numbered.putString("name", "Core 7");
            oldSave(level, OLD_SPOT, ModBlocks.BACKUP_CORE.get(), numbered, null, problems);
            CompoundTag chosen = numbered.copy();
            chosen.putBoolean("name_given", true);
            oldSave(level, OLD_SPOT, ModBlocks.BACKUP_CORE.get(), chosen, "Core 7", problems);
            CompoundTag both = station.copy();
            both.putString("station_name", "Renamed");
            both.putString("CustomName", Component.Serializer.toJson(Component.literal("Anvil"), registries));
            oldSave(level, OLD_SPOT, ModBlocks.STATION_CORE.get(), both, "Renamed", problems);
            level.setBlock(OLD_SPOT, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            level.getBlockEntity(OLD_SPOT).loadCustomOnly(both, registries);
            String title = ((StationCoreBlockEntity) level.getBlockEntity(OLD_SPOT)).getDisplayName().getString();
            if (!"Renamed".equals(title)) {
                problems.add("the renamed core's chest is titled " + title);
            }
            // A block entity saved with a gone mod's component beside its name: the name still reads.
            CompoundTag components = new CompoundTag();
            components.put("minecraft:custom_name", net.minecraft.network.chat.ComponentSerialization.CODEC
                    .encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), Component.literal("Drifter")).getOrThrow());
            components.putInt("gone_mod:affix", 1);
            CompoundTag generator = new CompoundTag();
            generator.put("components", components);
            oldSave(level, OLD_SPOT, ModBlocks.GRAVITY_GENERATOR.get(), generator, "Drifter", problems);
            CompoundTag cleared = both.copy();
            cleared.putString("station_name", "");
            oldSave(level, OLD_SPOT, ModBlocks.STATION_CORE.get(), cleared, null, problems);
            level.setBlock(OLD_SPOT, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    /** {@code block} loaded at {@code pos} from {@code saved} and broken: its item must be named {@code expected} (null: no name). */
    private static void oldSave(ServerLevel level, BlockPos pos, Block block, CompoundTag saved, @Nullable String expected, List<String> problems) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        level.getBlockEntity(pos).loadWithComponents(saved.copy(), level.registryAccess());
        ItemStack own = ownDrop(level, pos, block);
        Component name = own.get(DataComponents.CUSTOM_NAME);
        if (expected == null ? name != null : name == null || !expected.equals(name.getString())) {
            problems.add(block + " saved as " + saved + " dropped " + own + " named " + name + ", not " + expected);
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    /**
     * A named Station Core that keeps a gone mod's stack (L134) drops an item that carries both, whole: the name, and the stack it
     * can't read. Set down from it, the core has both back.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aNamedBlockKeepingAStackItCantReadCarriesBoth(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, KEPT_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            Block block = ModBlocks.STATION_CORE.get();
            level.setBlock(KEPT_SPOT, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(KEPT_SPOT, block.defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) level.getBlockEntity(KEPT_SPOT);
            core.loadCustomOnly(KeptItemsGameTests.plainSaved(registries), registries);
            core.setStationName("Keeper");
            ItemStack own = ownDrop(level, KEPT_SPOT, block);
            level.setBlock(KEPT_SPOT, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue("Keeper".equals(own.getHoverName().getString()) && SavedStacks.carriedUnread(own) == 2,
                    "the core's item is named " + own.getHoverName().getString() + " and carries " + SavedStacks.carriedUnread(own) + " stacks it can't read");
            level.setBlock(KEPT_SPOT.above(2), block.defaultBlockState(), 3);
            BlockEntity again = level.getBlockEntity(KEPT_SPOT.above(2));
            again.applyComponentsFromItemStack(own);
            var items = again.saveCustomOnly(registries).getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND);
            String name = ((StationCoreBlockEntity) again).stationName();
            level.setBlock(KEPT_SPOT.above(2), Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue("Keeper".equals(name), "set down, the core is named " + name);
            helper.assertTrue(KeptItemsGameTests.ids(items, entry -> entry).containsAll(List.of("gone_mod:part", "minecraft:iron_pickaxe")),
                    "set down, the core keeps " + items);
            helper.succeed();
        });
    }

    /**
     * Create's contraptions copy a block entity's saved data, its components with it: a named Gravity Generator and a named Station Core
     * a bearing takes up and puts back keep their names.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aNamedBlockABearingTakesUpKeepsItsName(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, BEARING_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos bearing = BEARING_SPOT.below();
            BlockPos generator = BEARING_SPOT;
            BlockPos core = BEARING_SPOT.above();
            for (BlockPos at : List.of(bearing, generator, core)) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(bearing, com.simibubi.create.AllBlocks.MECHANICAL_BEARING.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP), 3);
            level.setBlock(generator, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            level.getBlockEntity(generator).applyComponentsFromItemStack(named(ModBlocks.GRAVITY_GENERATOR.get().asItem(), "Ballast"));
            level.setBlock(core, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            level.getBlockEntity(core).applyComponentsFromItemStack(named(ModBlocks.STATION_CORE.get().asItem(), "Spinner"));
            var contraption = new com.simibubi.create.content.contraptions.bearing.BearingContraption(false, Direction.UP);
            try {
                helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
            } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                helper.fail("the bearing could not take the blocks up: " + e.getMessage());
            }
            contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
            contraption.getStorage().initialize();
            helper.assertTrue(!(level.getBlockEntity(generator) instanceof GravityGeneratorBlockEntity), "the generator stayed in the world");
            contraption.addBlocksToWorld(level, new com.simibubi.create.content.contraptions.StructureTransform(contraption.anchor,
                    Direction.Axis.Y, net.minecraft.world.level.block.Rotation.NONE, net.minecraft.world.level.block.Mirror.NONE));
            Component ballast = level.getBlockEntity(generator) == null ? null : level.getBlockEntity(generator).components().get(DataComponents.CUSTOM_NAME);
            String spinner = level.getBlockEntity(core) instanceof StationCoreBlockEntity station ? station.stationName() : "no core";
            String dropped = ownDrop(level, generator, ModBlocks.GRAVITY_GENERATOR.get()).getHoverName().getString();
            for (BlockPos at : List.of(bearing, generator, core)) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.assertTrue(ballast != null && "Ballast".equals(ballast.getString()) && "Ballast".equals(dropped),
                    "put back, the generator is named " + ballast + " and drops " + dropped);
            helper.assertTrue("Spinner".equals(spinner), "put back, the core is named " + spinner);
            helper.succeed();
        });
    }

    /** {@code item} named {@code name}, as an anvil names it. */
    public static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    /** What the block at {@code pos} drops of its own item, by its loot table with its block entity, as a break without a tool drops it. */
    public static ItemStack ownDrop(ServerLevel level, BlockPos pos, Block block) {
        return Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos)).stream()
                .filter(stack -> stack.is(block.asItem())).findFirst().orElse(ItemStack.EMPTY);
    }

    /** {@code player} places {@code stack} at {@code pos} as a hand does, so the block's own placing (a Backup Core's owner) runs. */
    public static void place(ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(player.serverLevel(), player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit));
    }
}
