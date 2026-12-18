package com.voidreclaimer.marks.display;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.HudDisplay;
import com.voidreclaimer.marks.ar.WorldDisplay;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The kinds of display a program draws on through the {@code display} global ({@link DisplayTarget}; docs/design/ui.md, "Display scene
 * API"; the {@code display-core} PR): the built-in ones, and finding the displays a computer reaches, which reads the registry and asks
 * each target on the server thread. The words and rules every display shares are {@link Displays}'.
 */
public final class DisplayTargets {
    public static final DeferredRegister<DisplayTarget> TARGETS = DeferredRegister.create(VoidReclaimerRegistries.DISPLAY_TARGET, VoidReclaimer.MOD_ID);

    /** The {@code world} display ({@link Displays#WORLD_ID}). */
    public static final DeferredHolder<DisplayTarget, DisplayTarget> WORLD = TARGETS.register(Displays.WORLD_ID.getPath(), WorldDisplay::new);
    /** The {@code hud} display ({@link Displays#HUD_ID}), after the world in {@code display.list()}. */
    public static final DeferredHolder<DisplayTarget, DisplayTarget> HUD = TARGETS.register(Displays.HUD_ID.getPath(), HudDisplay::new);
    /** The Holo Projectors beside a computer ({@link Displays#HOLO_ID}), by side name, after the HUD. */
    public static final DeferredHolder<DisplayTarget, DisplayTarget> HOLO = TARGETS.register(Displays.HOLO_ID.getPath(),
            com.voidreclaimer.display.HoloSceneTarget::new);
    /** The Video Screens beside a computer ({@link Displays#SCREEN_ID}), by side name, after the projectors. */
    public static final DeferredHolder<DisplayTarget, DisplayTarget> SCREEN = TARGETS.register(Displays.SCREEN_ID.getPath(),
            com.voidreclaimer.shipcam.ScreenDisplay::new);

    /** The targets that threw, each logged once. */
    private static final Set<ResourceLocation> BROKEN = ConcurrentHashMap.newKeySet();

    private DisplayTargets() {}

    /** A display a computer reached: its target's id, the target, and the name it was reached by. */
    public record Found(ResourceLocation id, DisplayTarget target, String name) {}

    /** Every registered target with its id, in the registry's order (the built-in {@code world} first). */
    public static List<Map.Entry<ResourceLocation, DisplayTarget>> all() {
        List<Map.Entry<ResourceLocation, DisplayTarget>> all = new ArrayList<>();
        for (DisplayTarget target : ModRegistries.DISPLAY_TARGETS) {
            all.add(Map.entry(ModRegistries.DISPLAY_TARGETS.getKey(target), target));
        }
        return all;
    }

    /**
     * The displays {@code computer} reaches now, each name once, in the registry's order and each target's: a name two targets give is the
     * first's. A target that throws, or gives a null list, gives none, logged once. Server thread.
     */
    public static List<Found> reached(DisplayComputer computer) {
        Set<String> seen = new LinkedHashSet<>();
        List<Found> found = new ArrayList<>();
        for (Map.Entry<ResourceLocation, DisplayTarget> entry : all()) {
            // The whole of one target's listing is guarded, a null list and an Error (a missing optional class) included, so one broken
            // addon target never takes the others' displays away (display-core review).
            List<String> names = Displays.listed(() -> entry.getValue().names(computer));
            if (names == null) {
                if (BROKEN.add(entry.getKey())) {
                    VoidReclaimer.LOGGER.error("Display target {} threw or gave no list naming its displays; it gives none", entry.getKey());
                }
                continue;
            }
            for (String name : names) {
                if (seen.add(name)) {
                    found.add(new Found(entry.getKey(), entry.getValue(), name));
                }
            }
        }
        return found;
    }

    /** {@code display.list()}: the names of {@link #reached}. */
    public static List<String> names(DisplayComputer computer) {
        return reached(computer).stream().map(Found::name).toList();
    }

    /**
     * Why {@code computer} reaches no display by {@code name}: the first target's word that gives one ({@link DisplayTarget#unreached}), or
     * null. A target that throws gives none. Server thread.
     */
    public static @Nullable String unreached(DisplayComputer computer, String name) {
        for (Map.Entry<ResourceLocation, DisplayTarget> entry : all()) {
            List<String> why = Displays.listed(() -> {
                String word = entry.getValue().unreached(computer, name);
                return word == null ? List.of() : List.of(word);
            });
            if (why != null && !why.isEmpty()) {
                return why.getFirst();
            }
        }
        return null;
    }

    /** {@code display.get(name)}: the display {@code computer} reaches by {@code name}, or null. */
    public static @Nullable Found find(DisplayComputer computer, String name) {
        return reached(computer).stream().filter(found -> found.name().equals(name)).findFirst().orElse(null);
    }
}
