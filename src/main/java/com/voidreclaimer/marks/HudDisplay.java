package com.voidreclaimer.marks;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.display.LayerHolder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The {@code hud} display ({@code void_reclaimer:hud} in {@code display_target}; docs/CC_PERIPHERALS.md, "The display API"; the
 * {@code display-hud2d} PR): the computer's own panel on its player's HUD (the {@code hud} global's panel until
 * {@code display-hud-retire}), reached by the name {@code "hud"} while {@link ProgramHud#reach} finds the player (any HUD Link). Its layers
 * are kept in a {@link HudScene} beside the panel ({@link ProgramPanels}); a {@code text} object is a line at its row, a {@code gauge} a bar
 * at its slot ({@link HudTables}). Limits, rate and lifetime are the panel's ({@code cc.hud*}, shared over the player's computers). Private:
 * only the player sees it.
 */
public final class HudDisplay implements DisplayTarget, LayerHolder {
    /** The name a program reaches it by. */
    public static final String NAME = "hud";

    private static final DisplayCapabilities CAPABILITIES = new DisplayCapabilities(2, List.of(HudTables.TEXT, HudTables.GAUGE, HudTables.FEED),
            List.of(HudTables.PANEL), List.of(HudTables.ROWS), List.of(), false);

    @Override
    public DisplayCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public List<String> names(DisplayComputer computer) {
        return ProgramHud.reach(computer.server(), computer.id()).value() != null ? List.of(NAME) : List.of();
    }

    /** {@code no_player}, {@code player_offline} or {@code no_link} for the name {@code "hud"} while it is out of reach. */
    @Override
    public @Nullable String unreached(DisplayComputer computer, String name) {
        return NAME.equals(name) ? ProgramHud.reach(computer.server(), computer.id()).why() : null;
    }

    /** {@code rows} and {@code gauges}: the lines and gauges all the player's computers may show together. */
    @Override
    public Map<String, Object> size(DisplayComputer computer, String name) {
        Map<String, Object> size = new LinkedHashMap<>();
        size.put("rows", Config.CC_HUD_LINES.get());
        size.put("gauges", Config.CC_HUD_GAUGES.get());
        return size;
    }

    @Override
    public Map<String, Object> limits() {
        return limits(Config.CC_HUD_LINES.get(), Config.CC_HUD_GAUGES.get(), Config.CC_HUD_RATE.get(), Config.CC_HUD_WAYPOINTS.get(),
                PlayerWaypoints.most());
    }

    /** {@link #limits()} of these numbers: {@code rows}, {@code gauges}, {@code layers}, {@code rate}, {@code waypoints}, {@code mostWaypoints}. */
    public static Map<String, Object> limits(int rows, int gauges, int rate, int waypoints, int mostWaypoints) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", rows);
        out.put("gauges", gauges);
        out.put("layers", rows + gauges);
        out.put("rate", rate);
        out.put("waypoints", waypoints);
        out.put("mostWaypoints", mostWaypoints);
        return out;
    }

    /** {@link #limits()}, and while the computer can draw what its player's computers use: {@code rowsUsed}, {@code gaugesUsed}, {@code waypointsUsed}. */
    @Override
    public Map<String, Object> limits(DisplayComputer computer, String name) {
        Map<String, Object> out = limits();
        ServerPlayer player = ProgramHud.reach(computer.server(), computer.id()).value();
        if (player != null) {
            int[] used = ProgramHud.used(player.getUUID());
            out.put("rowsUsed", used[0]);
            out.put("gaugesUsed", used[1]);
            out.put("waypointsUsed", ProgramHud.computers(PlayerWaypoints.of(player)));
        }
        return out;
    }

    /** The computer as {@link ProgramHud} sees it, its boot as the program called. */
    public static ProgramHud.Caller caller(DisplayComputer computer) {
        return new ProgramHud.Caller(computer.id(), computer.label(), computer.level() == null ? Level.OVERWORLD : computer.level().dimension(),
                computer.boot());
    }

    private static @Nullable String why(ProgramHud.Result result) {
        return result.done() ? null : result.why();
    }

    @Override
    public boolean holds(DisplayComputer computer, String name, String layer) {
        ServerPlayer player = ProgramHud.reach(computer.server(), computer.id()).value();
        HudScene scene = player == null ? null : ProgramHud.scene(player.getUUID(), computer.id());
        return player == null || scene != null && scene.layer(layer) != null;
    }

    @Override
    public Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options) {
        HudTables.Read<Boolean> shown = HudTables.shown(options);
        return () -> why(ProgramHud.setLayer(computer.server(), caller(computer), layer, shown.value(), shown.why()));
    }

    @Override
    public Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
        HudTables.Read<HudTables.Spec> read = HudTables.object(object);
        return () -> why(ProgramHud.put(computer.server(), caller(computer), layer, id, read.value(), read.why()));
    }

    /** One change on the panel ({@link ProgramHud#putAll}), its tables read here; sent as the panel's next {@code HudPanelsPayload}. */
    @Override
    public Batch putAll(DisplayComputer computer, String name, String layer, SortedMap<String, Map<?, ?>> objects) {
        Map<String, HudTables.Read<HudTables.Spec>> read = new LinkedHashMap<>();
        objects.forEach((id, object) -> read.put(id, HudTables.object(object)));
        return () -> ProgramHud.putAll(computer.server(), caller(computer), layer, read);
    }

    /** One for each row and gauge a computer could show, its most layers: every object holds a row or a slot of its own. */
    @Override
    public int mostInBatch() {
        return ProgramHud.mostLayers();
    }

    @Override
    public Edit remove(DisplayComputer computer, String name, String layer, String id) {
        return () -> why(ProgramHud.remove(computer.server(), caller(computer), layer, id));
    }

    @Override
    public Edit removeLayer(DisplayComputer computer, String name, String layer) {
        return () -> why(ProgramHud.removeLayer(computer.server(), caller(computer), layer));
    }

    /** The computer's whole panel and scene, never counted toward the rate. */
    @Override
    public Edit clear(DisplayComputer computer, String name) {
        return () -> why(ProgramHud.clear(computer.server(), caller(computer)));
    }
}
