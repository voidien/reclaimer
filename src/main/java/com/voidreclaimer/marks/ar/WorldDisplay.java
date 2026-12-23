package com.voidreclaimer.marks.ar;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.marks.display.DisplayPoints;
import com.voidreclaimer.marks.display.LayerHolder;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The {@code world} display ({@code void_reclaimer:world} in {@code display_target}; docs/design/ui.md, "Display scene API"; the
 * {@code display-core} PR): what a computer draws in the world for its placer, whose core carries a Link in {@code #void_reclaimer:ar_links}
 * (the HUD Link Mk II). Reached by the name {@code "world"} while {@link ProgramAr#reach} finds the player; its layers are {@link ArGroup}s
 * and its objects {@link ArShape}s, kept and sent by {@link ProgramAr}. A layer in the world's frame is drawn in whatever level the player
 * is in (the owner's answer), so a change carries no dimension. Private: only the placer sees it.
 */
public final class WorldDisplay implements DisplayTarget, LayerHolder {
    /** The name a program reaches it by. */
    public static final String NAME = "world";
    /** The units of its coordinates. */
    public static final String BLOCKS = "blocks";

    private static final DisplayCapabilities CAPABILITIES = new DisplayCapabilities(3,
            Arrays.stream(ArShape.Kind.values()).map(ArShape.Kind::id).toList(), ArTables.FRAMES, List.of(BLOCKS),
            List.of(DisplayPoints.Kind.LOOK.event(), DisplayPoints.Kind.CLICK.event()), false);

    @Override
    public DisplayCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public List<String> names(DisplayComputer computer) {
        return ProgramAr.reach(computer.server(), computer.id()).value() != null ? List.of(NAME) : List.of();
    }

    /** {@code no_player}, {@code player_offline} or {@code no_mk2} for the name {@code "world"} while it is out of reach. */
    @Override
    public @Nullable String unreached(DisplayComputer computer, String name) {
        return NAME.equals(name) ? ProgramAr.reach(computer.server(), computer.id()).why() : null;
    }

    /** None: the world has no edge a program draws within ({@code cc.arDistance} is how far from the player a shape is drawn). */
    @Override
    public @Nullable Map<String, Object> size(DisplayComputer computer, String name) {
        return null;
    }

    /** {@code objects}, {@code triangles} and {@code layers} a computer may draw, {@code rate} changes a second, {@code distance} in blocks. */
    @Override
    public Map<String, Object> limits() {
        return limits(ArLimits.current());
    }

    /** {@link #limits()} of {@code limits}. */
    public static Map<String, Object> limits(ArLimits limits) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objects", limits.shapes());
        out.put("triangles", limits.triangles());
        out.put("layers", limits.groups());
        out.put("rate", limits.rate());
        out.put("distance", limits.distance());
        return out;
    }

    private static ProgramHud.Caller caller(DisplayComputer computer) {
        return new ProgramHud.Caller(computer.id(), computer.label(), computer.level() == null ? Level.OVERWORLD : computer.level().dimension(),
                computer.boot());
    }

    private static @Nullable String why(ProgramHud.Result result) {
        return result.done() ? null : result.why();
    }

    /** The vessel {@code computer} is on, as the Vessel Sensor gives its id, or null for none; on the server thread. */
    private static @Nullable String ownVessel(DisplayComputer computer) {
        UUID id = computer.level() == null ? null : Ships.idAt(computer.level(), computer.position());
        return id == null ? null : id.toString();
    }

    @Override
    public boolean holds(DisplayComputer computer, String name, String layer) {
        ServerPlayer player = ProgramAr.reach(computer.server(), computer.id()).value();
        ArScene scene = player == null ? null : ProgramAr.sceneView(player.getUUID(), computer.id());
        return player == null || scene != null && scene.groups().containsKey(layer);
    }

    @Override
    public Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options) {
        ArTables.Read<ArGroup.Options> read = ArTables.options(options);
        ArTables.Read<ArRebind.Keep> keep = ArTables.keep(options);
        ArGroup.Options value = keep.value() == null ? null : read.value();
        String why = read.why() != null ? read.why() : keep.why() != null ? keep.why() : ArScene.BAD_GROUP;
        return () -> why(ProgramAr.setGroup(computer.server(), caller(computer), layer, value,
                keep.value() == null ? ArRebind.Keep.NONE : keep.value(), why, () -> ownVessel(computer)));
    }

    @Override
    public Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
        ArTables.Read<ArShape> read = ArTables.shape(object);
        return () -> why(ProgramAr.add(computer.server(), caller(computer), layer, id, read.value(), read.why() == null ? ArScene.BAD_SHAPE : read.why()));
    }

    /** One change: {@link ProgramAr#addAll}, its tables read here. */
    @Override
    public Batch putAll(DisplayComputer computer, String name, String layer, SortedMap<String, Map<?, ?>> objects) {
        List<ArEdits.Entry> entries = new ArrayList<>();
        objects.forEach((id, object) -> {
            ArTables.Read<ArShape> read = ArTables.shape(object);
            entries.add(new ArEdits.Entry(id, read.value(), read.why() == null ? ArScene.BAD_SHAPE : read.why()));
        });
        return () -> ProgramAr.addAll(computer.server(), caller(computer), layer, entries);
    }

    @Override
    public Edit remove(DisplayComputer computer, String name, String layer, String id) {
        return () -> why(ProgramAr.remove(computer.server(), caller(computer), layer, id));
    }

    @Override
    public Edit removeLayer(DisplayComputer computer, String name, String layer) {
        return () -> why(ProgramAr.removeGroup(computer.server(), caller(computer), layer));
    }

    @Override
    public Edit clear(DisplayComputer computer, String name) {
        return () -> why(ProgramAr.clear(computer.server(), caller(computer)));
    }
}
