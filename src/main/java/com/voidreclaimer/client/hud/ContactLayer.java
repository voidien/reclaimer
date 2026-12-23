package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.flight.InteriorSpeedLimit;
import com.voidreclaimer.flight.ShipFrame;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The HUD Link Mk II's contacts (docs/design/ui.md, "HUD Link Mk II: navigation"): the nearest {@link #MOST} vessels and loose rocks this
 * client sees within {@link #RANGE} blocks, each with its distance and how fast it closes, coloured by the time to impact
 * ({@link Contact}). A rock counts from {@link #BIG_ROCK} blocks across, or when it is on the way to hit. Not the vessel the body is
 * aboard, nor one it is right beside. A mark moves with its vessel between ticks.
 */
public final class ContactLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("contacts");
    /** How far the Mk II alone sees contacts, in blocks (the owner's page, n1215b-contacts-range). */
    static final double RANGE = 256.0;
    /** The most contacts marked. */
    static final int MOST = 5;
    /** A loose rock this many blocks across is always a contact; a smaller one only on its way to hit. */
    static final double BIG_ROCK = 8.0;
    /** Nothing whose hull is nearer than this is marked: you are there. */
    static final double BESIDE = 4.0;

    private static final ContactLayer SOURCE = new ContactLayer();
    private static final MarkLayer LAYER = new MarkLayer(SOURCE);
    private static final PerTick<List<Seen>> SEEN = new PerTick<>();

    static {
        ClientResets.register("HUD contacts", () -> SOURCE.tracks.size(), () -> {
            SOURCE.tracks.clear();
            SOURCE.steps.clear();
        });
    }

    private final Map<UUID, Contact> tracks = new HashMap<>();
    /** How each mark moves against the eyes in a tick, so a frame between two ticks can place it between them. Render thread only. */
    private final Map<Mark, Vec3> steps = new IdentityHashMap<>();

    private ContactLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    /** A thing seen this tick: where its middle is, how far across it is, its step a tick against the eyes, how fast it closes and when it hits. */
    record Seen(Vec3 at, double across, boolean rock, Vec3 step, double closing, double seconds) {}

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return player == mc.player && HudGate.drawsAr() && !mc.getDebugOverlay().showDebugScreen();
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        steps.clear();
        List<Mark> marks = new ArrayList<>();
        for (Seen one : nearest(seen(mc, player, eyes), eyes, MOST)) {
            Component label = label(one, eyes);
            Mark mark = new Mark(one.at(), one.rock() ? MarkerShape.ROCK : MarkerShape.VESSEL, Contact.colour(one.seconds()), label, font.width(label));
            marks.add(mark);
            steps.put(mark, one.step());
        }
        return marks;
    }

    /** Every vessel and loose rock in range this tick, for the marks and the radar disc ({@link RadarDisc}): looked for once a tick, whichever draws. */
    static List<Seen> seen(Minecraft mc, Player player, Vec3 eyes) {
        return SEEN.get(player, () -> SOURCE.look(mc, player, eyes));
    }

    private List<Seen> look(Minecraft mc, Player player, Vec3 eyes) {
        SubLevelContainer vessels = SubLevelContainer.getContainer(mc.level);
        if (vessels == null) {
            tracks.clear();
            return List.of();
        }
        SubLevel aboard = ShipFrame.ship(player);
        List<Seen> seen = new ArrayList<>();
        Set<UUID> here = new HashSet<>();
        for (SubLevel vessel : vessels.getAllSubLevels()) {
            BoundingBox3dc box = vessel.boundingBox();
            Vec3 at = new Vec3((box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2);
            Vec3 offset = at.subtract(eyes);
            if (offset.length() > RANGE) {
                continue;
            }
            here.add(vessel.getUniqueId());
            Contact track = tracks.computeIfAbsent(vessel.getUniqueId(), id -> new Contact());
            track.see(offset);
            // The vessel that frames the body is a contact again once its hull is some way off.
            if (ShipFrame.distanceTo(vessel, eyes) < BESIDE || vessel == aboard && player.isPassenger()) {
                continue;
            }
            double across = Math.max(box.maxX() - box.minX(), Math.max(box.maxY() - box.minY(), box.maxZ() - box.minZ()));
            Vec3 velocity = track.velocity();
            seen.add(new Seen(at, across, InteriorSpeedLimit.isRock(vessel.getName()), velocity.scale(1 / 20.0),
                    Contact.closing(offset, velocity), Contact.seconds(offset, velocity, across / 2 + player.getBbWidth() / 2)));
        }
        tracks.keySet().retainAll(here);
        return seen;
    }

    /** The contacts to mark: small rocks that will not hit left out, those about to hit first, then the nearest, at most {@code most}. */
    static List<Seen> nearest(List<Seen> seen, Vec3 eyes, int most) {
        return seen.stream().filter(one -> !one.rock() || one.across() >= BIG_ROCK || one.seconds() < Contact.CAUTION_SECONDS)
                .sorted(Comparator.<Seen>comparingDouble(one -> one.seconds() < Contact.CAUTION_SECONDS ? one.seconds() : Double.MAX_VALUE)
                        .thenComparingDouble(one -> one.at().distanceToSqr(eyes)))
                .limit(most).toList();
    }

    /** "Vessel 120 b", with "closing 4.2" or "opening 4.2" while the distance changes. */
    static Component label(Seen one, Vec3 eyes) {
        Component what = one.rock() ? Component.translatable("hud.void_reclaimer.contact.rock") : Component.translatable("hud.void_reclaimer.contact.vessel");
        long distance = Math.round(one.at().distanceTo(eyes));
        if (Math.abs(one.closing()) < Contact.STILL) {
            return Component.translatable("hud.void_reclaimer.contact", what, distance);
        }
        String speed = String.format(Locale.ROOT, "%.1f", Math.abs(one.closing()));
        return one.closing() > 0 ? Component.translatable("hud.void_reclaimer.contact.closing", what, distance, speed)
                : Component.translatable("hud.void_reclaimer.contact.opening", what, distance, speed);
    }

    @Override
    public Vec3 at(Mark mark, DeltaTracker deltaTracker) {
        Vec3 step = steps.get(mark);
        // The world is drawn between the last tick and this one, and the mark is this tick's.
        return step == null ? mark.at() : mark.at().subtract(step.scale(1.0 - deltaTracker.getGameTimeDeltaPartialTick(true)));
    }
}
