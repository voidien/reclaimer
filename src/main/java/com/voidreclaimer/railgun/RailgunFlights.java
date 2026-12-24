package com.voidreclaimer.railgun;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.RailgunArrivedEvent;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/** Flies a level's crates and ends them: caught by the Catcher they were aimed at, or down beside it as a {@link CargoCrate}. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RailgunFlights {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int HOLD_EVERY_TICKS = 20;
    private static final int TICKS_PER_SECOND = 20;
    /** How a knocked crate goes on, in blocks a tick: slowly enough to catch up with. */
    private static final double DRIFT_ONWARD = 0.05;
    private static final double DRIFT_ASIDE = 0.02;
    /** Long enough for the rolling save to have written a Catcher's chunk: it skips one saved in the last ten seconds. */
    private static final int SETTLE_TICKS = 400;
    private static final int REFUSED_LOG_TICKS = 1_200;
    /** Ends by itself, so a flight that goes leaves nothing loaded. */
    private static final TicketType<ChunkPos> ARRIVING = TicketType.create("void_reclaimer_railgun", Comparator.comparingLong(ChunkPos::toLong), 2 * HOLD_EVERY_TICKS);
    private static final int HOLD_RADIUS = 2;
    /** How far a crate comes down above its Catcher, and the most it climbs to get clear of anything there. */
    private static final double ABOVE = 1.5;
    private static final int MOST_CLIMB = 32;

    private RailgunFlights() {}

    public static List<RailgunFlight> of(ServerLevel level) {
        return level.getData(ModAttachments.RAILGUN_FLIGHTS);
    }

    private static void store(ServerLevel level, List<RailgunFlight> flights) {
        level.setData(ModAttachments.RAILGUN_FLIGHTS, List.copyOf(flights));
    }

    /** Sends {@code stacks} off to arrive in {@code ticks}. The flight reaches the disk before anything else, for a gun's chunk can save long before an autosave. */
    public static void launch(ServerLevel level, List<CompoundTag> stacks, SensorLink link, @Nullable UUID owner, Vec3 from, int ticks) {
        launch(level, stacks, link, owner, from, ticks, null);
    }

    /**
     * The same through {@code relay}, if it isn't null: then {@code level} is the Catcher's, in the other world from the gun, and the flight
     * lives there from the start, so it reaches that level's disk before the gun's chunk can, and arrives, settles and comes back after a
     * restart there by the same rules as any other.
     */
    public static void launch(ServerLevel level, List<CompoundTag> stacks, SensorLink link, @Nullable UUID owner, Vec3 from, int ticks, @Nullable UUID relay) {
        List<RailgunFlight> flights = new ArrayList<>(of(level));
        long now = level.getGameTime();
        flights.add(new RailgunFlight(UUID.randomUUID(), stacks, link, Optional.ofNullable(owner), from, now, now + ticks, Optional.empty(), Optional.ofNullable(relay), 0L));
        store(level, flights);
        Links.saveLevelDataNow(level);
    }

    /** What an end held when it was taken away, sent as a flight that is due at once to where it stood, so a crash can't take the crate before it reaches the disk. */
    public static void spill(ServerLevel level, BlockPos block, Vec3 place, List<CompoundTag> stacks) {
        launch(level, stacks, new SensorLink(GlobalPos.of(level.dimension(), block), place), null, place, 0);
    }

    /** Where {@code flight} is in its life, for a debug readout: a crash window should be easy to see. */
    public static String stage(RailgunFlight flight, long now) {
        if (flight.done()) {
            long left = SETTLE_TICKS - (now - flight.doneAt());
            return left > 0L ? "arrived, safe to drop in " + left + " ticks" : "arrived, goes at the next save";
        }
        if (flight.knocked().isPresent()) {
            return "knocked off course at " + BlockPos.containing(flight.knocked().get()).toShortString() + ", waiting for its chunk";
        }
        return now < flight.landsAt() ? (flight.landsAt() - now) + " ticks left" : "here, waiting for its chunk or a Catcher";
    }

    /** Makes every flight in {@code level} arrive now. */
    public static void hurry(ServerLevel level) {
        long now = level.getGameTime();
        store(level, of(level).stream().map(flight -> flight.hurried(now)).toList());
    }

    /** Drops a flight, stacks and all. */
    public static void forget(ServerLevel level, UUID id) {
        store(level, of(level).stream().filter(flight -> !flight.id().equals(id)).toList());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.hasData(ModAttachments.RAILGUN_FLIGHTS) && !of(level).isEmpty()) {
                tick(level);
            }
        }
    }

    /**
     * A flight goes only when what it delivered is safe. A save puts the level's data down before its chunks, skips any chunk saved in the last
     * ten seconds and only queues the rest, and a crate is an entity, written only by a save or an unload. So a flight stays through
     * {@link #SETTLE_TICKS} of game time, in which the rolling save has written its Catcher, and the next save after that writes its crate. Paused time
     * doesn't count, and that is right: nothing is written while the game is paused either. NeoForge fires this event after the save has
     * written the level's data, so a drop here writes that data again at once.
     */
    @SubscribeEvent
    static void onLevelSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel level) {
            dropSettled(level);
        }
    }

    /** Drops the flights that are {@link #settled}. Only right after the level's entities were written and waited for: a crate is one. */
    public static void dropSettled(ServerLevel level) {
        if (level.hasData(ModAttachments.RAILGUN_FLIGHTS)) {
            long now = level.getGameTime();
            if (of(level).stream().anyMatch(flight -> settled(flight, now))) {
                store(level, of(level).stream().filter(flight -> !settled(flight, now)).toList());
                // The save that fires this has written the level's data already: written again now, so the disk drops the flight with
                // the list, before its crate can be emptied and saved without it coming back after a crash (relay-fail-saved-now).
                Links.saveLevelDataNow(level);
            }
        }
    }

    private static boolean settled(RailgunFlight flight, long now) {
        return flight.done() && now - flight.doneAt() >= SETTLE_TICKS;
    }

    private static void tick(ServerLevel level) {
        long now = level.getGameTime();
        List<RailgunFlight> before = of(level);
        List<RailgunFlight> after = new ArrayList<>(before.size());
        boolean changed = false;
        for (RailgunFlight flight : before) {
            RailgunFlight next = step(level, flight, now);
            changed |= next != flight;
            after.add(next);
        }
        if (changed) {
            // A listener on an arrival can fire another: that one isn't among those this tick read.
            of(level).stream().filter(flight -> !before.contains(flight)).forEach(after::add);
            store(level, after);
        }
    }

    private static RailgunFlight step(ServerLevel level, RailgunFlight flight, long now) {
        if (flight.done()) {
            return flight;
        }
        if (flight.relay().isPresent() && !relayWorks(level, flight.relay().get())) {
            return lost(level, flight) ? flight.finished(now) : flight;
        }
        if (flight.knocked().isEmpty() && now < flight.landsAt()) {
            // A relay's flight has no line in this world to be knocked off.
            return flight.relay().isEmpty() && now % TICKS_PER_SECOND == 0 && inAStorm(level) ? flight.knockedAt(flight.placeAt(now)) : flight;
        }
        BlockPos place = BlockPos.containing(flight.knocked().orElse(flight.link().place()));
        ChunkPos chunk = new ChunkPos(place);
        level.getChunkSource().addRegionTicket(ARRIVING, chunk, HOLD_RADIUS, chunk);
        // Its entities too: a crate of this id that is already on the disk has to be seen, or a second would be made.
        if (!level.isPositionEntityTicking(place) || !level.areEntitiesLoaded(chunk.toLong())) {
            return flight;
        }
        boolean ended = flight.knocked().isPresent() ? adrift(level, flight, flight.knocked().get()) : arrive(level, flight);
        return ended ? flight.finished(now) : flight;
    }

    private static boolean relayWorks(ServerLevel level, UUID relay) {
        return CargoRelays.find(level.getServer(), relay).map(CargoRelay::live).orElse(false);
    }

    /**
     * A crate whose relay failed (worn out or gone) before it arrived goes adrift in deep space by the link's end there: the railgun it left,
     * or the Catcher it was going to. It is made once, by the flight's own id, and the flight ends in its own list and settles as any
     * arrival does, so a crash before that list reaches the disk only finds the crate already there.
     */
    private static boolean lost(ServerLevel level, RailgunFlight flight) {
        ServerLevel space = CargoRelays.holder(level.getServer());
        if (space == null) {
            return false;
        }
        Vec3 end = flight.link().catcher().dimension().equals(space.dimension()) ? flight.link().place() : flight.from();
        BlockPos place = BlockPos.containing(end);
        ChunkPos chunk = new ChunkPos(place);
        space.getChunkSource().addRegionTicket(ARRIVING, chunk, HOLD_RADIUS, chunk);
        if (!space.isPositionEntityTicking(place) || !space.areEntitiesLoaded(chunk.toLong())) {
            return false;
        }
        Vec3 drift = RailgunMath.drift(flight.from(), flight.link().place(), DRIFT_ONWARD, DRIFT_ASIDE, (flight.id().getLeastSignificantBits() & 1L) == 0L);
        CargoCrate crate = CargoCrate.make(space, end.add(0.0, ABOVE, 0.0), drift, flight.stacks(), flight.id(), flight.owner().orElse(null));
        if (crate == null) {
            return false;
        }
        for (int climb = 0; climb < MOST_CLIMB && !space.noCollision(crate); climb++) {
            crate.setPos(crate.position().add(0.0, 1.0, 0.0));
        }
        flight.owner().map(level.getServer().getPlayerList()::getPlayer).ifPresent(owner -> owner.displayClientMessage(
                Component.translatable("message.void_reclaimer.railgun.relay_lost", (int) crate.getX(), (int) crate.getY(), (int) crate.getZ()).withStyle(ChatFormatting.YELLOW), false));
        // Told in the Catcher's world, where it was sent: a computer listening on that Catcher hears it wasn't caught. The place is deep space's.
        tellAddons(level, crate.position(), false, flight);
        return true;
    }

    /** Whether the weather knocks a crate this second. */
    private static boolean inAStorm(ServerLevel level) {
        return SpaceWeatherTicker.active(level).isPresent()
                && RailgunMath.knocked(level.getRandom().nextDouble(), Config.RAILGUN_HAZARD_CHANCE.get(), SpaceWeatherTicker.of(level).strength());
    }

    /** Knocks a crate off course where it is now, for a test or a tool: the rest happens as it does in a storm. A relay's flight can't be: it has no line in this world. */
    public static void knock(ServerLevel level, UUID id) {
        long now = level.getGameTime();
        store(level, of(level).stream().map(flight -> flight.id().equals(id) && flight.relay().isEmpty() ? flight.knockedAt(flight.placeAt(now)) : flight).toList());
    }

    /** Off course it goes on as a crate from where it was hit, along its way and a little aside, until someone comes for it. */
    private static boolean adrift(ServerLevel level, RailgunFlight flight, Vec3 at) {
        Vec3 drift = RailgunMath.drift(flight.from(), flight.link().place(), DRIFT_ONWARD, DRIFT_ASIDE, (flight.id().getLeastSignificantBits() & 1L) == 0L);
        CargoCrate crate = CargoCrate.make(level, at, drift, flight.stacks(), flight.id(), flight.owner().orElse(null));
        if (crate == null) {
            return false;
        }
        flight.owner().map(level.getServer().getPlayerList()::getPlayer).ifPresent(owner -> owner.displayClientMessage(
                Component.translatable("message.void_reclaimer.railgun.knocked", (int) crate.getX(), (int) crate.getY(), (int) crate.getZ()).withStyle(ChatFormatting.YELLOW), false));
        tellAddons(level, at, false, flight);
        return true;
    }

    /**
     * Delivers {@code flight}, and says whether it could. A crate of its id already in the level means it came down before and was read back
     * from the disk as on its way (a save in its settling time): it is delivered, and a Catcher able to take it now must not take it too.
     */
    private static boolean arrive(ServerLevel level, RailgunFlight flight) {
        if (level.getEntity(flight.id()) instanceof CargoCrate) {
            return true;
        }
        BlockPos block = flight.link().catcher().pos();
        RailgunCatcherBlockEntity catcher = level.isLoaded(block) && level.getBlockEntity(block) instanceof RailgunCatcherBlockEntity found ? found : null;
        List<ItemStack> stacks = readable(level, flight);
        boolean caught = catcher != null && stacks != null && catcher.take(flight.id(), stacks);
        Vec3 at = catcher == null ? flight.link().place() : Optional.ofNullable(Ships.worldCentre(level, block)).orElse(flight.link().place());
        if (caught) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6f, 1.4f);
        } else if (!crash(level, flight, at)) {
            return false;
        }
        tellAddons(level, at, caught, flight);
        return true;
    }

    private static void tellAddons(ServerLevel level, Vec3 at, boolean caught, RailgunFlight flight) {
        try {
            NeoForge.EVENT_BUS.post(new RailgunArrivedEvent(level, at, flight.link().catcher().pos(), caught, flight.owner().orElse(null), flight.relay().orElse(null)));
        } catch (RuntimeException e) {
            // A listener that throws must not stop the flight ending, or it delivers again at every start and takes the world with it.
            LOGGER.error("A listener failed on a crate arriving at {}", at, e);
        }
    }

    /** The stacks as items, or null if any can't be read: that crate stays whole, as tags, so what can't be read now isn't lost. */
    @Nullable
    private static List<ItemStack> readable(ServerLevel level, RailgunFlight flight) {
        List<ItemStack> stacks = new ArrayList<>(flight.stacks().size());
        for (CompoundTag tag : flight.stacks()) {
            // Read whole or not at all: a Catcher taking a known item stripped of a gone mod's component would lose that part for good.
            ItemStack stack = com.voidreclaimer.registry.SavedStacks.readWhole(level.registryAccess(), tag).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                return null;
            }
            stacks.add(stack);
        }
        return stacks;
    }

    /** Nothing caught it, so it comes down over the Catcher with everything in it. Nothing is lost: the cost is the trip to fetch it. If the level refuses the crate the flight stays, stacks and all. */
    private static boolean crash(ServerLevel level, RailgunFlight flight, Vec3 at) {
        CargoCrate crate = CargoCrate.make(level, at.add(0.0, ABOVE, 0.0), Vec3.ZERO, flight.stacks(), flight.id(), flight.owner().orElse(null));
        if (crate == null) {
            if (level.getGameTime() % REFUSED_LOG_TICKS == 0L) {
                LOGGER.warn("A listener refused the crate of flight {} at {}: it waits", flight.id(), at);
            }
            return false;
        }
        for (int climb = 0; climb < MOST_CLIMB && !level.noCollision(crate); climb++) {
            crate.setPos(crate.position().add(0.0, 1.0, 0.0));
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.0f, 0.5f);
        flight.owner().map(level.getServer().getPlayerList()::getPlayer).ifPresent(owner -> owner.displayClientMessage(
                Component.translatable("message.void_reclaimer.railgun.crashed", (int) crate.getX(), (int) crate.getY(), (int) crate.getZ()).withStyle(ChatFormatting.YELLOW), false));
        return true;
    }
}
