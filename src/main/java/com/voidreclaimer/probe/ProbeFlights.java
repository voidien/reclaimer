package com.voidreclaimer.probe;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ProbeLandedEvent;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.RemoteShellItem;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.ZeroGravity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/** Flies a level's probes and lands them. A probe holds the chunk it lands in, so nothing else has to be near. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ProbeFlights {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int TICKS_PER_SECOND = 20;
    private static final int REFUSED_LOG_TICKS = 1_200;
    private static final int HOLD_EVERY_TICKS = 20;
    /** Ends by itself, so a flight that is forgotten leaves nothing loaded. */
    private static final TicketType<ChunkPos> LANDING = TicketType.create("void_reclaimer_probe", Comparator.comparingLong(ChunkPos::toLong), 2 * HOLD_EVERY_TICKS);
    /** Entity-ticking in the middle, which a shell needs. */
    private static final int HOLD_RADIUS = 2;

    private ProbeFlights() {}

    public static List<ProbeFlight> of(ServerLevel level) {
        return level.getData(ModAttachments.PROBE_FLIGHTS);
    }

    private static void store(ServerLevel level, List<ProbeFlight> flights) {
        level.setData(ModAttachments.PROBE_FLIGHTS, List.copyOf(flights));
    }

    /** Sends {@code payload} off, to arrive in {@code ticks}. */
    public static void launch(ServerLevel level, ItemStack payload, BlockPos target, @Nullable UUID owner, int ticks) {
        List<ProbeFlight> flights = new ArrayList<>(of(level));
        flights.add(new ProbeFlight(UUID.randomUUID(), payload.copy(), target, Optional.ofNullable(owner), level.getGameTime() + ticks, Optional.empty(), 0L));
        store(level, flights);
        // On the disk before anything else: the launcher's chunk can save long before the next autosave, and a crash between the two would lose the shot.
        Links.saveLevelDataNow(level);
    }

    /** Drops every flight aimed at {@code target}, payload and all. */
    public static void forget(ServerLevel level, BlockPos target) {
        store(level, of(level).stream().filter(flight -> !flight.target().equals(target)).toList());
    }

    /** Makes all that is waiting in {@code level} due now. */
    public static void hurry(ServerLevel level) {
        long now = level.getGameTime();
        store(level, of(level).stream().map(flight -> flight.hurried(now)).toList());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.hasData(ModAttachments.PROBE_FLIGHTS) && !of(level).isEmpty()) {
                tick(level);
            }
        }
    }

    private static void tick(ServerLevel level) {
        long now = level.getGameTime();
        List<ProbeFlight> before = of(level);
        List<ProbeFlight> after = new ArrayList<>(before.size());
        boolean changed = false;
        boolean shellOut = false;
        for (ProbeFlight flight : before) {
            ProbeFlight next = step(level, flight, now);
            changed |= next != flight;
            shellOut |= next != null && next != flight && next.delivered() && !flight.delivered() && flight.payload().has(ModDataComponents.SHELL_BODY.get());
            if (next != null) {
                after.add(next);
            }
        }
        if (changed) {
            // A listener on a landing can fire another: that one isn't among those this tick read.
            of(level).stream().filter(flight -> !before.contains(flight)).forEach(after::add);
            store(level, after);
        }
        if (shellOut) {
            // Once the shell is out and in its outbox the flight must not land again: the shell could be anywhere by the next autosave.
            Links.saveLevelDataNow(level);
        }
    }

    /** One tick of {@code flight}: what it is now, or null when it is over. */
    @Nullable
    private static ProbeFlight step(ServerLevel level, ProbeFlight flight, long now) {
        if (flight.waitsUnread()) {
            // Before anything else, and holding no chunk: it can wait for its mod as long as it takes, and goes on when it reads again.
            if (now % REFUSED_LOG_TICKS == 0L) {
                LOGGER.warn("A probe aimed at {} carries something that can't be read (a missing mod?): it waits, kept as saved", flight.target());
            }
            return flight;
        }
        if (now < flight.landsAt()) {
            return flight;
        }
        BlockPos at = flight.spot().orElse(flight.target());
        if (flight.spot().isEmpty() || now % HOLD_EVERY_TICKS == 0) {
            ChunkPos chunk = new ChunkPos(at);
            level.getChunkSource().addRegionTicket(LANDING, chunk, HOLD_RADIUS, chunk);
        }
        if (flight.delivered()) {
            return now < flight.until() ? flight : null;
        }
        // Its entities too: a shell of this id that is already on the disk has to be seen, or a second would be made.
        if (!level.isPositionEntityTicking(at) || !level.areEntitiesLoaded(ChunkPos.asLong(at))) {
            return flight;
        }
        int unfolding = Config.PROBE_UNFOLD_SECONDS.get() * TICKS_PER_SECOND;
        if (flight.spot().isEmpty()) {
            BlockPos spot = landingSpot(level, flight.target());
            if (!level.getBlockState(spot).isAir()) {
                level.destroyBlock(spot, true);
            }
            level.setBlockAndUpdate(spot, ModBlocks.PROBE_CAPSULE.get().defaultBlockState());
            level.playSound(null, spot, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.8f, 0.6f);
            return flight.opening(spot, now + unfolding);
        }
        BlockPos spot = flight.spot().get();
        if (now < flight.until()) {
            open(level, spot, ProbeMath.capsuleStage(flight.until() - now, unfolding, ProbeCapsuleBlock.LAST_STAGE));
            return flight;
        }
        if (!deliver(level, flight, spot)) {
            if (now % REFUSED_LOG_TICKS == 0L) {
                LOGGER.warn("A listener refused what a probe carries at {}: it waits", spot);
            }
            return flight;
        }
        return flight.emptied(now + Config.PROBE_LOAD_SECONDS.get() * TICKS_PER_SECOND);
    }

    private static void open(ServerLevel level, BlockPos spot, int stage) {
        BlockState state = level.getBlockState(spot);
        if (state.is(ModBlocks.PROBE_CAPSULE.get()) && state.getValue(ProbeCapsuleBlock.STAGE) != stage) {
            level.setBlockAndUpdate(spot, state.setValue(ProbeCapsuleBlock.STAGE, stage));
            level.playSound(null, spot, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
    }

    /** The first free place at or above {@code target}, on the ground where things fall. */
    private static BlockPos landingSpot(ServerLevel level, BlockPos target) {
        int top = level.getMaxBuildHeight() - 2;
        int y = Mth.clamp(target.getY(), level.getMinBuildHeight() + 1, top);
        BlockPos.MutableBlockPos at = new BlockPos(target.getX(), y, target.getZ()).mutable();
        // Down a column is only the ground on a planet: deep space's heightmap is the top of whatever stands there, a field or none.
        if (!com.voidreclaimer.space.ModDimensions.isDeepSpace(level) && !ZeroGravity.isZeroG(level, at)) {
            at.setY(Mth.clamp(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), level.getMinBuildHeight() + 1, top));
        }
        for (int climb = at.getY(); climb <= top; climb++) {
            at.setY(climb);
            if (level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()) {
                return at.immutable();
            }
        }
        return new BlockPos(target.getX(), y, target.getZ());
    }

    /** Puts the payload out, whatever has become of the capsule in the meantime, and says whether it could: a listener can refuse an entity, and the flight still holds the only copy. */
    private static boolean deliver(ServerLevel level, ProbeFlight flight, BlockPos spot) {
        ItemStack payload = flight.payload();
        BlockState there = level.getBlockState(spot);
        boolean clear = there.is(ModBlocks.PROBE_CAPSULE.get()) || there.isAir();
        if (there.is(ModBlocks.PROBE_CAPSULE.get())) {
            level.removeBlock(spot, false);
        }
        BlockPos at = clear ? spot : landingSpot(level, spot);
        // A shell of a chassis with no basic body lands as its item, as anything else that can't be set down does.
        com.voidreclaimer.body.BodyData shellBody = payload.has(ModDataComponents.SHELL_BODY.get()) ? RemoteShellItem.bodyOf(payload, level.registryAccess()) : null;
        if (payload.is(ModTags.USED_UP_ON_LANDING)) {
            // Used up where it lands (a Survey Probe): nothing is put out, and what it does, its ProbeLandedEvent listeners do.
            LOGGER.debug("A probe's payload was used up at {}", at);
        } else if (shellBody != null) {
            BodyHost shell = BodyHost.shellAt(level, Vec3.atBottomCenterOf(at), shellBody, flight.owner().orElse(null), flight.id());
            if (!shell.isAddedToLevel()) {
                return false;
            }
            Links.landed(shell);
        } else if (payload.getItem() instanceof BlockItem block) {
            level.setBlockAndUpdate(at, block.getBlock().defaultBlockState());
            // It lands far from any power, so its capsule's battery is what gets it started.
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, null);
            if (energy != null) {
                energy.receiveEnergy(Integer.MAX_VALUE, false);
            }
        } else {
            if (!level.addFreshEntity(new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, payload.copy()))) {
                return false;
            }
        }
        level.playSound(null, at, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8f, 0.8f);
        try {
            NeoForge.EVENT_BUS.post(new ProbeLandedEvent(level, at, payload.copy(), flight.owner().orElse(null)));
        } catch (RuntimeException e) {
            // A listener that throws must not stop the flight moving on, or it lands again at every start and takes the world with it.
            LOGGER.error("A listener failed on a probe landing at {}", at, e);
        }
        flight.owner().map(level.getServer().getPlayerList()::getPlayer).ifPresent(owner -> tell(owner, at));
        return true;
    }

    private static void tell(ServerPlayer owner, BlockPos at) {
        owner.displayClientMessage(Component.translatable("message.void_reclaimer.probe.landed", at.getX(), at.getY(), at.getZ(), Config.PROBE_LOAD_SECONDS.get())
                .withStyle(ChatFormatting.AQUA), false);
    }
}
