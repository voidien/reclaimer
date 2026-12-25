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
    private static final BlockPos RENAME_SPOT = new BlockPos(781_000, 80, 0);
    private static final BlockPos REFUSE_SPOT = new BlockPos(782_000, 80, 0);
    private static final BlockPos OTHERS_SPOT = new BlockPos(783_000, 80, 0);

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
                // A wreck's Sealed Door drops nothing by design, so no item of it can lose a name. A painted plate is no item's own block: it was a
                // plain plate, which keeps no name, and drops one.
                if (!(block instanceof EntityBlock) || item == Items.AIR || block == ModBlocks.WRECK_DOOR.get()
                        || block instanceof com.voidreclaimer.hull.StenciledPlateBlock) {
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

    /**
     * A rename through {@code BlockNames} (block-names-api) reads back the same on every surface: CC's {@code getLabel}, the Station
     * Core's chest title and CC {@code getName}, the Backup Core's row on its owner's respawn list, and a plain block of ours' drop. An
     * empty name clears each back to its default: the station's own, the core's "Core N", the plain block's none.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRenameReadsTheSameEverywhere(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, RENAME_SPOT, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, RENAME_SPOT.getX() + 0.5, RENAME_SPOT.getY(), RENAME_SPOT.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BlockPos core = RENAME_SPOT.offset(2, 0, 0);
            BlockPos anchor = RENAME_SPOT.offset(4, 0, 0);
            BlockPos backup = RENAME_SPOT.offset(6, 0, 0);
            BlockPos plain = RENAME_SPOT.offset(8, 0, 0);
            try {
                for (BlockPos at : List.of(core, anchor, backup, plain)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                place(player, core, new ItemStack(ModBlocks.STATION_CORE.get()));
                place(player, anchor, new ItemStack(ModBlocks.STATION_ANCHOR.get()));
                place(player, backup, new ItemStack(ModBlocks.BACKUP_CORE.get()));
                level.setBlock(plain, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
                var lua = new com.voidreclaimer.compat.cc.BlockLabelPeripheral();
                var station = new com.voidreclaimer.compat.cc.StationPeripheral();
                StationCoreBlockEntity coreEntity = (StationCoreBlockEntity) level.getBlockEntity(core);
                StationAnchorBlockEntity anchorEntity = (StationAnchorBlockEntity) level.getBlockEntity(anchor);
                BackupCoreBlockEntity backupEntity = (BackupCoreBlockEntity) level.getBlockEntity(backup);
                BlockEntity plainEntity = level.getBlockEntity(plain);
                String coreDefault = coreEntity.stationName();
                String anchorDefault = anchorEntity.stationName();
                String backupDefault = backupEntity.name();
                List<String> problems = new ArrayList<>();
                helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(coreEntity, "  Harbour\u0007  ", player), "the core's rename was refused");
                helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(anchorEntity, "Moor", player), "the anchor's rename was refused");
                // A computer may not rename a Backup Core: only its owner does, at its screen (n1205d-block-names-api-q5).
                helper.assertFalse(lua.setLabel(backupEntity, "Pirate") || !backupDefault.equals(backupEntity.name()),
                        "a computer renamed the Backup Core '" + backupEntity.name() + "'");
                helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(backupEntity, "Lifeboat", player), "the Backup Core's rename was refused");
                helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(plainEntity, "Ballast", player), "the plain block's rename was refused");
                if (!"Harbour".equals(lua.getLabel(coreEntity)) || !"Harbour".equals(station.getName(coreEntity)) || !"Harbour".equals(coreEntity.getDisplayName().getString())) {
                    problems.add("the core reads '" + lua.getLabel(coreEntity) + "' in getLabel, '" + station.getName(coreEntity) + "' in getName, '"
                            + coreEntity.getDisplayName().getString() + "' as its chest's title, not Harbour");
                }
                if (!"Moor".equals(lua.getLabel(anchorEntity)) || !"Moor".equals(anchorEntity.stationName())) {
                    problems.add("the anchor reads '" + lua.getLabel(anchorEntity) + "', not Moor");
                }
                if (!"Lifeboat".equals(com.voidreclaimer.control.BlockNames.name(backupEntity)) || !"Lifeboat".equals(listedAs(player, level, backup))) {
                    problems.add("the Backup Core reads '" + backupEntity.name() + "', listed as '" + listedAs(player, level, backup) + "', not Lifeboat");
                }
                ItemStack plainDrop = ownDrop(level, plain, ModBlocks.GRAVITY_GENERATOR.get());
                if (!"Ballast".equals(com.voidreclaimer.control.BlockNames.name(plainEntity)) || !"Ballast".equals(plainDrop.getHoverName().getString())) {
                    problems.add("the plain block reads '" + com.voidreclaimer.control.BlockNames.name(plainEntity) + "', its drop '" + plainDrop.getHoverName().getString() + "', not Ballast");
                }
                // An empty name clears each back to its default.
                station.setName(coreEntity, "");
                com.voidreclaimer.control.BlockNames.rename(anchorEntity, "", player);
                com.voidreclaimer.control.BlockNames.rename(backupEntity, "", player);
                com.voidreclaimer.control.BlockNames.rename(plainEntity, " ", player);
                if (!coreDefault.equals(lua.getLabel(coreEntity)) || !anchorDefault.equals(lua.getLabel(anchorEntity))) {
                    problems.add("cleared, the stations read '" + lua.getLabel(coreEntity) + "' and '" + lua.getLabel(anchorEntity) + "', not their defaults");
                }
                if (!backupDefault.equals(backupEntity.name()) || backupEntity.nameGiven() || !backupDefault.equals(listedAs(player, level, backup))) {
                    problems.add("cleared, the Backup Core reads '" + backupEntity.name() + "', listed as '" + listedAs(player, level, backup) + "', not " + backupDefault);
                }
                if (com.voidreclaimer.control.BlockNames.name(plainEntity) != null || ownDrop(level, plain, ModBlocks.GRAVITY_GENERATOR.get()).has(DataComponents.CUSTOM_NAME)) {
                    problems.add("cleared, the plain block still reads '" + com.voidreclaimer.control.BlockNames.name(plainEntity) + "'");
                }
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("setLabel threw " + e.getMessage());
            } finally {
                for (BlockPos at : List.of(core, anchor, backup, plain)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * An addon can refuse a rename ({@code BlockRenameEvent}, cancelled by {@code TestEventListeners} for a tagged player or a refused
     * name): through {@code BlockNames} and through the station's CC {@code setName}, the name stays. CC's {@code setLabel} refuses a name
     * over 32 characters with an error and leaves the name.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRenameCanBeRefused(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, REFUSE_SPOT, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, REFUSE_SPOT.getX() + 0.5, REFUSE_SPOT.getY(), REFUSE_SPOT.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BlockPos core = REFUSE_SPOT.offset(2, 0, 0);
            BlockPos plain = REFUSE_SPOT.offset(4, 0, 0);
            try {
                level.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
                place(player, core, named(ModBlocks.STATION_CORE.get().asItem(), "Harbour"));
                level.setBlock(plain, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
                StationCoreBlockEntity coreEntity = (StationCoreBlockEntity) level.getBlockEntity(core);
                BlockEntity plainEntity = level.getBlockEntity(plain);
                player.addTag(com.voidreclaimer.gametest.TestEventListeners.REFUSE_RENAME);
                boolean renamed = com.voidreclaimer.control.BlockNames.rename(plainEntity, "Ballast", player);
                helper.assertFalse(renamed || com.voidreclaimer.control.BlockNames.name(plainEntity) != null,
                        "a refused rename named the plain block '" + com.voidreclaimer.control.BlockNames.name(plainEntity) + "'");
                new com.voidreclaimer.compat.cc.StationPeripheral().setName(coreEntity, com.voidreclaimer.gametest.TestEventListeners.REFUSED_NAME);
                helper.assertTrue("Harbour".equals(coreEntity.stationName()), "a refused CC setName renamed the station '" + coreEntity.stationName() + "'");
                String tooLong = "A".repeat(com.voidreclaimer.control.BlockNames.MAX_LENGTH + 1);
                try {
                    new com.voidreclaimer.compat.cc.BlockLabelPeripheral().setLabel(coreEntity, tooLong);
                    helper.fail("setLabel took a name of " + tooLong.length() + " characters");
                } catch (dan200.computercraft.api.lua.LuaException expected) {
                    helper.assertTrue("Harbour".equals(coreEntity.stationName()), "a refused setLabel renamed the station '" + coreEntity.stationName() + "'");
                }
                helper.succeed();
            } finally {
                level.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(plain, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * Other mods' blocks take a rename too ({@code cp-other-mods-names}). A vanilla chest holding items and a lock (it consumes
     * {@code custom_name}) keeps its items, its lock and an unconsumed component, its menu title shows the name, and its drop is named (its
     * loot copies it). A vanilla bell and a Create depot (which do not) keep the name among their components through a
     * {@code saveWithFullMetadata}/{@code loadStatic} round trip, as a save, a chunk load or Sable's move copies them; a bell's drop is plain.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void otherModsBlocksKeepARename(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, OTHERS_SPOT, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos chestPos = OTHERS_SPOT.offset(2, 0, 0);
            BlockPos bellPos = OTHERS_SPOT.offset(4, 0, 0);
            BlockPos depotPos = OTHERS_SPOT.offset(6, 0, 0);
            try {
                for (BlockPos at : List.of(chestPos, bellPos, depotPos)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
                level.setBlock(bellPos, Blocks.BELL.defaultBlockState(), 3);
                level.setBlock(depotPos, com.simibubi.create.AllBlocks.DEPOT.get().defaultBlockState(), 3);
                var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chestPos);
                chest.applyComponents(net.minecraft.core.component.DataComponentMap.EMPTY, net.minecraft.core.component.DataComponentPatch.builder()
                        .set(DataComponents.LOCK, new net.minecraft.world.LockCode("key"))
                        .set(DataComponents.RARITY, net.minecraft.world.item.Rarity.EPIC).build());
                chest.setItem(0, new ItemStack(Items.DIAMOND, 5));
                chest.setItem(13, new ItemStack(Items.IRON_INGOT, 7));
                List<String> problems = new ArrayList<>();
                helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(chest, "Vault", null), "the chest's rename was refused");
                if (!"Vault".equals(chest.getDisplayName().getString())) {
                    problems.add("the chest's menu title is '" + chest.getDisplayName().getString() + "', not Vault");
                }
                if (chest.getItem(0).getCount() != 5 || !chest.getItem(0).is(Items.DIAMOND) || chest.getItem(13).getCount() != 7) {
                    problems.add("the chest's items are " + chest.getItem(0) + " and " + chest.getItem(13) + " after the rename");
                }
                var kept = chest.collectComponents();
                if (!new net.minecraft.world.LockCode("key").equals(kept.get(DataComponents.LOCK)) || kept.get(DataComponents.RARITY) != net.minecraft.world.item.Rarity.EPIC) {
                    problems.add("the chest's lock is " + kept.get(DataComponents.LOCK) + " and rarity " + kept.get(DataComponents.RARITY) + " after the rename");
                }
                ItemStack chestDrop = ownDrop(level, chestPos, Blocks.CHEST);
                if (!"Vault".equals(chestDrop.getHoverName().getString())) {
                    problems.add("the chest drops '" + chestDrop.getHoverName().getString() + "', not Vault");
                }
                for (BlockPos at : List.of(bellPos, depotPos)) {
                    BlockEntity entity = level.getBlockEntity(at);
                    helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(entity, "Chime", null), "the rename of " + entity + " was refused");
                    CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
                    BlockEntity copy = BlockEntity.loadStatic(at, entity.getBlockState(), saved, level.registryAccess());
                    String name = copy == null ? null : com.voidreclaimer.control.BlockNames.name(copy);
                    if (!"Chime".equals(com.voidreclaimer.control.BlockNames.name(entity)) || !"Chime".equals(name)) {
                        problems.add(level.getBlockState(at).getBlock() + " reads '" + com.voidreclaimer.control.BlockNames.name(entity) + "', its copy '" + name + "', not Chime");
                    }
                }
                if (ownDrop(level, bellPos, Blocks.BELL).has(DataComponents.CUSTOM_NAME)) {
                    problems.add("the bell's drop is named, though its loot does not copy custom_name");
                }
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
            } finally {
                for (BlockPos at : List.of(chestPos, bellPos, depotPos)) {
                    if (level.getBlockEntity(at) instanceof net.minecraft.world.Clearable clearable) {
                        clearable.clearContent();
                    }
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
            }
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
