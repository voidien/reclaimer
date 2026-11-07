package com.voidreclaimer.api.holo;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** A placed Holo Projector, as a {@link HoloMode} sees it. Every change is saved and sent only when it changes something. */
public interface HoloProjector {
    @Nullable
    Level getLevel();

    BlockPos getBlockPos();

    /** The mode shown: an id in {@code void_reclaimer:holo_mode}, or one that is not registered (it shows nothing). */
    ResourceLocation mode();

    /** The readout kind chosen ({@code void_reclaimer:holo_readout}); kept while another mode shows. */
    ResourceLocation source();

    /** The mode's own setting, such as the globe's name or the model's id; empty when it has none. */
    String subject();

    /**
     * Shows a mode from now on, with a setting of its own (empty for none), and runs its refresh at once. The setting is kept as given:
     * for a built-in mode with a setting of its own, such as a model's id, the projector's own setter (which reads the id) is the one to
     * use; this is for an addon's modes.
     */
    void show(ResourceLocation mode, String subject);

    /** Replaces the lines shown, keeping the mode: what a mode with lines of its own, like a readout, writes. */
    void showLines(List<String> lines);

    /** Runs the shown mode's refresh now, as its tick would. */
    void refresh();
}
