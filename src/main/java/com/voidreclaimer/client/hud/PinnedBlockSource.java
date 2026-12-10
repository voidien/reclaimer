package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The blocks the player chose to show on the HUD from the Control tab (the Control Panel plan's PR 52, layer {@code pinned_blocks}): a
 * {@link MarkerShape#PIN} at each pin of the synced {@code hud_marks}, drawn by {@link MarkLayer}, the nearest {@value #LABELLED} with the
 * block's name and distance. A block in the world is marked at its centre; one aboard a ship this client sees follows the ship's
 * render pose every frame ({@link #at}), so it does not trail its block; one aboard a ship this client does not see stands at the point
 * the server last sent ({@link ClientPinPlaces}), else at the pin's saved last point (the owner's answer {@code cp-pin-far}). Never
 * blinded by storms and shown however far ({@code cp-pin-storm}). A pin in another dimension is not drawn. Drawn through
 * {@link GuiGraphics} only.
 */
public final class PinnedBlockSource implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("pinned_blocks");
    /** How many of the nearest pins carry a label. */
    static final int LABELLED = 3;
    static final int COLOUR = Kit.OK;
    private static final PinnedBlockSource SOURCE = new PinnedBlockSource();
    private static final MarkLayer LAYER = new MarkLayer(SOURCE);

    /** The pins aboard a ship this tick, by their mark, so a frame can move each with its ship. Render thread only. */
    private final Map<Mark, BlockPos> aboard = new IdentityHashMap<>();

    private PinnedBlockSource() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /** A pin and where it is drawn this tick, and whether that comes from a ship the client sees. */
    record Placed(HudMarks.Pin pin, Vec3 at, boolean aboard) {}

    /** What a pin's point was worked out from ({@link #where}), as {@code /vrclient pins} says it. */
    static final String SHIP = "ship", WORLD = "world", SENT = "sent", SAVED = "saved";

    /** Where a pin is drawn, and from what: {@link #SHIP}, {@link #WORLD}, {@link #SENT} or {@link #SAVED}. */
    record Where(Vec3 at, String from) {}

    /**
     * Where the pin of the block at {@code pos} is in the world: through {@code shipPose}, the pose of the ship the client sees it on,
     * when there is one; at the block's centre when the place is in the world, not a ship's plot; else at the point the server sent last
     * ({@code sent}); else at the pin's saved last point. Empty when none is known: a ship's place with no point yet.
     */
    static Optional<Where> where(BlockPos pos, @Nullable UnaryOperator<Vec3> shipPose, boolean inPlots, @Nullable Vec3 sent, Optional<Vec3> saved) {
        if (shipPose != null) {
            return Optional.of(new Where(shipPose.apply(Vec3.atCenterOf(pos)), SHIP));
        }
        if (!inPlots) {
            return Optional.of(new Where(Vec3.atCenterOf(pos), WORLD));
        }
        if (sent != null) {
            return Optional.of(new Where(sent, SENT));
        }
        return saved.map(at -> new Where(at, SAVED));
    }

    /** {@code placed} as marks, nearest {@code eyes} first, the nearest {@link #LABELLED} named by {@code name} with their distance. */
    static List<Mark> marksOf(List<Placed> placed, Vec3 eyes, Function<HudMarks.Pin, Component> name, ToIntFunction<Component> width) {
        return MarkLayer.nearestFirst(placed, eyes, LABELLED, Placed::at, MarkerShape.PIN, p -> COLOUR,
                (p, distance) -> Component.translatable("hud.void_reclaimer.pinned_block", name.apply(p.pin()), distance), width);
    }

    /** Each of the player's pins in {@code level} that has a point, with where it is now. Also {@code /vrclient pins}' reading. */
    static List<Placed> placed(ClientLevel level, Player player, float partial, @Nullable List<String> readout) {
        List<Placed> out = new ArrayList<>();
        for (HudMarks.Pin pin : player.getData(ModAttachments.HUD_MARKS).pins()) {
            GlobalPos place = pin.place();
            if (!place.dimension().equals(level.dimension())) {
                if (readout != null) {
                    readout.add(place.pos().toShortString() + " in " + place.dimension().location() + ": another dimension, not drawn");
                }
                continue;
            }
            Optional<Where> where = where(place.pos(), shipPose(level, place.pos(), partial), Ships.inPlots(level, place.pos()),
                    ClientPinPlaces.at(place), pin.lastWorld());
            if (readout != null) {
                readout.add(place.pos().toShortString() + " " + pin.kind().map(ResourceLocation::toString).orElse("?") + ": "
                        + where.map(w -> String.format("%.1f %.1f %.1f from %s", w.at().x, w.at().y, w.at().z, w.from()))
                        .orElse("no point known, not drawn"));
            }
            where.ifPresent(w -> out.add(new Placed(pin, w.at(), SHIP.equals(w.from()))));
        }
        return out;
    }

    /** The pose of the ship this client sees the block at {@code pos} on, as drawn {@code partial} into the tick, or null. */
    @Nullable
    private static UnaryOperator<Vec3> shipPose(ClientLevel level, BlockPos pos, float partial) {
        if (Ships.shipAt(level, pos) instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel ship) {
            var pose = ship.renderPose(partial);
            return pose::transformPosition;
        }
        return null;
    }

    /** The block's name as last seen, a gone mod's by its id; the block at the place now when the pin names none. */
    private static Component name(ClientLevel level, HudMarks.Pin pin) {
        return pin.kind().map(kind -> BuiltInRegistries.BLOCK.getOptional(kind).map(block -> block.getName())
                        .orElse(Component.literal(kind.toString())))
                .orElse(level.getBlockState(pin.place().pos()).getBlock().getName());
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        ClientLevel level = mc.level;
        List<Placed> placed = placed(level, player, 1.0f, null);
        List<Mark> marks = marksOf(placed, eyes, pin -> name(level, pin), font::width);
        aboard.clear();
        // nearestFirst keeps no link from a mark to its pin: match them by point, each pin once.
        List<Placed> left = new ArrayList<>(placed);
        for (Mark mark : marks) {
            for (int i = 0; i < left.size(); i++) {
                if (left.get(i).at().equals(mark.at())) {
                    if (left.get(i).aboard()) {
                        aboard.put(mark, left.get(i).pin().place().pos());
                    }
                    left.remove(i);
                    break;
                }
            }
        }
        return marks;
    }

    @Override
    public Vec3 at(Mark mark, DeltaTracker deltaTracker) {
        BlockPos pos = aboard.get(mark);
        ClientLevel level = Minecraft.getInstance().level;
        if (pos == null || level == null) {
            return mark.at();
        }
        UnaryOperator<Vec3> pose = shipPose(level, pos, deltaTracker.getGameTimeDeltaPartialTick(false));
        return pose == null ? mark.at() : pose.apply(Vec3.atCenterOf(pos));
    }

    /** {@code /vrclient pins}: each pin, where it is drawn and what from. */
    public static List<String> readout() {
        Minecraft mc = Minecraft.getInstance();
        List<String> lines = new ArrayList<>();
        if (mc.level == null || mc.player == null) {
            lines.add("No player in a world.");
            return lines;
        }
        List<String> rows = new ArrayList<>();
        List<Placed> placed = placed(mc.level, mc.player, 1.0f, rows);
        lines.add("HUD pins: " + rows.size() + ", " + placed.size() + " drawn here; the server sent points for " + ClientPinPlaces.size()
                + (HiddenLayers.hides(ID) ? " (pinned_blocks is hidden in hud.hiddenLayers)" : ""));
        lines.addAll(rows);
        return lines;
    }
}
