package com.voidreclaimer.client.hud;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.client.screen.Contrast;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.discovery.DiscoverySchedule;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.weather.StormScanner;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The HUD's word of discoveries (exploration plan item 4, {@link DiscoverySky}): a line in the weather's row at the top centre, and a mark
 * where each run under way is. A run under way shows to every player past its entry's milestone; one coming shows only to a body with a
 * Storm Scanner, from the entry's {@code warning_seconds} ahead, and an ion storm blinds it as it blinds the weather's warning. The line
 * shares the weather's row rather than adding one, since the top centre at its tallest has no room for another ({@code HudSlotsTest}):
 * while both have a line they take turns, {@link #TURN_TICKS} each.
 */
public final class DiscoveryLayer implements MarkSource {
    private static final int OPAQUE = 0xFF000000;
    /** How long the weather's line and the discovery's each hold the row while both have one. */
    static final int TURN_TICKS = 60;
    static final int LABELLED = 3;
    private static final MarkLayer LAYER = new MarkLayer(new DiscoveryLayer());

    private DiscoveryLayer() {}

    /**
     * The line, if any: the run under way that ends soonest, else, with a {@code scanner}, the entry due soonest; only entries the player
     * {@code maySee}. In the entry's colour as it is read on the HUD's ground.
     */
    record Line(Component text, int colour) {}

    static Optional<Line> line(DiscoverySky sky, long now, Function<ResourceLocation, Optional<Discovery>> entries, Predicate<Discovery> maySee,
                               boolean scanner) {
        Optional<Line> under = sky.under().stream()
                .sorted(java.util.Comparator.comparingLong(DiscoverySky.Under::endTick))
                .flatMap(run -> entries.apply(run.entry()).filter(maySee).stream()
                        .map(entry -> new Line(Component.translatable("hud.void_reclaimer.discovery.under", entry.displayName(run.entry()),
                                secondsTo(run.endTick(), now)), entry.color())))
                .findFirst();
        if (under.isPresent() || !scanner) {
            return under;
        }
        return sky.coming().stream()
                .flatMap(next -> entries.apply(next.entry()).filter(maySee).stream()
                        .map(entry -> new Line(Component.translatable("hud.void_reclaimer.discovery.coming", entry.displayName(next.entry()),
                                secondsTo(next.startTick(), now)), entry.color())))
                .findFirst();
    }

    /** Whole seconds from {@code now} until {@code tick}, rounded up, never below 0. */
    static long secondsTo(long tick, long now) {
        return Math.max(0, (tick - now + DiscoverySchedule.TICKS_A_SECOND - 1) / DiscoverySchedule.TICKS_A_SECOND);
    }

    /** Whether, at game time {@code now}, the discovery's line holds a row the weather's line also wants. */
    static boolean discoveryTurn(long now) {
        return Math.floorMod(now / TURN_TICKS, 2) == 1;
    }

    /**
     * Adds the line to the top centre's {@code out}: in the weather's place at {@code weatherAt} on the discovery's turn, else as its own row
     * when the weather has none ({@code weatherAt} below 0).
     */
    static void piece(Minecraft mc, int room, List<HudPiece> out, int weatherAt) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        boolean scanner = StormScanner.has(mc.player) && WeatherScramble.of(mc.level) == 0f;
        long now = mc.level.getGameTime();
        Optional<Line> line = line(mc.level.getData(ModAttachments.DISCOVERY_SKY), now, entries(mc), maySee(mc.player), scanner);
        if (line.isEmpty()) {
            return;
        }
        HudPiece piece = HudPiece.centredIn(room, line.get().text(), Contrast.readable(OPAQUE | line.get().colour(), Kit.HUD_GROUND));
        if (weatherAt < 0) {
            out.add(piece);
        } else if (discoveryTurn(now)) {
            out.set(weatherAt, piece);
        }
    }

    private static Function<ResourceLocation, Optional<Discovery>> entries(Minecraft mc) {
        var registry = mc.level.registryAccess().registryOrThrow(VoidReclaimerRegistries.DISCOVERY);
        return registry::getOptional;
    }

    private static Predicate<Discovery> maySee(Player player) {
        return entry -> entry.milestone()
                .map(milestone -> player.getData(ModAttachments.REPLICATOR).isUnlocked(ResourceKey.create(VoidReclaimerRegistries.MILESTONE, milestone)))
                .orElse(true);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    @Override
    public boolean shown(Minecraft mc, Player player) {
        return !mc.level.getData(ModAttachments.DISCOVERY_SKY).under().isEmpty();
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        return marksOf(mc.level.getData(ModAttachments.DISCOVERY_SKY), entries(mc), maySee(player), eyes, font::width);
    }

    /** A mark at each run under way that the player {@code maySee}, in its entry's colour, nearest first, the nearest labelled with its name and distance. */
    static List<Mark> marksOf(DiscoverySky sky, Function<ResourceLocation, Optional<Discovery>> entries, Predicate<Discovery> maySee, Vec3 eyes,
                              ToIntFunction<Component> width) {
        record Seen(DiscoverySky.Under run, Discovery entry) {}
        List<Seen> seen = sky.under().stream()
                .flatMap(run -> entries.apply(run.entry()).filter(maySee).stream().map(entry -> new Seen(run, entry)))
                .toList();
        return MarkLayer.nearestFirst(seen, eyes, LABELLED, s -> s.run().where(), MarkerShape.DISCOVERY,
                s -> Contrast.readable(OPAQUE | s.entry().color(), Kit.HUD_GROUND),
                (s, distance) -> Component.translatable("hud.void_reclaimer.discovery.mark", s.entry().displayName(s.run().entry()), distance), width);
    }
}
