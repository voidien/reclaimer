package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.flight.InteriorSpeedLimit;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.network.SensorContactsPayload;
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
import javax.annotation.Nullable;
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
 * bodies this client sees within {@link #RANGE} blocks, vessels and rocks farther with a powered Vessel Sensor aboard ({@link FarContacts}), each with its distance and how fast it closes, coloured by the time to impact
 * ({@link Contact}). A rock or a body counts from its {@link Kind}'s size, or when it is on the way to hit. Not the vessel the body is
 * aboard, nor anything it is right beside, nor a body inside a vessel's box: the vessel is the contact. Dust
 * shortens the range ({@link #sight}). The target ({@link ContactTarget}) is always among them, outlined. A mark moves with its thing between ticks.
 */
public final class ContactLayer implements MarkSource {
    public static final ResourceLocation ID = VoidReclaimer.id("contacts");
    /** How far the Mk II alone sees contacts, and how far it ever sees bodies, in blocks (the owner's page, n1215b-contacts-range). */
    static final double RANGE = 256.0;
    /** How far a contact is seen through the thickest dust, in blocks. */
    static final double DUST_RANGE = 32.0;
    /** The most contacts marked. */
    static final int MOST = 5;
    /** Nothing whose hull is nearer than this is marked: you are there. */
    static final double BESIDE = 4.0;
    /** The ring round the target's mark, here and on the radar disc: no contact is this colour. */
    static final int TARGET_OUTLINE = Kit.TEXT;

    private static final ContactLayer SOURCE = new ContactLayer();
    private static final MarkLayer LAYER = new MarkLayer(SOURCE);
    private static final PerTick<List<Seen>> SEEN = new PerTick<>();

    static {
        ClientResets.register("HUD contacts", () -> SOURCE.tracks.size(), () -> {
            SOURCE.tracks.clear();
            SOURCE.known = Set.of();
            SOURCE.steps.clear();
            SOURCE.eyes = new Contact();
        });
    }

    private final Map<UUID, Contact> tracks = new HashMap<>();
    /** What was in reach at the last look, shown or not. */
    private Set<UUID> known = Set.of();
    /** How the eyes themselves move in the world. */
    private Contact eyes = new Contact();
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

    /**
     * A thing seen this tick: the vessel's or entity's id, where its middle is, how far across it is, its step a tick against the eyes, how fast
     * it closes and when it hits, and whether it is put away, so that a Vessel Sensor only knows where it was last seen.
     */
    record Seen(UUID id, Vec3 at, double across, Kind kind, Vec3 step, double closing, double seconds, boolean lastSeen) {
        /** A thing that is there now. */
        Seen(UUID id, Vec3 at, double across, Kind kind, Vec3 step, double closing, double seconds) {
            this(id, at, across, kind, step, closing, seconds, false);
        }

        /** How it moves against the eyes, in blocks a second. */
        Vec3 against() {
            return step.scale(FlightStats.TICKS_PER_SECOND);
        }

        /** How it moves in the world, in blocks a second, over the same half second. */
        Vec3 velocity() {
            return against().add(SOURCE.eyes.velocity());
        }

        /** How far from its middle {@code player}'s eyes are when the two touch. */
        double room(Player player) {
            return across / 2 + player.getBbWidth() / 2;
        }
    }

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return player == mc.player && HudGate.drawsAr() && !mc.getDebugOverlay().showDebugScreen();
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        steps.clear();
        List<Mark> marks = new ArrayList<>();
        List<Seen> seen = seen(mc, player, eyes);
        Seen target = ContactTarget.in(seen);
        for (Seen one : ContactTarget.withTarget(nearest(seen, eyes, MOST), target)) {
            Mark mark = one == target ? targetMark(mc, player, one, eyes, font)
                    : mark(one, Contact.colour(one.seconds()), label(one, eyes), font, Mark.NO_OUTLINE);
            marks.add(mark);
            steps.put(mark, one.step());
        }
        return marks;
    }

    private static Mark mark(Seen one, int colour, Component label, Font font, int outline) {
        return new Mark(one.at(), one.kind().shape, colour, label, font.width(label), outline);
    }

    /** The target's mark: outlined, with when to burn to match its speed. */
    private static Mark targetMark(Minecraft mc, Player player, Seen one, Vec3 eyes, Font font) {
        TargetLeadLayer.Steering steering = TargetLeadLayer.steering(mc, player);
        double relative = one.against().length();
        double burnIn = Lead.burnIn(one.at().distanceTo(eyes) - one.room(player), one.closing(), relative, steering == null ? 0.0 : steering.push());
        Component cue = steering == null ? null : Lead.cue(relative, burnIn);
        Component label = cue == null ? label(one, eyes) : Component.translatable("hud.void_reclaimer.target.cue", label(one, eyes), cue);
        return mark(one, Lead.colour(one.seconds(), relative, burnIn), label, font, TARGET_OUTLINE);
    }

    /** Whether the thing {@code id} was among those looked at this tick, shown or not: near enough, and still there. */
    static boolean knows(UUID id) {
        return SOURCE.known.contains(id);
    }

    /** Every vessel, loose rock and body in range this tick, for the marks and the radar disc ({@link RadarDisc}): looked for once a tick, whichever draws. */
    static List<Seen> seen(Minecraft mc, Player player, Vec3 eyes) {
        return SEEN.get(player, () -> SOURCE.look(mc, player, eyes));
    }

    private List<Seen> look(Minecraft mc, Player player, Vec3 eyes) {
        this.eyes.see(eyes);
        SubLevelContainer vessels = SubLevelContainer.getContainer(mc.level);
        if (vessels == null) {
            tracks.clear();
            known = Set.of();
            return List.of();
        }
        SubLevel aboard = ShipFrame.ship(player);
        SensorContactsPayload sensor = FarContacts.fresh(mc.level);
        double reach = sensor == null ? RANGE : Math.max(RANGE, sensor.reach());
        List<Seen> seen = new ArrayList<>();
        Set<UUID> here = new HashSet<>();
        List<AABB> hulls = new ArrayList<>();
        for (SubLevel vessel : vessels.getAllSubLevels()) {
            BoundingBox3dc box = vessel.boundingBox();
            Vec3 at = new Vec3((box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2);
            Vec3 offset = at.subtract(eyes);
            if (offset.length() > reach) {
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
            seen.add(new Seen(vessel.getUniqueId(), at, across, InteriorSpeedLimit.isRock(vessel.getName()) ? Kind.ROCK : Kind.VESSEL, velocity.scale(1 / 20.0),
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
            seen.add(new Seen(entity.getUUID(), at, across, Kind.BODY, velocity.scale(1 / 20.0), Contact.closing(offset, velocity),
                    Contact.seconds(offset, velocity, across / 2 + player.getBbWidth() / 2)));
        }
        tracks.keySet().retainAll(here);
        if (sensor != null) {
            long age = FarContacts.age(mc.level);
            for (SensorContactsPayload.Far far : FarContacts.rest(sensor.far(), id -> vessels.getSubLevel(id) != null)) {
                Vec3 at = FarContacts.at(far, age);
                Vec3 offset = at.subtract(eyes);
                if (offset.length() > reach) {
                    continue;
                }
                here.add(far.id());
                Vec3 velocity = far.velocity().subtract(this.eyes.velocity());
                seen.add(new Seen(far.id(), at, far.across(), far.rock() ? Kind.ROCK : Kind.VESSEL, velocity.scale(1 / 20.0),
                        Contact.closing(offset, velocity), Contact.seconds(offset, velocity, far.across() / 2 + player.getBbWidth() / 2), far.lastSeen()));
            }
        }
        known = here;
        DustField dust = DustField.of(mc.level);
        if (dust != null && !seen.isEmpty()) {
            double around = dust.sample(eyes).density();
            seen.removeIf(one -> {
                double distance = one.at().distanceTo(eyes);
                return distance > DUST_RANGE && distance > sight(Math.max(around, dust.sample(one.at()).density()), one.kind() == Kind.BODY ? RANGE : reach);
            });
        }
        return seen;
    }

    /**
     * How many blocks off a contact is still seen when the dust round the eyes or round the contact, whichever is thicker, has {@code density}
     * (0 to 1): the whole {@code reach} in clear space, down to {@link #DUST_RANGE} (the owner's page, n1215b-contacts-dust).
     */
    static double sight(double density, double reach) {
        return Math.max(DUST_RANGE, reach * (1.0 - density));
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

    /**
     * "Vessel 120 b", with "closing 4.2" or "opening 4.2" while the distance changes; "Vessel, last seen 400 b" for one put away. The player's
     * own label stands for "Vessel", or else the name its transponder gives ({@link VesselCalls}).
     */
    static Component label(Seen one, Vec3 eyes) {
        String own = ContactTarget.labelOf(one.id());
        return label(one, eyes, own != null ? own : VesselCalls.of(one.id()));
    }

    /** {@link #label(Seen, Vec3)} with {@code own}, the player's label or its transponder's name, in the place of "Vessel", when not null. */
    static Component label(Seen one, Vec3 eyes, @Nullable String own) {
        Component what = own != null ? Component.literal(own) : Component.translatable("hud.void_reclaimer.contact." + one.kind().word);
        if (one.lastSeen()) {
            what = Component.translatable("hud.void_reclaimer.contact.last_seen", what);
        }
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
