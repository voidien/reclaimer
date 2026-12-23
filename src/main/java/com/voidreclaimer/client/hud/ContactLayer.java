package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.flight.InteriorSpeedLimit;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.link.BodyHost;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The HUD Link Mk II's contacts (docs/design/ui.md, "HUD Link Mk II: navigation"): the nearest {@link #MOST} vessels, loose rocks and
 * bodies this client sees within {@link #RANGE} blocks, each with its distance and how fast it closes, coloured by the time to impact
 * ({@link Contact}). A rock or a body counts from its {@link Kind}'s size, or when it is on the way to hit. Not the vessel the body is
 * aboard, nor anything it is right beside, nor a body inside a vessel's box: the vessel is the contact. Dust
 * shortens the range ({@link #sight}). A mark moves with its thing between ticks.
 */
public final class ContactLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("contacts");
    /** How far the Mk II alone sees contacts, in blocks (the owner's page, n1215b-contacts-range). */
    static final double RANGE = 256.0;
    /** How far a contact is seen through the thickest dust, in blocks. */
    static final double DUST_RANGE = 32.0;
    /** The most contacts marked. */
    static final int MOST = 5;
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

    /** What a contact is: its word, its shape, and from how many blocks across (a body: tall) it always counts; a smaller one only on its way to hit. */
    enum Kind {
        VESSEL("vessel", MarkerShape.VESSEL, 0.0),
        ROCK("rock", MarkerShape.ROCK, 8.0),
        /** Another player's body or one with nobody in it: from a Mech's 1.8 blocks up (the owner's "big bodies", n1215b-contacts-what). */
        BODY("body", MarkerShape.BODY, 1.7);

        final String word;
        final MarkerShape shape;
        final double big;

        Kind(String word, MarkerShape shape, double big) {
            this.word = word;
            this.shape = shape;
            this.big = big;
        }
    }

    /** A thing seen this tick: where its middle is, how far across it is, its step a tick against the eyes, how fast it closes and when it hits. */
    record Seen(Vec3 at, double across, Kind kind, Vec3 step, double closing, double seconds) {}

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
            Mark mark = new Mark(one.at(), one.kind().shape, Contact.colour(one.seconds()), label, font.width(label));
            marks.add(mark);
            steps.put(mark, one.step());
        }
        return marks;
    }

    /** Every vessel, loose rock and body in range this tick, for the marks and the radar disc ({@link RadarDisc}): looked for once a tick, whichever draws. */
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
        List<AABB> hulls = new ArrayList<>();
        for (SubLevel vessel : vessels.getAllSubLevels()) {
            BoundingBox3dc box = vessel.boundingBox();
            Vec3 at = new Vec3((box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2);
            Vec3 offset = at.subtract(eyes);
            if (offset.length() > RANGE) {
                continue;
            }
            here.add(vessel.getUniqueId());
            hulls.add(new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
            Contact track = tracks.computeIfAbsent(vessel.getUniqueId(), id -> new Contact());
            track.see(offset);
            // The vessel that frames the body is a contact again once its hull is some way off.
            if (ShipFrame.distanceTo(vessel, eyes) < BESIDE || vessel == aboard && player.isPassenger()) {
                continue;
            }
            double across = Math.max(box.maxX() - box.minX(), Math.max(box.maxY() - box.minY(), box.maxZ() - box.minZ()));
            Vec3 velocity = track.velocity();
            seen.add(new Seen(at, across, InteriorSpeedLimit.isRock(vessel.getName()) ? Kind.ROCK : Kind.VESSEL, velocity.scale(1 / 20.0),
                    Contact.closing(offset, velocity), Contact.seconds(offset, velocity, across / 2 + player.getBbWidth() / 2)));
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == player || !(entity instanceof Player || entity instanceof BodyHost) || entity.isSpectator() || entity.isInvisible()) {
                continue;
            }
            AABB box = entity.getBoundingBox();
            Vec3 at = box.getCenter();
            Vec3 offset = at.subtract(eyes);
            if (offset.length() > RANGE || insideOne(hulls, at)) {
                continue;
            }
            here.add(entity.getUUID());
            Contact track = tracks.computeIfAbsent(entity.getUUID(), id -> new Contact());
            track.see(offset);
            if (Math.sqrt(box.distanceToSqr(eyes)) < BESIDE) {
                continue;
            }
            double across = Math.max(entity.getBbWidth(), entity.getBbHeight());
            Vec3 velocity = track.velocity();
            seen.add(new Seen(at, across, Kind.BODY, velocity.scale(1 / 20.0), Contact.closing(offset, velocity),
                    Contact.seconds(offset, velocity, across / 2 + player.getBbWidth() / 2)));
        }
        tracks.keySet().retainAll(here);
        DustField dust = DustField.of(mc.level);
        if (dust != null && !seen.isEmpty()) {
            double around = dust.sample(eyes).density();
            seen.removeIf(one -> {
                double distance = one.at().distanceTo(eyes);
                return distance > DUST_RANGE && distance > sight(Math.max(around, dust.sample(one.at()).density()));
            });
        }
        return seen;
    }

    /**
     * How many blocks off a contact is still seen when the dust round the eyes or round the contact, whichever is thicker, has {@code density}
     * (0 to 1): the whole {@link #RANGE} in clear space, down to {@link #DUST_RANGE} (the owner's page, n1215b-contacts-dust).
     */
    static double sight(double density) {
        return Math.max(DUST_RANGE, RANGE * (1.0 - density));
    }

    /** Whether {@code at} is inside one of the vessels' boxes: what is aboard a vessel is no contact of its own. */
    static boolean insideOne(List<AABB> hulls, Vec3 at) {
        return hulls.stream().anyMatch(hull -> hull.contains(at));
    }

    /** The contacts to mark: small rocks and bodies that will not hit left out, those about to hit first, then the nearest, at most {@code most}. */
    static List<Seen> nearest(List<Seen> seen, Vec3 eyes, int most) {
        return seen.stream().filter(one -> one.across() >= one.kind().big || one.seconds() < Contact.CAUTION_SECONDS)
                .sorted(Comparator.<Seen>comparingDouble(one -> one.seconds() < Contact.CAUTION_SECONDS ? one.seconds() : Double.MAX_VALUE)
                        .thenComparingDouble(one -> one.at().distanceToSqr(eyes)))
                .limit(most).toList();
    }

    /** "Vessel 120 b", with "closing 4.2" or "opening 4.2" while the distance changes. */
    static Component label(Seen one, Vec3 eyes) {
        Component what = Component.translatable("hud.void_reclaimer.contact." + one.kind().word);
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
