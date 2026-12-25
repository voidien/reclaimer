package com.voidreclaimer.nanite;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicInstances;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.BlueprintPrintEvent;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.ship.Ships;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Nanite Swarm printing a deployed schematic, a blueprint or any other Create schematic (the owner's answers of 2026-11-15): with one
 * deployed in the pack and in reach, using the Swarm fills its next cells by itself, from the bottom up, from what the body carries, as it
 * fills a Monolith's ghost ({@link GhostPrint}). Each cell takes what Create's Schematicannon would take for it
 * ({@code ItemRequirement.of}), from the offhand and then the pack, and is placed as the Schematicannon places it
 * ({@code BlockHelper.placeSchematicBlock}). It fills only cells that are free (air, or what a block replaces): a wrong block stays.
 */
public final class SchematicPrint {
    private SchematicPrint() {}

    /** Whether {@code stack} is a Create schematic deployed somewhere: it names a file and an anchor and says it is deployed. */
    public static boolean isDeployed(ItemStack stack) {
        return stack.has(AllDataComponents.SCHEMATIC_FILE) && stack.has(AllDataComponents.SCHEMATIC_ANCHOR)
                && Boolean.TRUE.equals(stack.get(AllDataComponents.SCHEMATIC_DEPLOYED));
    }

    /** The deployed schematics {@code player} carries: the offhand's first, then the pack's in slot order. */
    public static List<ItemStack> deployed(Player player) {
        List<ItemStack> out = new ArrayList<>();
        if (isDeployed(player.getOffhandItem())) {
            out.add(player.getOffhandItem());
        }
        for (ItemStack stack : player.getInventory().items) {
            if (isDeployed(stack)) {
                out.add(stack);
            }
        }
        return out;
    }

    /**
     * The box a deployed schematic fills in the world, from its components alone (its anchor, size, turn and mirror), as Create places it
     * (about the anchor, with no pivot): the client knows it without the file. Null without an anchor or a size.
     */
    @Nullable
    public static BoundingBox box(ItemStack stack) {
        BlockPos anchor = stack.get(AllDataComponents.SCHEMATIC_ANCHOR);
        Vec3i size = stack.get(AllDataComponents.SCHEMATIC_BOUNDS);
        if (anchor == null || size == null || size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return null;
        }
        Rotation rotation = stack.getOrDefault(AllDataComponents.SCHEMATIC_ROTATION, Rotation.NONE);
        Mirror mirror = stack.getOrDefault(AllDataComponents.SCHEMATIC_MIRROR, Mirror.NONE);
        BlockPos from = StructureTemplate.transform(BlockPos.ZERO, mirror, rotation, BlockPos.ZERO);
        BlockPos to = StructureTemplate.transform(new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1), mirror, rotation, BlockPos.ZERO);
        return BoundingBox.fromCorners(from, to).moved(anchor.getX(), anchor.getY(), anchor.getZ());
    }

    /** A schematic file as it stood when Create could not read it. */
    private record Unread(FileTime modified, long size) {}

    /** The files Create could not read, by path: not asked for again until they change. Only ever files that failed, so it stays small. */
    private static final Map<Path, Unread> UNREAD = new ConcurrentHashMap<>();

    /**
     * The plan of a deployed schematic, read by Create ({@code SchematicInstances.get}, which keeps it while the stack is unchanged), or null
     * when it can't be read. Create logs a warning with a stack trace for each read that fails and keeps no failure, so a Blueprint Printer
     * holding a schematic whose file was gone logged one every interval: a file that is not there is not asked for, and one Create could not
     * read is not asked for again until it changes. Server only: Create's client reads another folder, and {@code get} writes a hash onto
     * the stack.
     */
    @Nullable
    public static SchematicLevel plan(ServerLevel level, ItemStack schematic) {
        net.minecraft.resources.ResourceLocation structure = com.voidreclaimer.blueprint.PackSchematics.structure(schematic);
        if (structure != null) {
            // A datapack's structure: no file to look for (mixin/PackSchematicMixin gives it to Create).
            return com.voidreclaimer.blueprint.PackSchematics.template(level.getServer(), structure).isEmpty() ? null : SchematicInstances.get(level, schematic);
        }
        Path path = uploaded(schematic);
        if (path == null) {
            return null;
        }
        Unread now;
        try {
            BasicFileAttributes file = Files.readAttributes(path, BasicFileAttributes.class);
            if (!file.isRegularFile()) {
                return null;
            }
            now = new Unread(file.lastModifiedTime(), file.size());
        } catch (IOException e) {
            return null; // not there: Create could not read it either
        }
        if (now.equals(UNREAD.get(path))) {
            return null;
        }
        SchematicLevel plan = SchematicInstances.get(level, schematic);
        if (plan == null) {
            UNREAD.put(path, now);
        } else {
            UNREAD.remove(path);
        }
        return plan;
    }

    /**
     * The file a deployed schematic names on the server, as Create finds it ({@code SchematicItem.loadSchematic}: the owner's folder under
     * its uploaded schematics), or null where Create would read nothing and say nothing: no owner or file, not a {@code .nbt}, or a path out
     * of that folder.
     */
    @Nullable
    private static Path uploaded(ItemStack schematic) {
        String owner = schematic.get(AllDataComponents.SCHEMATIC_OWNER);
        String file = schematic.get(AllDataComponents.SCHEMATIC_FILE);
        if (owner == null || file == null || !file.endsWith(".nbt")) {
            return null;
        }
        try {
            Path folder = CreatePaths.UPLOADED_SCHEMATICS_DIR;
            Path path = folder.resolve(Paths.get(owner, file)).normalize();
            return path.startsWith(folder) ? path : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /**
     * Whether a use of the Swarm goes to a deployed schematic: any one in the offhand or pack ({@link #deployed}), deployed in open space, its
     * box within reach of the eyes. The client asks, so a right-click on a block near one prints, as near a Monolith's ghost
     * ({@code ClientNaniteController}); the server then reads the plans itself and may find them done.
     */
    public static boolean inReach(Player player) {
        Vec3 eyes = player.getEyePosition();
        for (ItemStack schematic : deployed(player)) {
            BoundingBox box = box(schematic);
            if (box != null && !Ships.inPlots(player.level(), schematic.get(AllDataComponents.SCHEMATIC_ANCHOR)) && near(box, eyes)) {
                return true;
            }
        }
        return false;
    }

    /**
     * One use of the Swarm on a deployed schematic in reach, or {@link GhostPrint.Result#NO_GHOST} when none is or all of them are done. It
     * prints the first one carried (the offhand's, then the pack's) that is in reach, readable, in open space and not yet done: one out of
     * reach, its file gone or finished does not hide another beside the body.
     */
    public static GhostPrint.Result use(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eyes = player.getEyePosition();
        SchematicLevel plan = null;
        List<BlockPos> left = List.of();
        for (ItemStack schematic : deployed(player)) {
            BoundingBox box = box(schematic);
            if (box != null && !near(box, eyes)) {
                continue; // out of reach: its file is not read
            }
            SchematicLevel read = plan(level, schematic);
            // Printing onto a ship comes later (the owner's answers): a schematic deployed in a plot is not printed.
            if (read == null || Ships.inPlots(level, read.anchor) || !near(read, eyes)) {
                continue;
            }
            List<BlockPos> cells = left(level, read);
            if (!cells.isEmpty()) {
                plan = read;
                left = cells;
                break;
            }
        }
        if (plan == null) {
            return GhostPrint.Result.NO_GHOST;
        }
        if (!Energy.canPowerSystems(player)) {
            GhostPrint.reply(player, "message.void_reclaimer.nanite.no_power");
            return GhostPrint.Result.NOTHING;
        }
        List<AABB> body = GhostPrint.bodyFor(player, plan.anchor);
        int placed = 0;
        ItemRequirement wanting = null;
        for (BlockPos at : left) {
            if (placed >= Config.PRINT_CELLS.get()) {
                break;
            }
            if (!level.hasChunkAt(at) || !GhostPrint.inReach(eyes, at) || GhostPrint.overBody(at, body)) {
                continue;
            }
            BlockState want = com.voidreclaimer.blockwear.BlockWear.whole(plan.getBlockState(at)); // a print is new
            ItemRequirement needs = ItemRequirement.of(want, plan.getBlockEntity(at));
            if (needs.isInvalid()) {
                continue; // Create can't print it either: a block with no item
            }
            List<Paid> paid = pay(player, needs, true);
            if (paid == null) {
                wanting = wanting == null ? needs : wanting; // the first cell the body can't pay for, lowest first
                continue;
            }
            if (!level.isUnobstructed(want, at, CollisionContext.empty())) {
                continue;
            }
            if (NeoForge.EVENT_BUS.post(new BlueprintPrintEvent(level, at, want, null, player)).isCanceled()) {
                continue;
            }
            BlockState was = level.getBlockState(at);
            BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, at);
            ItemStack used = paid.isEmpty() ? ItemStack.EMPTY : paid.get(0).stack().copyWithCount(1);
            BlockHelper.placeSchematicBlock(level, want, at, used, BlockHelper.prepareBlockEntityData(level, want, plan.getBlockEntity(at)));
            if (EventHooks.onBlockPlace(player, snapshot, Direction.UP)) {
                undo(level, at, snapshot);
                continue;
            }
            if (level.getBlockState(at) == was) {
                continue;
            }
            com.voidreclaimer.registry.SavedStacks.namePrinted(level, at, used);
            pay(player, needs, false);
            com.voidreclaimer.body.Modules.spend(player, Config.NANITE_ENERGY.get().floatValue());
            // The place event above has counted it for the milestones already (Replicator.onBlockPlaced).
            placed++;
        }
        if (placed > 0) {
            level.playSound(null, player.blockPosition(), ModSounds.NANITE_BUILD.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
        }
        if (placed == 0) {
            if (wanting != null) {
                GhostPrint.reply(player, "message.void_reclaimer.nanite.print_wants", missing(player, wanting));
            } else {
                left.stream().filter(at -> GhostPrint.inReach(eyes, at)).findFirst().ifPresentOrElse(
                        at -> GhostPrint.reply(player, "message.void_reclaimer.nanite.print_blocked", at.getX(), at.getY(), at.getZ()),
                        () -> GhostPrint.reply(player, "message.void_reclaimer.nanite.print_far"));
            }
        }
        return placed > 0 ? GhostPrint.Result.PRINTED : GhostPrint.Result.NOTHING;
    }

    /** Whether any of the schematic's box is within the Swarm's reach of {@code eyes}. */
    static boolean near(SchematicLevel plan, Vec3 eyes) {
        return near(plan.getBounds().moved(plan.anchor.getX(), plan.anchor.getY(), plan.anchor.getZ()), eyes);
    }

    /** Whether any of {@code box}, in the world, is within the Swarm's reach of {@code eyes}. */
    private static boolean near(BoundingBox box, Vec3 eyes) {
        double reach = Config.PRINT_REACH.get();
        double dx = Math.max(0, Math.max(box.minX() - eyes.x, eyes.x - box.maxX() - 1));
        double dy = Math.max(0, Math.max(box.minY() - eyes.y, eyes.y - box.maxY() - 1));
        double dz = Math.max(0, Math.max(box.minZ() - eyes.z, eyes.z - box.maxZ() - 1));
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    /**
     * The schematic's cells still to fill, in the world: not air in the plan, free in the world; lowest first, then nearest the anchor. A block that has
     * no item and that Create can't print either (a piston's head, whose piston puts it out) is no cell to wait for.
     */
    public static List<BlockPos> left(ServerLevel level, SchematicLevel plan) {
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> entry : plan.getBlockMap().entrySet()) {
            if (entry.getValue().isAir()) {
                continue;
            }
            BlockPos at = entry.getKey().offset(plan.anchor);
            if (!level.hasChunkAt(at)) {
                continue; // reading it would load its chunk, and a cell there is out of reach anyway
            }
            BlockState now = level.getBlockState(at);
            if (now != entry.getValue() && now.canBeReplaced() && !neverPrinted(plan, entry.getKey(), entry.getValue())) {
                out.add(at.immutable());
            }
        }
        out.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(at -> at.distSqr(plan.anchor)));
        return out;
    }

    /** Whether {@code state}, at {@code pos} of the plan from its anchor, has no item and nothing prints it. */
    private static boolean neverPrinted(SchematicLevel plan, BlockPos pos, BlockState state) {
        return state.getBlock().asItem() == Items.AIR && ItemRequirement.of(state, plan.getBlockEntity(pos.offset(plan.anchor))).isInvalid();
    }

    /** The schematic's cells, not air in the plan, in chunks that are not loaded: {@link #left} can't read them, so they may still be empty. */
    public static int unloaded(ServerLevel level, SchematicLevel plan) {
        int out = 0;
        for (Map.Entry<BlockPos, BlockState> entry : plan.getBlockMap().entrySet()) {
            if (!entry.getValue().isAir() && !level.hasChunkAt(entry.getKey().offset(plan.anchor))) {
                out++;
            }
        }
        return out;
    }

    /** One item a print takes, as found in the offhand or pack (a creative body's is a copy). */
    public record Paid(ItemStack stack) {}

    /** Takes back a block just placed that another mod refused, both halves of one that has two, emptied first: it was paid for nowhere yet, so it leaves nothing on the ground. */
    public static void undo(ServerLevel level, BlockPos pos, BlockSnapshot snapshot) {
        Clearable.tryClear(level.getBlockEntity(pos));
        BlockState placed = level.getBlockState(pos);
        BlockPos second = Ghosts.secondHalf(pos, placed);
        if (second != null && level.getBlockState(second).is(placed.getBlock())) {
            // Left to find its first half gone, a bed's head would drop the bed.
            level.setBlock(second, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
        snapshot.restore();
    }

    /**
     * Pays {@code needs} from the offhand, then the pack: consumed items are taken, a tool loses durability. With {@code dryRun}, only
     * whether it could, and with what. Null when it can't. A creative body pays nothing. The Swarm's refill of a ghost pays so too
     * ({@code blockwear/SwarmRefill}).
     */
    @Nullable
    public static List<Paid> pay(ServerPlayer player, ItemRequirement needs, boolean dryRun) {
        List<Paid> out = new ArrayList<>();
        for (ItemRequirement.StackRequirement one : needs.getRequiredItems()) {
            ItemStack from = source(player, one);
            if (from == null) {
                if (player.getAbilities().instabuild) {
                    out.add(new Paid(one.stack));
                    continue;
                }
                return null;
            }
            out.add(new Paid(from));
            if (!dryRun && !player.getAbilities().instabuild) {
                if (one.usage == ItemRequirement.ItemUseType.DAMAGE) {
                    from.hurtAndBreak(1, player.serverLevel(), player, item -> {});
                } else {
                    from.shrink(one.stack.getCount());
                }
            }
        }
        return out;
    }

    /** The name of the first thing in {@code needs} that {@code player} does not carry enough of. */
    private static net.minecraft.network.chat.Component missing(ServerPlayer player, ItemRequirement needs) {
        return needs.getRequiredItems().stream().filter(one -> source(player, one) == null).findFirst()
                .map(one -> one.stack.getHoverName()).orElseGet(net.minecraft.network.chat.Component::empty);
    }

    @Nullable
    private static ItemStack source(ServerPlayer player, ItemRequirement.StackRequirement one) {
        int count = one.usage == ItemRequirement.ItemUseType.DAMAGE ? 1 : one.stack.getCount();
        // Create's match is by item alone; an item that carries anything a placed block would lose is never paid as a plain one (L134).
        if (SavedStacks.pays(one, player.getOffhandItem()) && player.getOffhandItem().getCount() >= count) {
            return player.getOffhandItem();
        }
        for (ItemStack stack : player.getInventory().items) {
            if (SavedStacks.pays(one, stack) && stack.getCount() >= count) {
                return stack;
            }
        }
        return null;
    }
}
