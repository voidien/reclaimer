package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorJob;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * {@code debug screen [NAME] [pos]} (i072, the owner's choice of 2026-11-12): the working twin of the client's {@code /vrphoto screen}.
 * That one shows a picture of a screen on made-up numbers, and a click in it reaches no menu the server knows, so its buttons do
 * nothing. This one places the real block, in air only, fills it with made-up contents and opens its real menu, so every button, slot
 * and order works as the player's would. The block stays where it is put; breaking it clears the test, and so does {@code debug screen
 * clear} ({@link #clear}, n1113t-debug-screen), which takes the newest of them away without a spill. Only blocks whose menu reads
 * its own block entity are here: the Monolith's (a village round it) and the Shell Picker's (a seat with shells) need that scene built, and stay pictures.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DebugMenus {
    /** How far in front of the eyes the block goes when no place is given, in blocks. */
    public static final double REACH = 3.0;

    /** Fills the block entity just placed at {@code pos}, before its menu opens. */
    @FunctionalInterface
    public interface Fill {
        void fill(ServerLevel level, BlockPos pos, BlockEntity entity);
    }

    /** One screen: the name after {@code debug screen}, what it shows, the block it opens on and how that block is filled. */
    public record Entry(String name, String about, Supplier<? extends Block> block, Fill fill) {}

    /** In the order the list says them. */
    public static final List<Entry> ENTRIES = List.of(
            new Entry("fabricator", "a Fabricator with a full queue of jobs, five stacks in its output, an iron pickaxe laid out on its Grid and a full Forge Energy buffer: its jobs really run",
                    ModBlocks.FABRICATOR, DebugMenus::fabricator),
            new Entry("gravity_generator", "a Gravity Generator set to a box field at the largest size, push strength full, with no energy so its field never moves the tester (debug charge switches it on)",
                    ModBlocks.GRAVITY_GENERATOR, (level, pos, entity) -> gravityGenerator(entity, true)),
            new Entry("gravity_sphere", "a Gravity Generator pulling to itself, a sphere at its largest radius, with no energy (debug charge switches it on)",
                    ModBlocks.GRAVITY_GENERATOR, (level, pos, entity) -> gravityGenerator(entity, false)),
            new Entry("artificial_mass", "an Artificial Mass at 65% with no energy, so it pulls nothing (debug charge switches it on)", ModBlocks.ARTIFICIAL_MASS,
                    (level, pos, entity) -> ((ArtificialMassBlockEntity) entity).setMass(0.65)),
            new Entry("probe", "a Probe Launcher with a Relay, a casing, all twelve coils, a full buffer and its aim 3,000 blocks east and 2,000 south; it has no rotation, so its status says so until a shaft turns it",
                    ModBlocks.PROBE_LAUNCHER, DebugMenus::probe),
            new Entry("station_core", "a Station Core named as long as a name goes, with a dozen stacks in its chest and a gold ingot in a far slot, which a station this small keeps closed",
                    ModBlocks.STATION_CORE, DebugMenus::stationCore),
            new Entry("station_anchor", "a Station Anchor named as long as a name goes, with a full buffer, ten stacks in its chest and a gold ingot in a far slot, which a station this small keeps closed",
                    ModBlocks.STATION_ANCHOR, DebugMenus::stationAnchor));

    private DebugMenus() {}

    /** What {@code debug screen} put where: a block, in a level, at a place. */
    private record Placed(ResourceKey<Level> dimension, BlockPos pos, Block block) {}

    /** The most blocks remembered for one player: the oldest is forgotten past it. */
    private static final int REMEMBERED = 16;

    /** What each player has had {@code debug screen} place, newest last, for {@link #clear}. Nothing here is saved. */
    private static final Map<UUID, Deque<Placed>> PLACED = new HashMap<>();

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PLACED.clear();
    }

    private static void remember(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Deque<Placed> placed = PLACED.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
        placed.addLast(new Placed(level.dimension(), pos.immutable(), level.getBlockState(pos).getBlock()));
        while (placed.size() > REMEMBERED) {
            placed.removeFirst();
        }
    }

    /**
     * {@code debug screen clear} (n1113t-debug-screen): takes away the newest block {@code debug screen} placed for this player that
     * still stands, and nothing else: a place that was broken, or built over, is passed by, so a block the player made is never the one
     * that goes. Its block entity goes first, so that none of the made-up contents spills as items and no job's dust is refunded to
     * anyone, as a break would. 1 when a block was taken away; 0 when none was left, or when the newest stands in a chunk that is not
     * loaded (it is kept, and the message says where).
     */
    public static int clear(CommandSourceStack source, ServerPlayer player) {
        Deque<Placed> placed = PLACED.get(player.getUUID());
        int gone = 0;
        while (placed != null && !placed.isEmpty()) {
            Placed last = placed.peekLast();
            ServerLevel level = source.getServer().getLevel(last.dimension());
            if (level != null && !level.hasChunkAt(last.pos())) {
                source.sendFailure(Component.literal(String.format(Locale.ROOT, "The newest block is at %d %d %d, in a chunk that is not loaded: go there, or break it",
                        last.pos().getX(), last.pos().getY(), last.pos().getZ())));
                return 0;
            }
            placed.pollLast();
            if (level == null || !level.getBlockState(last.pos()).is(last.block())) {
                gone++;
                continue;
            }
            level.removeBlockEntity(last.pos());
            level.removeBlock(last.pos(), false);
            int more = placed.size();
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Took away the %s at %d %d %d (%d more remembered)",
                    last.block().getName().getString(), last.pos().getX(), last.pos().getY(), last.pos().getZ(), more)), false);
            return 1;
        }
        source.sendFailure(Component.literal(gone == 0 ? "Nothing to clear: no debug screen block is left for you"
                : String.format(Locale.ROOT, "Nothing to clear: the %d block(s) debug screen placed for you are gone already", gone)));
        return 0;
    }

    public static List<String> names() {
        return ENTRIES.stream().map(Entry::name).toList();
    }

    public static Optional<Entry> find(String name) {
        return ENTRIES.stream().filter(entry -> entry.name().equals(name)).findFirst();
    }

    /** The block {@link #REACH} blocks along the player's gaze from its eyes. */
    public static BlockPos defaultPos(ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        return BlockPos.containing(eyes.add(player.getLookAngle().scale(REACH)));
    }

    /**
     * Places the entry's block at {@code pos} and fills it. Empty when the place is taken (only air is built over) or out of the world;
     * otherwise the block entity, ready to open as a menu.
     */
    public static Optional<MenuProvider> place(ServerLevel level, BlockPos pos, Entry entry) {
        if (!level.isInWorldBounds(pos) || !level.getBlockState(pos).isAir()) {
            return Optional.empty();
        }
        if (!level.setBlock(pos, entry.block().get().defaultBlockState(), Block.UPDATE_ALL)) {
            return Optional.empty();
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof MenuProvider menu)) {
            level.removeBlock(pos, false);
            return Optional.empty();
        }
        entry.fill().fill(level, pos, entity);
        entity.setChanged();
        level.sendBlockUpdated(pos, entity.getBlockState(), entity.getBlockState(), Block.UPDATE_CLIENTS);
        return Optional.of(menu);
    }

    /**
     * {@code debug screen}: lists the names (and {@code clear}, which is no screen: the count it returns is of the screens);
     * {@code debug screen NAME [pos]}: places the block, opens its menu and says where it is.
     */
    public static int command(CommandSourceStack source, ServerPlayer player, String name, BlockPos at) {
        if (name == null) {
            for (Entry entry : ENTRIES) {
                source.sendSuccess(() -> Component.literal(entry.name() + ": " + entry.about()), false);
            }
            source.sendSuccess(() -> Component.literal("clear: takes away the newest block debug screen placed for you that still stands, with nothing spilled"), false);
            return ENTRIES.size();
        }
        Optional<Entry> found = find(name);
        if (found.isEmpty()) {
            source.sendFailure(Component.literal("No screen called " + name + ": " + String.join(", ", names())));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = at != null ? at : defaultPos(player);
        Optional<MenuProvider> placed = place(level, pos, found.get());
        if (placed.isEmpty()) {
            source.sendFailure(Component.literal(String.format(Locale.ROOT, "Nothing placed: %d %d %d is not free air (give a place with debug screen %s <pos>)",
                    pos.getX(), pos.getY(), pos.getZ(), name)));
            return 0;
        }
        remember(player, level, pos);
        player.openMenu(placed.get());
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Placed %s at %d %d %d with made-up contents and opened it; break the block, or run debug screen clear, to clear it",
                level.getBlockState(pos).getBlock().getName().getString(), pos.getX(), pos.getY(), pos.getZ())), false);
        return 1;
    }

    /** A queue as long as the config gives (never past the nine cells the screen draws), the front job 60% done, then output, Grid and energy. */
    private static void fabricator(ServerLevel level, BlockPos pos, BlockEntity entity) {
        FabricatorBlockEntity fabricator = (FabricatorBlockEntity) entity;
        ItemStack[] made = {new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.PISTON, 2), new ItemStack(Items.BREAD, 3), new ItemStack(Items.GLASS_PANE, 16),
                new ItemStack(Items.LEVER), new ItemStack(Items.CHEST, 4), new ItemStack(Items.TORCH, 64), new ItemStack(Items.REPEATER), new ItemStack(Items.RAIL, 16)};
        int count = Math.max(0, Math.min(Config.FABRICATOR_QUEUE.get(), made.length));
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ListTag jobs = new ListTag();
        for (int cell = 0; cell < count; cell++) {
            FabricatorJob job = new FabricatorJob(VoidReclaimer.id("debug_screen_" + cell), List.of(made[cell]), List.of(), Optional.empty(), DustCost.NONE,
                    cell == 0 ? 36 : 0, 60, List.of(), List.of());
            FabricatorJob.CODEC.encodeStart(ops, job).ifSuccess(jobs::add);
        }
        // The queue loads as a save would hand it over: a job has no way in from outside its package, and a save is the way every job arrives after a restart.
        CompoundTag saved = fabricator.saveCustomOnly(level.registryAccess());
        saved.put("jobs", jobs);
        fabricator.loadWithComponents(saved, level.registryAccess());
        ItemStack[] output = {new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.BREAD, 64), new ItemStack(Items.TORCH, 37), new ItemStack(Items.PISTON),
                new ItemStack(Items.GLASS_PANE, 16)};
        for (int slot = 0; slot < output.length && slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            fabricator.output().setStackInSlot(slot, output[slot].copy());
        }
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack stick = new ItemStack(Items.STICK);
        List<ItemStack> laid = new ArrayList<>(List.of(iron, iron, iron, ItemStack.EMPTY, stick, ItemStack.EMPTY, ItemStack.EMPTY, stick, ItemStack.EMPTY));
        for (int slot = 0; slot < laid.size(); slot++) {
            fabricator.setPattern(slot, laid.get(slot));
        }
        fabricator.energy().receiveEnergy(fabricator.energyCapacity(), false);
    }

    /** A launcher ready to be aimed and fired but for its shaft: payload, casing, every coil and a full buffer, with its aim in the middle of its reach. */
    private static void probe(ServerLevel level, BlockPos pos, BlockEntity entity) {
        ProbeLauncherBlockEntity launcher = (ProbeLauncherBlockEntity) entity;
        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.RELAY.get()));
        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
        for (int coil = 0; coil < ProbeLauncherBlockEntity.COIL_SLOTS; coil++) {
            launcher.coils().setStackInSlot(coil, new ItemStack(ModItems.LAUNCHER_COIL.get()));
        }
        launcher.energy().receiveEnergy(launcher.energyCapacity(), false);
        launcher.setTarget(pos.offset(3_000, 0, 2_000));
    }

    /** What a chest is stocked with: some stacks of different sizes, so the slot frames show with things in them. */
    private static ItemStack stocked(int slot) {
        ItemStack[] pool = {new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.COPPER_INGOT, 48), new ItemStack(Items.REDSTONE, 37),
                new ItemStack(ModItems.DATA_SHARD.get(), 12), new ItemStack(Items.OAK_LOG, 7), new ItemStack(Items.BREAD, 1)};
        return pool[slot % pool.length].copy();
    }

    /** A name as long as a station's goes, so the screens fit it to the room beside their buttons. */
    static final String LONG_NAME = "Hadar Deep Orbital Foundry Complex";

    /** The slot that holds gold, far past what a station of one block opens: the screen has to page to it. */
    public static final int FAR_SLOT = 100;

    private static void stationCore(ServerLevel level, BlockPos pos, BlockEntity entity) {
        StationCoreBlockEntity core = (StationCoreBlockEntity) entity;
        core.setStationName(LONG_NAME);
        for (int slot = 0; slot < 12; slot++) {
            core.setItem(slot, stocked(slot));
        }
        core.setItem(FAR_SLOT, new ItemStack(Items.GOLD_INGOT, 5));
    }

    private static void stationAnchor(ServerLevel level, BlockPos pos, BlockEntity entity) {
        StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) entity;
        anchor.setStationName(LONG_NAME);
        for (int slot = 0; slot < 10; slot++) {
            anchor.chest().setStackInSlot(slot, stocked(slot));
        }
        anchor.chest().setStackInSlot(FAR_SLOT, new ItemStack(Items.GOLD_INGOT, 5));
        anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
    }

    /** A box field at the largest size and full push, or a sphere pulling to itself, left with no energy. */
    private static void gravityGenerator(BlockEntity entity, boolean box) {
        GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) entity;
        generator.setMode(box ? GravityMode.PLANE : GravityMode.POINT);
        generator.setBoxShape(box);
        int largest = GravityGeneratorBlockEntity.maxRadius();
        generator.setBox(largest, largest, largest);
        generator.setRadius(largest);
        generator.setStrength(-1.0);
    }
}
