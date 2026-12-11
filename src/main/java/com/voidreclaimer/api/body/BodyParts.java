package com.voidreclaimer.api.body;

import java.util.Collection;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;

/**
 * What is installed in a player's body, to read: the body as {@link com.voidreclaimer.api.event.BodyChangedEvent} and
 * {@link com.voidreclaimer.api.event.BodyStatsEvent} hand it over, so an addon handles both against the api jar alone. The game's own
 * body class implements it and is not part of the api, so it can change without breaking an addon. Stacks are the body's own where it
 * says so (read them, never change them) and copies where it says that.
 */
public interface BodyParts {
    /** Id of the socket holding the core section ("" for an empty body). */
    String coreSocket();

    /** The core section (a copy), or empty. */
    ItemStack core();

    /** The section in {@code socket} (a copy), or empty. */
    ItemStack section(String socket);

    /** Installed sections by socket: an unmodifiable map (a change throws) of the body's own stacks, not copies; read them, never change them. */
    Map<String, ItemStack> sections();

    /** Every module fitted, of any kind: an unmodifiable collection (a change throws) of the body's own stacks, not copies; read them, never change them. */
    Collection<ItemStack> fittedModules();

    /**
     * Whether a module of {@code kind} that passes {@code test} is fitted. In a frame with a smaller body docked as its core, the frame's own
     * cores are idle, and the docked body's cores, sensors and utility modules count as fitted (the modular body).
     */
    boolean hasInstalled(ModuleKind kind, Predicate<ItemStack> test);

    /** Whether a module of any kind that passes {@code test} is fitted, as {@link #hasInstalled} counts one: by default it asks each kind in turn. */
    default boolean hasInstalledAny(Predicate<ItemStack> test) {
        for (ModuleKind kind : ModuleKind.values()) {
            if (hasInstalled(kind, test)) {
                return true;
            }
        }
        return false;
    }

    /** Index of the tool module in use. */
    int activeTool();
}
