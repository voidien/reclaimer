package com.voidreclaimer.api.hint;

import net.minecraft.server.level.ServerPlayer;

/**
 * Something true of a player, in the code registry {@code void_reclaimer:hint_condition}: when a {@link Hint} comes up, and when it is done.
 * Tested on the server, about once a second, so it should be cheap.
 */
@FunctionalInterface
public interface HintCondition {
    boolean test(ServerPlayer player);
}
