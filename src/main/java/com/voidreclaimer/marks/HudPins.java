package com.voidreclaimer.marks;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockFinder;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.control.SetDowns;
import com.voidreclaimer.network.PinPlacesPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The server side of the "show on HUD" pins ({@link HudMarks}, the Control Panel plan's PR 48): pinning a block from a Control tab row
 * and unpinning it, and keeping each pin on its block as it moves.
 *
 * <p>A pin is set only through {@link ControlReach#check} (control/CLAUDE.md: every write from afar), so a client can pin no place its
 * player was not shown; the block is given a stable id there ({@link BlockIdentity#idOf}) so the pin follows it into a ship and back. A
 * 17th is refused, saying at most {@link HudMarks#MOST_PINS} show (the owner's answer {@code n1203g-cp2-pin-17}). Unpinning touches only
 * the player's own list and passes no gate: it reads the block's id where its chunk is loaded now, to name the same block as the pin did.
 *
 * <p>About once a second ({@link #EVERY}) each player's pins are resolved ({@link #resolve}): a pin with an id is found through
 * {@link BlockFinder} and its place, world point and block id rewritten; a pin is dropped only when its block is shown gone (see
 * {@link #resolved}). Each pin's world point then goes to the player through {@link PinPlaces} when one moved. Loads nothing. Server
 * thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HudPins {
    /** What a 17th pin is told: the cap is its argument. */
    public static final String FULL = "message.void_reclaimer.control.pins_full";
    /** Ticks between resolutions of a player's pins. */
    public static final int EVERY = 20;
    /**
     * How far, in blocks, a pin's world point moves before the saved pin takes it: half of {@link BlockFinder#REACH}, so the saved point
     * stays well within a search's reach of the block while a drifting ship's pin is not saved and re-sent every second.
     */
    public static final double SETTLE = BlockFinder.REACH / 2;

    private HudPins() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % EVERY == 0) {
            // A player with no pins is sent an empty list once, if they were sent points, and then nothing.
            PinPlaces.offer(player, player.getData(ModAttachments.HUD_MARKS).pins().isEmpty() ? List.of() : resolve(player));
        }
    }

    /**
     * Pins ({@code shown}) or unpins the block at {@code place}, which the player's row named as {@code block}; why not, or null when done.
     * Server thread only.
     */
    @Nullable
    public static Component toggle(ServerPlayer player, GlobalPos place, ResourceLocation block, boolean shown) {
        HudMarks marks = player.getData(ModAttachments.HUD_MARKS);
        if (!shown) {
            HudMarks next = marks.without(named(player, place));
            if (next != marks) {
                player.setData(ModAttachments.HUD_MARKS, next);
            }
            return null;
        }
        ControlReach.Reached reached = ControlReach.check(player, place, block);
        if (reached.refusal() != null) {
            return reached.refusal();
        }
        BlockEntity found = reached.block();
        Vec3 world = Ships.worldCentre(reached.level(), place.pos());
        HudMarks.Pin pin = new HudMarks.Pin(place, BlockIdentity.idOf(found),
                Optional.of(world == null ? Vec3.atCenterOf(place.pos()) : world), Optional.of(block));
        Optional<HudMarks> next = marks.with(pin);
        if (next.isEmpty()) {
            return Component.translatable(FULL, HudMarks.MOST_PINS);
        }
        if (next.get() != marks) {
            player.setData(ModAttachments.HUD_MARKS, next.get());
        }
        return null;
    }

    /** The block at {@code place} as a pin names it: with the id it holds, where its chunk is loaded now and not a lingering plot. */
    private static HudMarks.Pin named(ServerPlayer player, GlobalPos place) {
        ServerLevel level = player.server.getLevel(place.dimension());
        if (level == null || Ships.lingering(level, place.pos())) {
            return HudMarks.Pin.at(place);
        }
        BlockEntity at = LoadedNow.blockEntity(level, place.pos());
        Optional<UUID> id = at == null ? Optional.empty() : BlockIdentity.existing(at);
        return new HudMarks.Pin(place, id, Optional.empty(), Optional.empty());
    }

    /**
     * Resolves each of the player's pins ({@link #resolved}), saving and sending the list only when one changed; gives back where each pin
     * is in the world now, for {@link PinPlaces}. A pin whose only change is its world point, moved less than {@link #SETTLE}, is not
     * saved again ({@link HudMarks.Pin#settled}: a drifting ship's pin would re-send the whole list every second); its fresh point goes in
     * the list given back. A pin not read now (its chunk or ship not loaded) gives the point last sent for it, and saves it if the saved one
     * is older, so a ship that unloads leaves its pins where the client last saw them.
     */
    public static List<PinPlacesPayload.Place> resolve(ServerPlayer player) {
        HudMarks marks = player.getData(ModAttachments.HUD_MARKS);
        List<HudMarks.Pin> next = new ArrayList<>(marks.pins().size());
        List<PinPlacesPayload.Place> places = new ArrayList<>(marks.pins().size());
        boolean changed = false;
        for (HudMarks.Pin pin : marks.pins()) {
            Optional<HudMarks.Pin> now = resolved(player, pin);
            if (now.isEmpty()) {
                changed = true;
                continue;
            }
            HudMarks.Pin kept;
            Optional<Vec3> fresh;
            if (now.get() == pin) {
                // Not read now: resolved gives back the very pin it was handed.
                Optional<Vec3> sent = PinPlaces.sentAt(player, pin.place());
                kept = sent.isPresent() && !sent.equals(pin.lastWorld()) ? pin.withLastWorld(sent.get()) : pin;
                fresh = kept.lastWorld();
            } else {
                kept = pin.settled(now.get(), SETTLE);
                fresh = now.get().lastWorld();
            }
            changed |= !kept.equals(pin);
            next.add(kept);
            if (next.size() <= HudMarks.MOST_PINS) {
                // Only the pins that show (the first MOST_PINS, as the hud_marks sync sends them): the payload holds no more, and a longer
                // list would fail to encode and drop the player's connection (review M2).
                fresh.ifPresent(world -> places.add(new PinPlacesPayload.Place(kept.place(), world)));
            }
        }
        if (changed) {
            player.setData(ModAttachments.HUD_MARKS, marks.withPins(next));
        }
        return places;
    }

    /**
     * The pin as its block is now, or empty when the block is shown gone. A pin in a dimension not loaded stays as it is. A pin whose
     * ship was set down since it was last read is first put where that left its block ({@link SetDowns#landed}), and stays there while that
     * chunk is not loaded. A pin with an id is looked for through {@link BlockFinder}, round the point last sent for it this session (else
     * its saved one) and, found, takes its place, world point and block id; not found, it is dropped when its place is in a removed ship's plot ({@link Ships#removedPlot}; an unloaded ship's plot keeps it), or when the chunk at its place and
     * the one at that point are both loaded now (the search ran over loaded ground and met no holder of its id). A pin with no id
     * is dropped when its ship was removed, or when its chunk is loaded now and holds no block entity there or another block; else it takes
     * an id, if the block can hold one, and its world point. Anything in a chunk not loaded now, an unloaded ship's included, stays as it
     * was, to be read again once it loads.
     */
    static Optional<HudMarks.Pin> resolved(ServerPlayer player, HudMarks.Pin pin) {
        return resolved(player, pin, true);
    }

    /**
     * {@link #resolved}, but a block found with no id is not given one ({@link BlockIdentity#existing}): for a reader that must mark
     * nothing ({@code debug pins}). It gives back the same pin and drop as {@link #resolved}, but for the id.
     */
    public static Optional<HudMarks.Pin> readNow(ServerPlayer player, HudMarks.Pin pin) {
        return resolved(player, pin, false);
    }

    private static Optional<HudMarks.Pin> resolved(ServerPlayer player, HudMarks.Pin saved, boolean giveId) {
        ServerLevel level = player.server.getLevel(saved.place().dimension());
        if (level == null) {
            return Optional.of(saved);
        }
        HudMarks.Pin pin = landed(level, saved);
        BlockPos pos = pin.place().pos();
        if (pin.id().isPresent()) {
            // From the freshest point: the one last sent this session, which the saved one trails by up to SETTLE (review M1).
            Vec3 from = PinPlaces.sentAt(player, pin.place()).or(pin::lastWorld).orElse(null);
            Optional<BlockFinder.Found> found = BlockFinder.find(level, pin.id().get(), pos, from);
            if (found.isPresent()) {
                BlockFinder.Found at = found.get();
                return Optional.of(new HudMarks.Pin(GlobalPos.of(level.dimension(), at.place()), pin.id(), Optional.of(at.world()),
                        Optional.of(kindOf(at.blockEntity()))));
            }
            if (Ships.removedPlot(level, pos)) {
                return Optional.empty();
            }
            boolean searched = LoadedNow.loaded(level, pos)
                    && (from == null || LoadedNow.loaded(level, BlockPos.containing(from)));
            return searched ? Optional.empty() : Optional.of(pin);
        }
        if (Ships.removedPlot(level, pos)) {
            return Optional.empty();
        }
        if (!LoadedNow.loaded(level, pos)) {
            return Optional.of(pin);
        }
        BlockEntity at = LoadedNow.blockEntity(level, pos);
        if (at == null || at.isRemoved() || pin.kind().isPresent() && !pin.kind().get().equals(kindOf(at))) {
            return Optional.empty();
        }
        Vec3 world = Ships.worldCentre(level, pos);
        return Optional.of(new HudMarks.Pin(pin.place(), giveId ? BlockIdentity.idOf(at) : BlockIdentity.existing(at), world == null ? pin.lastWorld() : Optional.of(world),
                Optional.of(kindOf(at))));
    }

    /** The pin at the place its block was set down at since it was last read, with that world point; the very pin given when it was not. */
    private static HudMarks.Pin landed(ServerLevel level, HudMarks.Pin pin) {
        BlockPos now = pin.id().map(id -> SetDowns.landed(level, id, pin.place().pos())).orElse(null);
        return now == null ? pin : new HudMarks.Pin(GlobalPos.of(level.dimension(), now), pin.id(),
                Optional.ofNullable(Ships.worldCentre(level, now)).or(pin::lastWorld), pin.kind());
    }

    private static ResourceLocation kindOf(BlockEntity blockEntity) {
        return BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock());
    }
}
