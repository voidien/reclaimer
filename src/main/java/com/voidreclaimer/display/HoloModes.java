package com.voidreclaimer.display;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.holo.HoloMode;
import com.voidreclaimer.api.holo.HoloProjector;
import com.voidreclaimer.registry.ModRegistries;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The built-in Holo Projector modes ({@code void_reclaimer:holo_mode}), under the ids in {@link HoloDisplay.Mode}: a readout
 * composes its lines and a globe samples its progress on the projector's refresh, a map draws its picture on its own,
 * slower one, and the rest have no server work. Only text keeps the lines a program writes.
 */
public final class HoloModes {
    public static final DeferredRegister<HoloMode> MODES = DeferredRegister.create(VoidReclaimerRegistries.HOLO_MODE, VoidReclaimer.MOD_ID);

    public static final Supplier<HoloMode> TEXT = MODES.register(HoloDisplay.Mode.TEXT.getPath(), () -> HoloMode.still(true));
    public static final Supplier<HoloMode> READOUT = MODES.register(HoloDisplay.Mode.READOUT.getPath(),
            () -> new HoloMode(projector -> projector.showLines(projector instanceof HoloProjectorBlockEntity ours ? ours.readoutLines()
                    : Readouts.lines(ModRegistries.HOLO_READOUTS.get(projector.source()), projector.getLevel(), projector.getBlockPos())),
                    Config.HOLO_REFRESH_TICKS::get, false));
    public static final Supplier<HoloMode> MODEL = MODES.register(HoloDisplay.Mode.MODEL.getPath(), () -> HoloMode.still(false));
    public static final Supplier<HoloMode> BODY = MODES.register(HoloDisplay.Mode.BODY.getPath(), () -> HoloMode.still(false));
    public static final Supplier<HoloMode> GLOBE = MODES.register(HoloDisplay.Mode.GLOBE.getPath(),
            () -> new HoloMode(own(HoloProjectorBlockEntity::refreshGlobe), Config.HOLO_REFRESH_TICKS::get, false));
    public static final Supplier<HoloMode> SHIP = MODES.register(HoloDisplay.Mode.SHIP.getPath(), () -> HoloMode.still(false));
    public static final Supplier<HoloMode> MAP = MODES.register(HoloDisplay.Mode.MAP.getPath(),
            () -> new HoloMode(own(HoloProjectorBlockEntity::refreshMap), Config.HOLO_MAP_REFRESH_TICKS::get, false));
    /** The scene computers draw through the {@code display} global: kept on the projector in any mode, drawn in this one. */
    public static final Supplier<HoloMode> SCENE = MODES.register(HoloDisplay.Mode.SCENE.getPath(), () -> HoloMode.still(false));

    private HoloModes() {}

    /** The mode registered under an id, or null for one that is not (yet) registered. */
    @Nullable
    public static HoloMode get(ResourceLocation id) {
        return ModRegistries.HOLO_MODES.get(id);
    }

    /** Whether a line written in this mode joins the lines shown; an unknown mode's are dropped. */
    public static boolean keepsWrittenLines(ResourceLocation id) {
        HoloMode mode = get(id);
        return mode != null && mode.keepsWrittenLines();
    }

    /** Work only our own projector can do: a globe's progress and a map's picture are kept on it, not on the API. */
    private static HoloMode.Refresh own(Consumer<HoloProjectorBlockEntity> work) {
        return projector -> {
            if (projector instanceof HoloProjectorBlockEntity ours) {
                work.accept(ours);
            }
        };
    }
}
