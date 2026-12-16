package com.voidreclaimer.marks;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.compat.cc.ComputerBoots;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.network.HudPanelsPayload;
import com.voidreclaimer.network.PlayerCache;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What computers draw on their players' HUDs through the HUD Link (docs/design/ui.md, "HUD Link"; the {@code hud-link-cc} PR), on the
 * server: CC's global {@code hud} API ({@code compat/cc/HudApi}) calls in here on the server thread, and GameTests call the same.
 *
 * <p><b>Reach.</b> A computer draws only for the player it counts as ({@code compat/cc/ComputerPlacers}: a placed computer's placer, a
 * turtle's hand placer, a pocket computer's holder), only while that player is on the server and their core carries a Link
 * ({@link HudLinks#fitted}); otherwise a call is refused with {@link #NO_PLAYER}, {@link #PLAYER_OFFLINE} or {@link #NO_LINK}.
 *
 * <p><b>Panels</b> ({@link ProgramPanels}): one a computer, kept here a player ({@link PlayerCache}), never saved, sent to that player alone
 * ({@link HudPanelsPayload}) at the end of a tick in which they changed. A panel goes when its computer stops, reboots, unloads or breaks (its
 * boot count moves, {@link ComputerBoots}, looked at every tick), when the computer no longer counts as the player's (looked at once a
 * second: a pocket computer handed on), when the Link comes out (every tick) and when the player leaves.
 *
 * <p><b>Waypoints</b> a program makes are the player's own saved ones ({@link PlayerWaypoints}), with the source
 * {@code void_reclaimer:computer/<id>}: shown on the HUD, never a jump drive's target ({@link Waypoints#jumpMarks}), counting toward
 * {@code jump.mostMarks} with the player's, and at most {@code cc.hudWaypoints} of them over all the player's computers. A program reads every
 * waypoint of its player and changes or removes only its own computer's.
 *
 * <p>Every change counts toward the computer's rate ({@link ProgramRate}, {@code cc.hudRate} a second); reads do not.
 *
 * <p>The canvas (the {@code hud-link-canvas} PR) keeps its own state beside the panels, a player each, and goes in {@link #forget} and the
 * tick's sweep with them.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ProgramHud {
    /** No player known for the computer: placed before placers were recorded, or by a machine. */
    public static final String NO_PLAYER = "no_player";
    /** The computer's player is not on the server. */
    public static final String PLAYER_OFFLINE = "player_offline";
    /** The player's core carries no HUD Link. */
    public static final String NO_LINK = "no_link";
    /** Past {@code cc.hudRate} changes in the last second. */
    public static final String TOO_FAST = "too_fast";
    /** A draw that reached the server after its computer stopped or rebooted (no program ever reads it: that program is gone). */
    public static final String STOPPED = "stopped";
    /** Waypoint refusals, as a program reads them. */
    public static final String NAME_TAKEN = "name_taken";
    public static final String UNNAMED = "unnamed";
    public static final String FULL = "full";
    public static final String TOO_MANY_WAYPOINTS = "too_many_waypoints";
    public static final String NO_SUCH_WAYPOINT = "no_such_waypoint";
    public static final String NOT_YOURS = "not_yours";
    public static final String BAD_POSITION = "bad_position";
    /** How far from the world's middle a program's waypoint may lie on any axis: the world border's farthest. */
    public static final double FARTHEST = 30_000_000;
    /** How often the panels' computers are checked to still be their player's, in ticks. */
    private static final int PLACER_CHECK = 20;
    /** The start of a computer's source path: {@code void_reclaimer:computer/<id>}. */
    private static final String COMPUTER = "computer/";

    /**
     * A computer as the {@code hud} API sees it when it calls.
     *
     * @param id        its id
     * @param label     its label, or null or blank for none
     * @param dimension where it is: where its waypoints go
     * @param boot      its boot count ({@link ComputerBoots}) when the program called, read on the computer's own thread: a draw that reaches
     *                  the server thread after the computer stopped or rebooted is refused, so it cannot leave a panel behind
     */
    public record Caller(int id, @Nullable String label, ResourceKey<Level> dimension, long boot) {
        /** A computer calling now, its boot read here. */
        public Caller(int id, @Nullable String label, ResourceKey<Level> dimension) {
            this(id, label, dimension, ComputerBoots.of(id));
        }

        String title() {
            return label == null ? "" : label;
        }
    }

    /** What a change came to: done, or refused and why. */
    public record Result(boolean done, @Nullable String why) {
        public static final Result DONE = new Result(true, null);

        static Result of(@Nullable String refusal) {
            return refusal == null ? DONE : new Result(false, refusal);
        }
    }

    /** What a read found, or why it found nothing. */
    public record Read<T>(@Nullable T value, @Nullable String why) {
        static <T> Read<T> refused(String why) {
            return new Read<>(null, why);
        }
    }

    /** The player a computer counts as, by its id: {@code ComputerPlacers.of}, set by {@code compat/cc} when CC: Tweaked is there. */
    public static volatile BiFunction<MinecraftServer, Integer, Optional<UUID>> placers = (server, id) -> Optional.empty();

    /** Each player's panels, forgotten as the player leaves and when the server stops. */
    private static final PlayerCache<ProgramPanels> PANELS = PlayerCache.create("program panels");
    /** The players whose panels changed this tick. */
    private static final Set<UUID> CHANGED = new HashSet<>();
    /** What each player was last sent, so a change that changes nothing sends nothing. */
    private static final PlayerCache<List<ProgramPanel>> SENT = PlayerCache.create("program panels sent");
    private static final ProgramRate RATE = new ProgramRate();

    private ProgramHud() {}

    /** The waypoint source of computer {@code id}'s programs. */
    public static ResourceLocation source(int id) {
        return VoidReclaimer.id(COMPUTER + id);
    }

    /** Whether {@code source} is a computer's (any computer's). */
    public static boolean byComputer(ResourceLocation source) {
        return source.getNamespace().equals(VoidReclaimer.MOD_ID) && source.getPath().startsWith(COMPUTER);
    }

    /** The player computer {@code id} draws for, or why none: {@link #NO_PLAYER}, {@link #PLAYER_OFFLINE} or {@link #NO_LINK}. */
    public static Read<ServerPlayer> reach(MinecraftServer server, int id) {
        Optional<UUID> who = placers.apply(server, id);
        if (who.isEmpty()) {
            return Read.refused(NO_PLAYER);
        }
        ServerPlayer player = server.getPlayerList().getPlayer(who.get());
        if (player == null) {
            return Read.refused(PLAYER_OFFLINE);
        }
        return HudLinks.fitted(player) ? new Read<>(player, null) : Read.refused(NO_LINK);
    }

    /** Sets line {@code index} of the computer's panel to {@code text} (null takes it away) in {@code colour} ({@link ProgramPanel#NO_COLOUR}). */
    public static Result setLine(MinecraftServer server, Caller caller, int index, @Nullable String text, int colour) {
        return draw(server, caller, (panels, boot) ->
                panels.setLine(caller.id(), boot, caller.title(), index, text, colour, Config.CC_HUD_LINES.get()));
    }

    /** Replaces the computer's lines with {@code texts}, numbered from 1. */
    public static Result setLines(MinecraftServer server, Caller caller, List<String> texts, int colour) {
        return draw(server, caller, (panels, boot) ->
                panels.setLines(caller.id(), boot, caller.title(), texts, colour, Config.CC_HUD_LINES.get()));
    }

    /** Sets gauge {@code index} of the computer's panel ({@code label} null takes it away), its value from 0 to 1. */
    public static Result setGauge(MinecraftServer server, Caller caller, int index, @Nullable String label, double value, int colour) {
        return draw(server, caller, (panels, boot) ->
                panels.setGauge(caller.id(), boot, caller.title(), index, label, (float) value, colour, Config.CC_HUD_GAUGES.get()));
    }

    /** Takes the computer's whole panel away. Not counted toward the rate: a program can always tidy up. */
    public static Result clear(MinecraftServer server, Caller caller) {
        Read<ServerPlayer> reach = reach(server, caller.id());
        if (reach.value() == null) {
            return Result.of(reach.why());
        }
        ProgramPanels panels = PANELS.get(reach.value().getUUID());
        if (panels != null && panels.clear(caller.id())) {
            changed(reach.value().getUUID(), panels);
        }
        return Result.DONE;
    }

    // The "hud" display (marks/HudDisplay, the display-hud2d PR): layers of lines and gauges on the same panel, each change counted toward
    // cc.hudRate with hud's, a refusal read from the program's table too (as the world display counts its own).

    /** The most layers one computer's {@code "hud"} scene keeps: one for each line and gauge it could show. */
    public static int mostLayers() {
        return Config.CC_HUD_LINES.get() + Config.CC_HUD_GAUGES.get();
    }

    /** Makes or shows or hides the computer's layer {@code layer} ({@code shown} null: as it is), or {@code refusal} when its options were bad. */
    public static Result setLayer(MinecraftServer server, Caller caller, String layer, @Nullable Boolean shown, @Nullable String refusal) {
        return draw(server, caller, (panels, boot) -> {
            String why = refusal != null ? refusal : named(layer);
            return why != null ? why
                    : panels.setLayer(caller.id(), boot, caller.title(), layer, shown, mostLayers(), Config.CC_HUD_LINES.get(), Config.CC_HUD_GAUGES.get());
        });
    }

    /** Puts the object {@code spec} (null: {@code refusal}, its table was bad) in the layer {@code layer} as {@code id}, placed by the limits now. */
    public static Result put(MinecraftServer server, Caller caller, String layer, String id, @Nullable HudTables.Spec spec, @Nullable String refusal) {
        return draw(server, caller, (panels, boot) -> {
            ProgramPanels.Entry entry = entry(id, spec, refusal);
            return entry.item() == null ? entry.why()
                    : panels.putObject(caller.id(), boot, caller.title(), layer, id, entry.item(), Config.CC_HUD_LINES.get(), Config.CC_HUD_GAUGES.get());
        });
    }

    /**
     * Puts every one of {@code objects} (id to its read table, in id order) in the layer {@code layer} as one change toward the rate,
     * refused whole ({@link ProgramPanels#putObjects}; the {@code display-putall} PR). Null when done, or the refusal: the first refused
     * object's with its id, or the call's ({@link #TOO_FAST}, {@link #STOPPED}, the reach's) with none.
     */
    public static @Nullable DisplayTarget.Refusal putAll(MinecraftServer server, Caller caller, String layer,
            Map<String, HudTables.Read<HudTables.Spec>> objects) {
        DisplayTarget.Refusal[] refused = {null};
        Result result = draw(server, caller, (panels, boot) -> {
            List<ProgramPanels.Entry> entries = new ArrayList<>();
            objects.forEach((id, read) -> entries.add(entry(id, read.value(), read.why())));
            refused[0] = panels.putObjects(caller.id(), boot, caller.title(), layer, entries, Config.CC_HUD_LINES.get(), Config.CC_HUD_GAUGES.get());
            return refused[0] == null ? null : refused[0].why();
        });
        return result.done() ? null : refused[0] != null ? refused[0] : new DisplayTarget.Refusal(result.why(), null);
    }

    /** The object {@code id} placed by the limits now, or why not: its table's {@code refusal} (no {@code spec}), its name's, its place's. */
    private static ProgramPanels.Entry entry(String id, @Nullable HudTables.Spec spec, @Nullable String refusal) {
        if (spec == null) {
            return new ProgramPanels.Entry(id, null, refusal);
        }
        String badName = named(id);
        if (badName != null) {
            return new ProgramPanels.Entry(id, null, badName);
        }
        HudTables.Read<HudScene.Item> placed = spec.place(Config.CC_HUD_LINES.get(), Config.CC_HUD_GAUGES.get());
        return new ProgramPanels.Entry(id, placed.value(), placed.why());
    }

    /** Takes the object {@code id} out of the computer's layer {@code layer}. */
    public static Result remove(MinecraftServer server, Caller caller, String layer, String id) {
        return draw(server, caller, (panels, boot) -> panels.removeObject(caller.id(), boot, caller.title(), layer, id));
    }

    /** Takes the computer's layer {@code layer} away with its objects. */
    public static Result removeLayer(MinecraftServer server, Caller caller, String layer) {
        return draw(server, caller, (panels, boot) -> panels.removeLayer(caller.id(), boot, caller.title(), layer));
    }

    /** The computer's {@code "hud"} scene on {@code player}'s HUD now, or null when it has none: for tests and debug tools. */
    public static @Nullable HudScene scene(UUID player, int computer) {
        ProgramPanels panels = PANELS.get(player);
        return panels == null ? null : panels.scene(computer);
    }

    private static @Nullable String named(String name) {
        return ArScene.badName(name);
    }

    private interface Draw {
        @Nullable String apply(ProgramPanels panels, long boot);
    }

    private static Result draw(MinecraftServer server, Caller caller, Draw draw) {
        if (!ComputerBoots.sameBoot(caller.id(), caller.boot())) {
            return Result.of(STOPPED);
        }
        Read<ServerPlayer> reach = reach(server, caller.id());
        if (reach.value() == null) {
            return Result.of(reach.why());
        }
        if (!RATE.allow(caller.id(), server.getTickCount(), Config.CC_HUD_RATE.get())) {
            return Result.of(TOO_FAST);
        }
        UUID player = reach.value().getUUID();
        ProgramPanels panels = PANELS.get(player);
        if (panels == null) {
            panels = new ProgramPanels();
            PANELS.put(player, panels);
        }
        String refusal = draw.apply(panels, caller.boot());
        changed(player, panels);
        return Result.of(refusal);
    }

    private static void changed(UUID player, ProgramPanels panels) {
        if (panels.isEmpty()) {
            PANELS.remove(player);
        }
        CHANGED.add(player);
    }

    /** The panels on {@code player}'s HUD now, in the order they stack. */
    public static List<ProgramPanel> panels(UUID player) {
        ProgramPanels panels = PANELS.get(player);
        return panels == null ? List.of() : panels.panels();
    }

    /** Lines and gauges shown on {@code player}'s HUD now, over all their computers. */
    public static int[] used(UUID player) {
        ProgramPanels panels = PANELS.get(player);
        return panels == null ? new int[] {0, 0} : new int[] {panels.lines(), panels.gauges()};
    }

    /**
     * Adds a waypoint at {@code at} in the computer's dimension, or moves the computer's own of that name, shown on the HUD (one moved keeps
     * its switch). Refused for a name another source has ({@link #NAME_TAKEN}), an empty name, a point not finite or past {@link #FARTHEST},
     * a new one past {@code cc.hudWaypoints} of the player's computers' or past {@code jump.mostMarks} in all ({@link #FULL}).
     */
    public static Result addWaypoint(MinecraftServer server, Caller caller, String name, Vec3 at, int colour) {
        return change(server, caller, player -> {
            if (!Double.isFinite(at.x) || !Double.isFinite(at.y) || !Double.isFinite(at.z)
                    || Math.max(Math.abs(at.x), Math.max(Math.abs(at.y), Math.abs(at.z))) > FARTHEST) {
                return BAD_POSITION;
            }
            String clean = Waypoint.cleanName(name);
            if (clean.isEmpty()) {
                return UNNAMED;
            }
            Waypoints list = PlayerWaypoints.of(player);
            Optional<Waypoint> same = list.named(clean);
            if (same.isPresent() && !same.get().source().equals(source(caller.id()))) {
                return NAME_TAKEN;
            }
            if (same.isEmpty() && computers(list) >= Config.CC_HUD_WAYPOINTS.get()) {
                return TOO_MANY_WAYPOINTS;
            }
            boolean shown = same.map(Waypoint::shown).orElse(true);
            Waypoints.Change change = PlayerWaypoints.put(player, new Waypoint(clean, caller.dimension(), at, colour, shown, source(caller.id())));
            return switch (change.result()) {
                case DONE -> null;
                case FULL -> FULL;
                case UNNAMED -> UNNAMED;
                case NAME_TAKEN -> NAME_TAKEN;
                case NONE_NAMED -> NO_SUCH_WAYPOINT;
            };
        });
    }

    /** Removes the computer's own waypoint {@code name}: {@link #NOT_YOURS} for another's, the player's own included. */
    public static Result removeWaypoint(MinecraftServer server, Caller caller, String name) {
        return change(server, caller, player -> {
            String refusal = own(player, caller, name);
            return refusal != null ? refusal : PlayerWaypoints.remove(player, name).done() ? null : NO_SUCH_WAYPOINT;
        });
    }

    /** Shows or hides the computer's own waypoint {@code name} on the HUD. */
    public static Result showWaypoint(MinecraftServer server, Caller caller, String name, boolean shown) {
        return change(server, caller, player -> {
            String refusal = own(player, caller, name);
            return refusal != null ? refusal : PlayerWaypoints.show(player, name, shown).done() ? null : NO_SUCH_WAYPOINT;
        });
    }

    /** Every waypoint of the computer's player that can be read, the player's own and every computer's, in the list's order. */
    public static Read<List<Waypoint>> waypoints(MinecraftServer server, Caller caller) {
        Read<ServerPlayer> reach = reach(server, caller.id());
        return reach.value() == null ? Read.refused(reach.why()) : new Read<>(PlayerWaypoints.of(reach.value()).list(), null);
    }

    /** How many of {@code list}'s waypoints computers made. */
    public static int computers(Waypoints list) {
        return (int) list.list().stream().filter(waypoint -> byComputer(waypoint.source())).count();
    }

    private static @Nullable String own(ServerPlayer player, Caller caller, String name) {
        Optional<Waypoint> found = PlayerWaypoints.of(player).named(name);
        if (found.isEmpty()) {
            return NO_SUCH_WAYPOINT;
        }
        return found.get().source().equals(source(caller.id())) ? null : NOT_YOURS;
    }

    private interface Change {
        @Nullable String apply(ServerPlayer player);
    }

    private static Result change(MinecraftServer server, Caller caller, Change change) {
        Read<ServerPlayer> reach = reach(server, caller.id());
        if (reach.value() == null) {
            return Result.of(reach.why());
        }
        if (!RATE.allow(caller.id(), server.getTickCount(), Config.CC_HUD_RATE.get())) {
            return Result.of(TOO_FAST);
        }
        return Result.of(change.apply(reach.value()));
    }

    /** Takes every panel off {@code player}'s HUD (the canvas too, once there is one) and sends the empty HUD if they are on. */
    public static void forget(UUID player) {
        if (PANELS.remove(player) != null) {
            CHANGED.add(player);
        }
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        boolean placerCheck = server.getTickCount() % PLACER_CHECK == 0;
        for (UUID id : new ArrayList<>(PANELS.players())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            ProgramPanels panels = PANELS.get(id);
            if (player == null || !HudLinks.fitted(player)) {
                forget(id);
            } else if (panels.dropIf((computer, boot) -> !ComputerBoots.sameBoot(computer, boot)
                    || placerCheck && !placers.apply(server, computer).equals(Optional.of(id)))) {
                changed(id, panels);
            }
        }
        if (placerCheck) {
            RATE.forgetIdle(server.getTickCount());
        }
        for (UUID id : CHANGED) {
            List<ProgramPanel> now = panels(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                SENT.remove(id);
            } else if (!now.equals(SENT.get(id) == null ? List.of() : SENT.get(id))) {
                PacketDistributor.sendToPlayer(player, new HudPanelsPayload(now));
                if (now.isEmpty()) {
                    SENT.remove(id);
                } else {
                    SENT.put(id, now);
                }
            }
        }
        CHANGED.clear();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        CHANGED.clear();
        RATE.clear();
    }
}
