package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * The hints folded under the pinned objective (docs/design/ui.md, "Hints", sat-card-fold, 2026-12-20): a card whose time ran out before
 * the player did what it teaches folds into one dim line there, kept until the server says its {@code until} is met. The newest folded
 * shows; one folded before it shows again once the newest goes. Plain, so {@code HintFoldsTest} can check it.
 */
public final class HintFolds {
    private final List<ResourceLocation> ids = new ArrayList<>();

    /** Folds {@code id}: it becomes the newest, whether or not it was folded already. */
    public void fold(ResourceLocation id) {
        ids.remove(id);
        ids.add(id);
    }

    /** Drops {@code id}: it is done, or on show as a card again. */
    public void drop(ResourceLocation id) {
        ids.remove(id);
    }

    /** The line to show, the newest folded, or null for none. */
    @Nullable
    public ResourceLocation newest() {
        return ids.isEmpty() ? null : ids.get(ids.size() - 1);
    }

    public int size() {
        return ids.size();
    }

    public void clear() {
        ids.clear();
    }
}
