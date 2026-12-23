package com.voidreclaimer.body.lifter;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.LifterStats;
import com.voidreclaimer.api.event.LifterEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.WorldWrites;
import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lifts a block whole into a Lifter ({@link LifterStats}) and sets it down again.
 *
 * <p>The block is in the pack's {@link LifterLoad} or in the world, never in both. The world and the player are two files, so a move writes them
 * in this order, all in one tick, and before the second copy can exist on the disk the load says where the first one is ({@code at}):
 * <ol>
 * <li>lift: the world with the block, then the player with the load, then the world without the block;</li>
 * <li>set down: the player with the load, then the world with the block, then the player without the load.</li>
 * </ol>
 * After a crash between any two of them, {@link #settle} looks at that place: a block with the load's id stands there, so the world has it and the
 * load is dropped; or none does, and the pack has it. The whole table: {@code docs/design/body.md}, "The Lifter".
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Lifters {
    /** How far ahead a block goes with nothing aimed at, in blocks from the eyes: the first that is free. */
    private static final double[] AHEAD = {3.0, 2.0, 4.0};
    /** How far from a lost body a free cell is looked for, in blocks along each axis. */
    static final int DEATH_REACH = 6;
    private static final int LOOK_TICKS = 20;
    /** Players whose block stands in the world but not yet on the disk: their own file still says they carry it, and waits for it. */
    private static final PlayerCache<GlobalPos> OWED = PlayerCache.create("lifter writes owed");

    private Lifters() {}

    /** A body's Lifter: the first socket whose section is one. {@code pack} is the body's own stack: read only. */
    public record Fitted(String socket, ItemStack pack, LifterStats stats) {
        /** What it carries, or null. */
        @Nullable
        public LifterLoad load() {
            return Lifters.load(pack);
        }
    }

    /** The Lifter fitted on {@code body}, one that carries something before one that does not, or null. */
    @Nullable
    public static Fitted fitted(BodyData body) {
        Fitted found = null;
        for (Map.Entry<String, ItemStack> section : body.sections().entrySet()) {
            LifterStats stats = section.getValue().get(ModDataComponents.LIFTER.get());
            if (stats != null && (found == null || found.load() == null)) {
                found = new Fitted(section.getKey(), section.getValue(), stats);
            }
        }
        return found;
    }

    /** What {@code pack} carries, or null. */
    @Nullable
    public static LifterLoad load(ItemStack pack) {
        return pack.get(ModDataComponents.LIFTER_LOAD.get());
    }

    /** Whether {@code player}'s body carries a block. Either side. */
    public static boolean carrying(Player player) {
        Fitted pack = fitted(Bodies.data(player));
        return pack != null && pack.load() != null;
    }

    /** The share of its push {@code body} has left: 1 when it carries nothing. */
    public static float push(BodyData body) {
        Fitted pack = fitted(body);
        return pack == null || pack.load() == null ? 1f : pack.stats().carryingPush();
    }

    /** A pack that can be given a load or have it taken: on a body, or in a hand. */
    private interface Holder {
        ItemStack pack();

        void store(@Nullable LifterLoad load);

        static Holder worn(ServerPlayer player, String socket) {
            return new Holder() {
                @Override
                public ItemStack pack() {
                    return Bodies.data(player).section(socket);
                }

                @Override
                public void store(@Nullable LifterLoad load) {
                    BodyData body = Bodies.data(player);
                    ItemStack pack = body.section(socket);
                    pack.set(ModDataComponents.LIFTER_LOAD.get(), load);
                    Bodies.store(player, body.withSection(socket, pack));
                }
            };
        }

        static Holder item(ItemStack stack) {
            return new Holder() {
                @Override
                public ItemStack pack() {
                    return stack;
                }

                @Override
                public void store(@Nullable LifterLoad load) {
                    stack.set(ModDataComponents.LIFTER_LOAD.get(), load);
                }
            };
        }
    }

    // ---- the click ----------------------------------------------------------------------------------------

    /**
     * An empty hand's click with a Lifter on: a sneaking one lifts the block aimed at, any other sets down what is carried, against the face
     * aimed at or in the free air ahead. One that fits neither does nothing: it was sent before the client heard of the last.
     */
    public static void use(ServerPlayer player, boolean sneak, @Nullable BlockHitResult clientAim) {
        Fitted fitted = fitted(Bodies.data(player));
        if (fitted == null || player.isSpectator() || !player.isAlive() || !player.getMainHandItem().isEmpty() || sneak != (fitted.load() == null)) {
            return;
        }
        HitResult aim = clientAim != null && Modules.takesAim(player, clientAim) ? clientAim : player.pick(player.blockInteractionRange(), 1f, false);
        BlockHitResult face = aim instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
        LiftCheck check;
        if (sneak) {
            check = face == null ? LiftCheck.OK : lift(player, face.getBlockPos());
        } else {
            check = setDown(player, Holder.worn(player, fitted.socket()), face);
        }
        say(player, check);
    }

    /** A pack in the hand that still holds a block sets it down where it is used. */
    public static LiftCheck setDownFromHand(ServerPlayer player, ItemStack stack, BlockHitResult face) {
        LiftCheck check = setDown(player, Holder.item(stack), face);
        say(player, check);
        return check;
    }

    private static void say(ServerPlayer player, LiftCheck check) {
        if (check != LiftCheck.OK) {
            player.displayClientMessage(check.text().copy().withStyle(ChatFormatting.GRAY), true);
        }
    }

    /** Says why the body's tool does nothing, as it starts on a block. */
    @SubscribeEvent
    static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && player.getMainHandItem().isEmpty() && !Bodies.activeTool(player).isEmpty() && carrying(player)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.lifter.no_tools").withStyle(ChatFormatting.GRAY), true);
        }
    }

    // ---- lifting ------------------------------------------------------------------------------------------

    /** Lifts the block at {@code pos}, which {@code player} is known to reach, into the Lifter they wear. */
    public static LiftCheck lift(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        Fitted fitted = fitted(Bodies.data(player));
        if (fitted == null || fitted.load() != null) {
            return LiftCheck.CARRYING;
        }
        if (!Energy.canPowerSystems(player)) {
            return LiftCheck.NO_POWER;
        }
        // The half that stays is changed too.
        BlockPos half = LiftRules.otherHalf(level, pos, level.getBlockState(pos));
        if (!MayBuild.at(player, level, pos) || half != null && !MayBuild.at(player, level, half)) {
            return LiftCheck.NOT_ALLOWED;
        }
        LiftCheck check = LiftRules.lift(player, level, pos);
        if (check != LiftCheck.OK) {
            return check;
        }
        if (NeoForge.EVENT_BUS.post(new LifterEvent.Lift(player, fitted.pack(), level, pos, level.getBlockState(pos))).isCanceled()) {
            return LiftCheck.OK;
        }
        closeMenus(level, level.getBlockEntity(pos));
        // A listener or a closing screen may have changed it, or the body.
        fitted = fitted(Bodies.data(player));
        check = LiftRules.lift(player, level, pos);
        if (fitted == null || fitted.load() != null || check != LiftCheck.OK) {
            return check;
        }
        BlockEntity block = level.getBlockEntity(pos);
        UUID id = BlockIdentity.idOf(block).orElse(null);
        if (id == null) {
            return LiftCheck.NEVER_MOVED;
        }
        BlockState state = level.getBlockState(pos);
        half = LiftRules.otherHalf(level, pos, state);
        // The world with the block and its id, and the vessels, whose chests may have changed hands with this player since their last save.
        boolean apart = half != null && !Ships.inPlots(level, pos) && !new ChunkPos(half).equals(new ChunkPos(pos));
        // Both halves of a double chest: what was moved from one to the other just now would be in neither file, or in both.
        if (!WorldWrites.vessels(level) || !(apart ? WorldWrites.chunks(level, List.of(new ChunkPos(pos), new ChunkPos(half))) : WorldWrites.block(level, pos))) {
            return LiftCheck.NOT_SAVED;
        }
        Holder holder = Holder.worn(player, fitted.socket());
        LifterLoad load = LifterLoad.of(LiftRules.single(dry(state)), block.saveWithId(level.registryAccess()), id).withAt(GlobalPos.of(level.dimension(), pos));
        holder.store(load);
        Links.saveNow(player);
        SoundType sound = state.getSoundType(level, pos, player);
        BlockPos heard = inWorld(level, pos);
        try {
            take(level, pos);
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.error("Lifting {} at {} failed", state, pos, e);
        }
        closeStaleMenus(level);
        settle(player.server, holder);
        if (half != null) {
            level.updateNeighbourForOutputSignal(half, state.getBlock());
            if (apart) {
                // Written with the other, so that a crash leaves no half chest beside an empty cell. What it holds has not changed.
                WorldWrites.block(level, half);
            }
        }
        if (load(holder.pack()) == null) {
            // It still stands, and the player's file says it may be in the pack.
            Links.saveNow(player);
            return LiftCheck.NEVER_MOVED;
        }
        if (Ships.inPlots(level, pos)) {
            // A vessel may be far off or gone when this player next comes back, so nothing is left to look up there.
            Links.saveNow(player);
        }
        level.playSound(null, heard, sound.getHitSound(), SoundSource.PLAYERS, 0.8f, 0.7f);
        player.displayClientMessage(Component.translatable("message.void_reclaimer.lifter." + (half == null ? "lifted" : "lifted_half"), load.name()).withStyle(ChatFormatting.AQUA), true);
        NeoForge.EVENT_BUS.post(new LifterEvent.Lifted(player, holder.pack(), level, pos, state));
        return LiftCheck.OK;
    }

    /** Takes the block out of the world. Its block entity goes first: a block that finds none has nothing to drop, close or pay back. */
    private static void take(ServerLevel level, BlockPos pos) {
        level.removeBlockEntity(pos);
        level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
    }

    private static BlockState dry(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, false) : state;
    }

    /** Closes the screens open on {@code block}, so that what a player was moving in it is settled, and a barrel's lid shut, before it is read. */
    private static void closeMenus(ServerLevel level, @Nullable BlockEntity block) {
        for (ServerPlayer other : List.copyOf(level.players())) {
            if (other.containerMenu != other.inventoryMenu && other.containerMenu.slots.stream().anyMatch(slot -> slot.container == block
                    || slot.container instanceof CompoundContainer both && block instanceof Container one && both.contains(one))) {
                other.closeContainer();
            }
        }
    }

    /** Closes the screens whose block has just gone: a click in one would take a stack out of a block that is no longer there. */
    private static void closeStaleMenus(ServerLevel level) {
        for (ServerPlayer other : List.copyOf(level.players())) {
            if (other.containerMenu != other.inventoryMenu && !other.containerMenu.stillValid(other)) {
                other.closeContainer();
            }
        }
    }

    // ---- setting down -------------------------------------------------------------------------------------

    private static LiftCheck setDown(ServerPlayer player, Holder holder, @Nullable BlockHitResult face) {
        ServerLevel level = player.serverLevel();
        LifterLoad load = load(holder.pack());
        BlockState state = load == null ? null : load.state();
        if (state == null) {
            return LiftCheck.UNREADABLE;
        }
        BlockPos pos;
        if (face != null) {
            pos = level.getBlockState(face.getBlockPos()).canBeReplaced() ? face.getBlockPos() : face.getBlockPos().relative(face.getDirection());
            if (!LiftRules.fits(level, pos, state)) {
                return LiftCheck.NO_ROOM;
            }
            if (LiftRules.joins(level, pos, state)) {
                return LiftCheck.WOULD_JOIN;
            }
        } else {
            Vec3 eyes = player.getEyePosition();
            List<BlockPos> ahead = java.util.Arrays.stream(AHEAD).mapToObj(far -> BlockPos.containing(eyes.add(player.getLookAngle().scale(far)))).toList();
            pos = Aboard.shipOf(player) != null ? null : LiftRules.open(level, ahead, state);
            if (pos == null) {
                if (Aboard.shipOf(player) != null) {
                    return LiftCheck.NEAR_VESSEL;
                }
                List<BlockPos> free = ahead.stream().filter(cell -> LiftRules.fits(level, cell, state)).toList();
                return free.isEmpty() ? LiftCheck.NO_ROOM : free.stream().allMatch(cell -> LiftRules.joins(level, cell, state)) ? LiftCheck.WOULD_JOIN : LiftCheck.NEAR_VESSEL;
            }
        }
        return MayBuild.at(player, level, pos) ? move(player, holder, level, pos, state, false) : LiftCheck.NOT_ALLOWED;
    }

    /**
     * The body that carries a block is lost: the block is set down in the nearest free cell, aboard the vessel the body was on or in the
     * open. With none in reach it stays in the pack, inside the wreck. Called before the body is taken off the player.
     */
    public static void putDownAtDeath(ServerPlayer player) {
        Fitted fitted = fitted(Bodies.data(player));
        LifterLoad load = fitted == null ? null : fitted.load();
        BlockState state = load == null ? null : load.state();
        if (state == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = freeCell(level, player, state);
        LiftCheck check = pos == null ? LiftCheck.NO_ROOM : move(player, Holder.worn(player, fitted.socket()), level, pos, state, true);
        boolean down = check == LiftCheck.OK && !carrying(player);
        // Aboard a vessel its cell is in the plots, millions of blocks away: the player is told where that is in the world.
        BlockPos place = down ? inWorld(level, pos) : null;
        player.displayClientMessage(down
                ? Component.translatable("message.void_reclaimer.lifter.left_at", load.name(), place.getX(), place.getY(), place.getZ()).withStyle(ChatFormatting.GRAY)
                : Component.translatable("message.void_reclaimer.lifter.left_in_wreck", load.name()).withStyle(ChatFormatting.GOLD), false);
    }

    /** The free cell nearest to {@code player}: against the hull of the vessel they are on, or in the open away from any vessel. */
    @Nullable
    private static BlockPos freeCell(ServerLevel level, ServerPlayer player, BlockState state) {
        Vec3 middle = player.getBoundingBox().getCenter();
        SubLevel ship = Aboard.shipOf(player);
        if (ship == null) {
            ship = Ships.touching(level, player.getBoundingBox());
        }
        if (ship != null) {
            BlockPos local = BlockPos.containing(ship.logicalPose().transformPositionInverse(middle));
            for (BlockPos cell : LiftRules.around(local, DEATH_REACH)) {
                if (Ships.shipAt(level, cell) == ship && held(level, cell) && LiftRules.fits(level, cell, state) && !LiftRules.joins(level, cell, state)) {
                    return cell;
                }
            }
        }
        return LiftRules.open(level, LiftRules.around(BlockPos.containing(middle), DEATH_REACH), state);
    }

    /** Whether something solid stands beside {@code cell}, so that a block there is part of its vessel. */
    private static boolean held(ServerLevel level, BlockPos cell) {
        for (Direction side : Direction.values()) {
            BlockPos beside = cell.relative(side);
            if (level.getBlockState(beside).isFaceSturdy(level, beside, side.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    /** Moves the block from {@code holder} to the free cell {@code pos}, writing each side in turn. */
    private static LiftCheck move(ServerPlayer player, Holder holder, ServerLevel level, BlockPos pos, BlockState state, boolean atDeath) {
        if (!settle(player.server, holder)) {
            return LiftCheck.IN_DOUBT;
        }
        LifterLoad load = load(holder.pack());
        if (load == null) {
            return LiftCheck.OK;
        }
        CompoundTag saved = load.block().orElse(null);
        if (saved == null || load.id().isEmpty() || !LiftRules.comesBack(state, pos, saved, level.registryAccess())) {
            return LiftCheck.UNREADABLE;
        }
        if (NeoForge.EVENT_BUS.post(new LifterEvent.SetDown(player, holder.pack(), level, pos, state, atDeath)).isCanceled()) {
            return LiftCheck.OK;
        }
        if (load(holder.pack()) != load && !load.equals(load(holder.pack())) || !LiftRules.fits(level, pos, state) || LiftRules.joins(level, pos, state)) {
            return LiftCheck.NO_ROOM;
        }
        if (!WorldWrites.vessels(level)) {
            return LiftCheck.NOT_SAVED;
        }
        GlobalPos at = GlobalPos.of(level.dimension(), pos);
        holder.store(load.withAt(at));
        Links.saveNow(player);
        BlockState placed = state.hasProperty(BlockStateProperties.WATERLOGGED)
                ? state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER) : state;
        try {
            place(level, pos, placed, saved);
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.error("Setting down {} at {} failed", placed, pos, e);
        }
        if (!stands(level, pos, load)) {
            // It did not take its data: the cell is emptied again, and the pack still has it all.
            take(level, pos);
            holder.store(load);
            return LiftCheck.UNREADABLE;
        }
        holder.store(null);
        if (WorldWrites.block(level, pos)) {
            Links.saveNow(player);
        } else {
            OWED.put(player.getUUID(), at);
        }
        SoundType sound = placed.getSoundType(level, pos, player);
        level.playSound(null, inWorld(level, pos), sound.getPlaceSound(), SoundSource.PLAYERS, 0.8f, 0.8f);
        NeoForge.EVENT_BUS.post(new LifterEvent.Placed(player, holder.pack(), level, pos, placed));
        return LiftCheck.OK;
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state, CompoundTag saved) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        BlockEntity block = level.getBlockEntity(pos);
        if (block == null) {
            return;
        }
        block.loadWithComponents(saved, level.registryAccess());
        if (block instanceof KineticBlockEntity kinetic) {
            // The shaft it turned with is not here: it finds its own again on its next tick, as a newly placed one does.
            kinetic.clearKineticInformation();
            kinetic.updateSpeed = true;
        }
        block.setChanged();
        level.sendBlockUpdated(pos, Blocks.AIR.defaultBlockState(), level.getBlockState(pos), Block.UPDATE_ALL);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    /** Where a block {@code player} set down stands while it waits to reach the disk, or null. */
    @Nullable
    static GlobalPos owed(ServerPlayer player) {
        return OWED.get(player.getUUID());
    }

    /** Whether the very block of {@code load} stands at {@code pos}: one with its id. */
    static boolean stands(ServerLevel level, BlockPos pos, LifterLoad load) {
        BlockEntity block = level.getBlockEntity(pos);
        return block != null && load.id().filter(id -> BlockIdentity.holds(block, id)).isPresent();
    }

    private static BlockPos inWorld(ServerLevel level, BlockPos pos) {
        return BlockPos.containing(Ships.worldCentre(level, pos));
    }

    // ---- after a crash ------------------------------------------------------------------------------------

    /**
     * Settles a move that a crash, or a disk that did not answer, left in doubt: looks at the place the load names, and keeps it in the pack or
     * drops it. False while that can't be told: the vessel is not loaded, or the place without the block is not on the disk.
     */
    private static boolean settle(MinecraftServer server, Holder holder) {
        LifterLoad load = load(holder.pack());
        GlobalPos at = load == null ? null : load.at().orElse(null);
        if (at == null) {
            return true;
        }
        ServerLevel level = server.getLevel(at.dimension());
        // A dimension or a vessel that is gone took nothing along: the block would have gone with it, but the pack was written after it left.
        if (level != null && !Ships.removedPlot(level, at.pos())) {
            if (Ships.inPlots(level, at.pos()) && Ships.shipAt(level, at.pos()) == null) {
                return false;
            }
            if (stands(level, at.pos(), load)) {
                holder.store(null);
                return true;
            }
            if (!WorldWrites.block(level, at.pos())) {
                return false;
            }
        }
        holder.store(load.withAt(null));
        return true;
    }

    /**
     * Settles every pack {@code player} wears or holds. What it finds is written at once: until then the player's file still says the block may
     * be in the pack, and a chest broken since, then a crash, would bring it back there a second time.
     */
    private static void settleAll(ServerPlayer player) {
        boolean found = false;
        for (Map.Entry<String, ItemStack> section : List.copyOf(Bodies.data(player).sections().entrySet())) {
            found |= settles(player.server, Holder.worn(player, section.getKey()));
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            found |= settles(player.server, Holder.item(player.getInventory().getItem(slot)));
        }
        if (found) {
            Links.saveNow(player);
        }
    }

    /** Whether {@code holder} was in doubt and no longer is. */
    private static boolean settles(MinecraftServer server, Holder holder) {
        LifterLoad load = load(holder.pack());
        return load != null && load.at().isPresent() && settle(server, holder);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            settleAll(player);
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % LOOK_TICKS == 0) {
            settleAll(player);
            GlobalPos owed = OWED.get(player.getUUID());
            ServerLevel level = owed == null ? null : player.server.getLevel(owed.dimension());
            if (owed != null && (level == null || !level.isLoaded(owed.pos()) || WorldWrites.block(level, owed.pos()))) {
                // One no longer loaded was written as it unloaded.
                OWED.remove(player.getUUID());
                Links.saveNow(player);
            }
        }
    }
}
