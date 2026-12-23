package com.voidreclaimer.shipcam;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.display.HoloScene;
import com.voidreclaimer.display.HoloSceneTarget;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramRate;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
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
 * The Video Screen as a display ({@code void_reclaimer:video_screen} in {@code display_target}; ship cameras PR 11, {@code cam-screen-display};
 * docs/CC_PERIPHERALS.md, "A Video Screen as a display"): each screen on a side of the computer, by the side's name, is a handle on the whole
 * joined screen it is part of. Public, 2D, in the one frame {@code screen}; places in {@code "pixels"} ({@link ScreenSpace#PIXELS} to a block)
 * or {@code "0..1"} across the joined screen, from its top-left corner. It draws {@code text}, {@code rect}, {@code line} and {@code gauge}
 * over the screen's picture ({@link ScreenObjects}), never a {@code feed}: the screen already shows its own. A layer is made only with
 * {@code public = true}, as on a projector. The scene is kept by the joined screen's bottom-left screen ({@link ScreenScene}), each computer's
 * within the world display's objects, layers and rate ({@code cc.arShapes}, {@code cc.arGroups}, {@code cc.arRate}); it goes when the computer
 * stops or reboots or no longer has a screen of it on a side, when the joined screen joins or is cut, and is never saved.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ScreenDisplay implements DisplayTarget, LayerHolder {
    private static final DisplayCapabilities CAPABILITIES = new DisplayCapabilities(2, ScreenObjects.KINDS, List.of(ScreenObjects.FRAME),
            List.of(ScreenObjects.PIXELS, ScreenObjects.SHARE), List.of(), true);
    private static final ProgramRate RATE = new ProgramRate();

    /** What a computer has on its sides, by side name; none until CC is there to say ({@code CCCompat}). */
    private static volatile HoloSceneTarget.Computers computers = HoloSceneTarget.Computers.NONE;

    /** Sets how computers are found (CC's compat, at common setup). */
    public static void computers(HoloSceneTarget.Computers found) {
        computers = found;
    }

    /** The rate's stamps are server ticks, which start at 0 each session: forgotten when idle, and all of them when the server stops. */
    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % ProgramRate.WINDOW == 0) {
            RATE.forgetIdle(event.getServer().getTickCount());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        RATE.clear();
    }

    /** The screens on computer {@code id}'s sides, by side name. Server thread. */
    static Map<String, VideoScreenBlockEntity> screens(HoloSceneTarget.Computers found, @Nullable MinecraftServer server, int id) {
        Map<String, VideoScreenBlockEntity> out = new LinkedHashMap<>();
        found.sides(server, id).forEach((side, target) -> {
            if (target instanceof VideoScreenBlockEntity screen && !screen.isRemoved()) {
                out.put(side, screen);
            }
        });
        return out;
    }

    /**
     * Whether computer {@code id}, in boot {@code boot}, still reaches the joined screen whose bottom-left screen is {@code origin}: the
     * same boot, and a screen of it on a side. Server thread.
     */
    public static boolean reaches(MinecraftServer server, int id, long boot, VideoScreenBlockEntity origin) {
        HoloSceneTarget.Computers found = computers;
        return found.sameBoot(id, boot) && screens(found, server, id).values().stream().anyMatch(screen -> ScreenJoin.origin(screen) == origin);
    }

    /** The objects and layers a computer may keep on one joined screen: the world display's. */
    static ScreenScene.Limits sceneLimits() {
        ArLimits limits = ArLimits.current();
        return new ScreenScene.Limits(limits.shapes(), limits.groups());
    }

    @Override
    public DisplayCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public List<String> names(DisplayComputer computer) {
        return new ArrayList<>(screens(computers, computer.server(), computer.id()).keySet());
    }

    /** {@code width} and {@code height} in pixels, and {@code wide} and {@code high}, the joined screen's size in screens. */
    @Override
    public @Nullable Map<String, Object> size(DisplayComputer computer, String name) {
        VideoScreenBlockEntity screen = screens(computers, computer.server(), computer.id()).get(name);
        return screen == null ? null : size(screen.wide(), screen.high());
    }

    /** {@link #size(DisplayComputer, String)} of a joined screen {@code wide} by {@code high}. */
    public static Map<String, Object> size(int wide, int high) {
        Map<String, Object> size = new LinkedHashMap<>();
        size.put("width", ScreenSpace.width(wide));
        size.put("height", ScreenSpace.height(high));
        size.put("wide", wide);
        size.put("high", high);
        return size;
    }

    /** {@code objects} and {@code layers} a computer may keep on one joined screen, and {@code rate} changes a second over all of them. */
    @Override
    public Map<String, Object> limits() {
        ArLimits limits = ArLimits.current();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objects", limits.shapes());
        out.put("layers", limits.groups());
        out.put("rate", limits.rate());
        return out;
    }

    /**
     * One change to the joined screen of the screen {@code name}, after the computer's boot, its reach and the rate (but for {@code clear}):
     * {@code no_display} when that screen is gone or its joined screen's bottom-left screen is not loaded.
     */
    static Edit edit(HoloSceneTarget.Computers found, DisplayComputer computer, String name, boolean counted,
            Function<VideoScreenBlockEntity, String> change) {
        return () -> {
            if (!found.sameBoot(computer.id(), computer.boot())) {
                return ProgramHud.STOPPED;
            }
            VideoScreenBlockEntity screen = screens(found, computer.server(), computer.id()).get(name);
            VideoScreenBlockEntity origin = screen == null ? null : ScreenJoin.origin(screen);
            if (origin == null) {
                return Displays.NO_DISPLAY;
            }
            if (counted && !RATE.allow(computer.id(), computer.server().getTickCount(), ArLimits.current().rate())) {
                return ProgramHud.TOO_FAST;
            }
            return change.apply(origin);
        };
    }

    private static Edit edit(DisplayComputer computer, String name, boolean counted, Function<VideoScreenBlockEntity, String> change) {
        return edit(computers, computer, name, counted, change);
    }

    @Override
    public boolean holds(DisplayComputer computer, String name, String layer) {
        VideoScreenBlockEntity screen = screens(computers, computer.server(), computer.id()).get(name);
        VideoScreenBlockEntity origin = screen == null ? null : ScreenJoin.origin(screen);
        return origin == null || origin.scene().hasLayer(computer.id(), computer.boot(), layer);
    }

    @Override
    public Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options) {
        ScreenObjects.Read<ScreenObjects.Change> read = ScreenObjects.options(options);
        return edit(computer, name, true, screen -> {
            String privacy = HoloScene.privacy(screen.scene().hasLayer(computer.id(), computer.boot(), layer), options);
            if (privacy != null) {
                return privacy;
            }
            if (read.value() == null) {
                return read.why();
            }
            return screen.editScene(scene -> scene.setLayer(computer.id(), computer.boot(), layer, read.value(), sceneLimits()));
        });
    }

    @Override
    public Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
        ScreenObjects.Read<ScreenObjects.Shape> read = ScreenObjects.shape(object);
        return edit(computer, name, true, screen -> {
            if (read.value() == null) {
                return !screen.scene().hasLayer(computer.id(), computer.boot(), layer) ? ArScene.NO_SUCH_GROUP : read.why();
            }
            return screen.editScene(scene -> scene.put(computer.id(), computer.boot(), layer, id, read.value(), sceneLimits()));
        });
    }

    /** One change toward the rate, checked whole: at the first refused object nothing changes and the refusal names its id. */
    @Override
    public Batch putAll(DisplayComputer computer, String name, String layer, SortedMap<String, Map<?, ?>> objects) {
        List<ScreenScene.Entry> entries = new ArrayList<>();
        objects.forEach((id, object) -> {
            ScreenObjects.Read<ScreenObjects.Shape> read = ScreenObjects.shape(object);
            entries.add(new ScreenScene.Entry(id, read.value(), read.why()));
        });
        Refusal[] refused = new Refusal[1];
        Edit edit = edit(computer, name, true, screen -> screen.editScene(scene -> {
            refused[0] = scene.putAll(computer.id(), computer.boot(), layer, entries, sceneLimits());
            return refused[0] == null ? null : refused[0].why();
        }));
        return () -> {
            String why = edit.apply();
            return why == null ? null : refused[0] != null ? refused[0] : new Refusal(why, null);
        };
    }

    @Override
    public Edit remove(DisplayComputer computer, String name, String layer, String id) {
        return edit(computer, name, true, screen -> screen.editScene(scene -> scene.remove(computer.id(), computer.boot(), layer, id)));
    }

    @Override
    public Edit removeLayer(DisplayComputer computer, String name, String layer) {
        return edit(computer, name, true, screen -> screen.editScene(scene -> scene.removeLayer(computer.id(), computer.boot(), layer)));
    }

    @Override
    public Edit clear(DisplayComputer computer, String name) {
        return edit(computer, name, false, screen -> {
            screen.editScene(scene -> scene.clear(computer.id()) ? null : ArScene.NO_SUCH_GROUP);
            return null;
        });
    }
}
