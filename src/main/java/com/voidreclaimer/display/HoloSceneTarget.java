package com.voidreclaimer.display;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramRate;
import com.voidreclaimer.marks.ar.ArEdits;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.ar.ArTables;
import com.voidreclaimer.marks.ar.WorldDisplay;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.marks.display.LayerHolder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Holo Projector as a display ({@code void_reclaimer:holo_projector} in {@code display_target}; docs/design/ui.md, "Display scene API";
 * the {@code display-holo} PR): each projector on a side of the computer, by the side's name as {@code peripheral.getNames()} gives it.
 * Its layers are in the one frame {@code projector} (its place above the block, its facing and its scale) and are public, so a layer is made
 * only with {@code public = true} ({@link HoloScene#PRIVATE_LAYER}). A layer is kept whatever the projector shows and drawn while its mode is
 * {@code scene}. Each computer's scene keeps the world display's limits and rate; it goes when the computer stops or reboots, or no longer
 * has the projector on a side, and is never saved ({@link HoloScene}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HoloSceneTarget implements DisplayTarget, LayerHolder {
    /**
     * The kinds the projector draws: the 3D renderer's ({@code ar-render}), without the mesh, block and item it does not draw yet, and a
     * camera {@code feed} from its own vessel only ({@link HoloFeeds}; {@code holo-feed-own-vessel}).
     */
    public static final List<String> KINDS = List.of(ArShape.Kind.BOX, ArShape.Kind.SPHERE, ArShape.Kind.CYLINDER, ArShape.Kind.LINE,
            ArShape.Kind.ARROW, ArShape.Kind.TEXT, ArShape.Kind.FEED).stream().map(ArShape.Kind::id).toList();
    /** Its size as a program reads it: the box a scene is drawn in, in blocks at scale 1, centred over the projector. */
    public static final int SIZE = 4;

    private static final DisplayCapabilities CAPABILITIES = new DisplayCapabilities(3, KINDS, List.of(HoloScene.FRAME),
            List.of(WorldDisplay.BLOCKS), List.of(), true);
    private static final ProgramRate RATE = new ProgramRate();

    /** What a computer has on its sides, by side name ({@code compat/cc/ComputerSides}); none until CC is there to say. */
    private static volatile Computers computers = Computers.NONE;

    /** CC's side of finding a computer's projectors: set by {@code CCCompat} once CC is loaded. */
    public interface Computers {
        Computers NONE = new Computers() {
            @Override
            public Map<String, Object> sides(MinecraftServer server, int id) {
                return Map.of();
            }

            @Override
            public boolean sameBoot(int id, long boot) {
                return false;
            }
        };

        /** The target of each peripheral on the sides of computer {@code id}, by side name. */
        Map<String, Object> sides(MinecraftServer server, int id);

        /** Whether computer {@code id} is still in boot {@code boot}. */
        boolean sameBoot(int id, long boot);
    }

    /** The rate's stamps are server ticks, which start at 0 each session: forgotten when idle, and all of them when the server stops. */
    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        forgetIdle(event.getServer().getTickCount());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        stopped();
    }

    /** Forgets each computer whose last change is a second old, once a second. */
    static void forgetIdle(long tick) {
        if (tick % ProgramRate.WINDOW == 0) {
            RATE.forgetIdle(tick);
        }
    }

    /** A stopped server's stamps are let go, so a tick count that starts again at 0 never meets the last session's. */
    static void stopped() {
        RATE.clear();
    }

    /** Whether computer {@code id} may make a change in tick {@code tick} at {@code perSecond}; a yes counts. */
    static boolean allow(int id, long tick, int perSecond) {
        return RATE.allow(id, tick, perSecond);
    }

    /** How many computers the rate remembers: for a test. */
    static int remembered() {
        return RATE.remembered();
    }

    /** Sets how computers are found (CC's compat, at common setup). */
    public static void computers(Computers found) {
        computers = found;
    }

    /** The projectors on computer {@code id}'s sides, by side name. Server thread. */
    public static Map<String, HoloProjectorBlockEntity> projectors(MinecraftServer server, int id) {
        return projectors(computers, server, id);
    }

    private static Map<String, HoloProjectorBlockEntity> projectors(Computers found, MinecraftServer server, int id) {
        Map<String, HoloProjectorBlockEntity> out = new LinkedHashMap<>();
        found.sides(server, id).forEach((side, target) -> {
            if (target instanceof HoloProjectorBlockEntity projector && !projector.isRemoved()) {
                out.put(side, projector);
            }
        });
        return out;
    }

    /** Whether computer {@code id}, in boot {@code boot}, still reaches {@code projector}: what keeps its scene there. Server thread. */
    public static boolean reaches(MinecraftServer server, int id, long boot, HoloProjectorBlockEntity projector) {
        return reaches(computers, server, id, boot, projector);
    }

    /** {@link #reaches} through {@code found}: the same boot, and {@code projector} on a side. */
    static boolean reaches(Computers found, @Nullable MinecraftServer server, int id, long boot, Object projector) {
        return found.sameBoot(id, boot) && found.sides(server, id).containsValue(projector);
    }

    @Override
    public DisplayCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public List<String> names(DisplayComputer computer) {
        return new ArrayList<>(projectors(computer.server(), computer.id()).keySet());
    }

    /** {@code x}, {@code y} and {@code z}: the box a scene is drawn in, in the projector's blocks, and the projector's {@code scale}. */
    @Override
    public @Nullable Map<String, Object> size(DisplayComputer computer, String name) {
        HoloProjectorBlockEntity projector = projectors(computer.server(), computer.id()).get(name);
        if (projector == null) {
            return null;
        }
        Map<String, Object> size = new LinkedHashMap<>();
        size.put("x", SIZE);
        size.put("y", SIZE);
        size.put("z", SIZE);
        size.put("scale", (double) projector.display().scale());
        return size;
    }

    /** {@code objects}, {@code triangles} and {@code layers} a computer may draw on one projector, and {@code rate} changes a second. */
    @Override
    public Map<String, Object> limits() {
        Map<String, Object> limits = WorldDisplay.limits(ArLimits.current());
        limits.remove("distance");
        return limits;
    }

    /** One change to the projector {@code name}, after the computer's boot, its reach and the rate (but for {@code clear}). */
    private static Edit edit(DisplayComputer computer, String name, boolean counted, Function<HoloProjectorBlockEntity, String> change) {
        return edit(computers, computer, name, counted, change);
    }

    /** {@link #edit(DisplayComputer, String, boolean, Function)} through {@code found}. */
    static Edit edit(Computers found, DisplayComputer computer, String name, boolean counted, Function<HoloProjectorBlockEntity, String> change) {
        return () -> {
            if (!found.sameBoot(computer.id(), computer.boot())) {
                return ProgramHud.STOPPED;
            }
            HoloProjectorBlockEntity projector = projectors(found, computer.server(), computer.id()).get(name);
            if (projector == null) {
                return Displays.NO_DISPLAY;
            }
            if (counted && !allow(computer.id(), computer.server().getTickCount(), ArLimits.current().rate())) {
                return ProgramHud.TOO_FAST;
            }
            return change.apply(projector);
        };
    }

    @Override
    public boolean holds(DisplayComputer computer, String name, String layer) {
        HoloProjectorBlockEntity projector = projectors(computer.server(), computer.id()).get(name);
        return projector == null || projector.scene().hasLayer(computer.id(), computer.boot(), layer);
    }

    @Override
    public Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options) {
        ArTables.Read<ArGroup.Options> read = ArTables.options(HoloScene.withoutOwnKeys(options));
        return edit(computer, name, true, projector -> {
            String privacy = HoloScene.privacy(projector.scene().hasLayer(computer.id(), computer.boot(), layer), options);
            if (privacy != null) {
                return privacy;
            }
            if (read.value() == null) {
                return read.why() == null ? ArScene.BAD_GROUP : read.why();
            }
            return projector.editScene(scene -> scene.setLayer(computer.id(), computer.boot(), layer, read.value(), ArLimits.current()));
        });
    }

    @Override
    public Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
        ArTables.Read<ArShape> read = ArTables.shape(object);
        return edit(computer, name, true, projector -> {
            String feed = read.value() == null ? null : feedRefusal(projector, read.value());
            if (read.value() == null || feed != null) {
                return !projector.scene().hasLayer(computer.id(), computer.boot(), layer) ? ArScene.NO_SUCH_GROUP
                        : feed != null ? feed : read.why() == null ? ArScene.BAD_SHAPE : read.why();
            }
            return projector.editScene(scene -> scene.put(computer.id(), computer.boot(), layer, id, read.value(), ArLimits.current()));
        });
    }

    /** One change toward the rate, checked whole: at the first refused object nothing changes and the refusal names its id. */
    @Override
    public Batch putAll(DisplayComputer computer, String name, String layer, SortedMap<String, Map<?, ?>> objects) {
        List<ArEdits.Entry> entries = new ArrayList<>();
        objects.forEach((id, object) -> {
            ArTables.Read<ArShape> read = ArTables.shape(object);
            entries.add(new ArEdits.Entry(id, read.value(), read.why() == null ? ArScene.BAD_SHAPE : read.why()));
        });
        Refusal[] refused = new Refusal[1];
        Edit edit = edit(computer, name, true, projector -> projector.editScene(scene -> {
            List<ArEdits.Entry> shown = new ArrayList<>(entries.size());
            for (ArEdits.Entry entry : entries) {
                String feed = entry.shape() == null ? null : feedRefusal(projector, entry.shape());
                shown.add(feed == null ? entry : new ArEdits.Entry(entry.id(), null, feed));
            }
            refused[0] = scene.putAll(computer.id(), computer.boot(), layer, shown, ArLimits.current());
            return refused[0] == null ? null : refused[0].why();
        }));
        return () -> {
            String why = edit.apply();
            return why == null ? null : refused[0] != null ? refused[0] : new Refusal(why, null);
        };
    }

    /**
     * Why {@code projector} does not take {@code object}, or null: a {@code feed} whose camera is not on the projector's own vessel
     * ({@link HoloFeeds#refusal}); every other kind is taken here. Server thread.
     */
    public static @Nullable String feedRefusal(HoloProjectorBlockEntity projector, ArShape object) {
        if (!(object.form() instanceof ArShape.Feed feed)) {
            return null;
        }
        return projector.getLevel() == null ? HoloFeeds.NO_VESSEL : HoloFeeds.refusal(projector.getLevel(), projector.getBlockPos(), feed.camera());
    }

    @Override
    public Edit remove(DisplayComputer computer, String name, String layer, String id) {
        return edit(computer, name, true, projector -> projector.editScene(scene -> scene.remove(computer.id(), computer.boot(), layer, id)));
    }

    @Override
    public Edit removeLayer(DisplayComputer computer, String name, String layer) {
        return edit(computer, name, true, projector -> projector.editScene(scene -> scene.removeLayer(computer.id(), computer.boot(), layer)));
    }

    @Override
    public Edit clear(DisplayComputer computer, String name) {
        return edit(computer, name, false, projector -> {
            projector.editScene(scene -> scene.clear(computer.id()) ? null : ArScene.NO_SUCH_GROUP);
            return null;
        });
    }
}
