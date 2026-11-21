package com.voidreclaimer.command;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * A debug command's id typed bare ("skiff") parses as {@code minecraft:skiff}, while {@code relic near} and the suggestions say our ids
 * bare: such an id is ours when no {@code minecraft} one of that name is known and ours is (the way {@code milestone grant} and
 * {@code hint show} already read one; first-hour pass, 2026-11-21: {@code relic build skiff} said "No design minecraft:skiff"). Pure.
 */
public final class BareIds {
    private BareIds() {}

    /** {@code id} as typed when {@code known} knows it or it names another mod; else ours of that path when that is known; else as typed. */
    public static ResourceLocation ours(ResourceLocation id, Predicate<ResourceLocation> known) {
        if (known.test(id) || !id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
            return id;
        }
        ResourceLocation ours = VoidReclaimer.id(id.getPath());
        return known.test(ours) ? ours : id;
    }
}
