package com.voidreclaimer.api.display;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The computer a program on it calls the {@code display} global from (docs/CC_PERIPHERALS.md, "The display API"), as a
 * {@link DisplayTarget} is handed it: taken on the computer's thread as each call is made, read on the server thread.
 *
 * @param server   the server it runs on
 * @param id       its CC id
 * @param label    its label, or null for none
 * @param boot     its boot count as the call was made: a target that keeps something a computer drew lets it go when the count moves
 *                 (the computer stopped, rebooted, unloaded or broke)
 * @param level    the level it is in, or null for a pocket computer in no level
 * @param position where it is in that level (a pocket computer's holder's place)
 */
public record DisplayComputer(MinecraftServer server, int id, @Nullable String label, long boot, @Nullable ServerLevel level,
        BlockPos position) {}
