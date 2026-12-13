package com.voidreclaimer.space;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * What a body breaks with its digging tool or takes apart with the Salvage Tool in zero-G lies at rest in the middle of where the block
 * stood (the owner's row {@code n1125d-drops-fly-ten-blocks}: the game's toss of 0.2 blocks a tick carries an item about 10 blocks out of
 * the Tractor Beam's reach with no gravity). The block's loot is put down so by {@code Drilling.onDrops} and {@code Salvage.putDown}; what
 * the block held drops from its {@code onRemove} (a chest's or a Relic Locker's contents, a machine's slots), which neither carries, so a
 * body's break runs inside a removal scope ({@link #removing}, opened round {@code ServerPlayerGameMode.destroyBlock} by
 * {@code ZeroGBreakDropsMixin}) in which every item added to the level inside that block's cube is put at rest the same way, before Sable
 * moves one spawned in a ship's plot out to the world ({@code ZeroGDropsAddMixin}), so aboard a ship it leaves at the ship's speed as the
 * loot does. Nothing is added or taken away: an item is only moved and stilled. An item anywhere else, or after the scope closes, is left
 * as it comes. Server only.
 */
public final class ZeroGDrops {
    /** The removals running now, innermost first; only the server thread touches it. */
    private static final Deque<Scope> OPEN = new ArrayDeque<>();

    private record Scope(ServerLevel level, BlockPos pos) {}

    private ZeroGDrops() {}

    /** Puts {@code drop}, which came out of the block at {@code pos}, at rest in the middle of where it stood. */
    public static void putAtRest(ItemEntity drop, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos);
        drop.setPos(middle.x, middle.y - drop.getBbHeight() / 2, middle.z);
        drop.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Whether {@code player} breaking the block at {@code pos} puts what comes out of it at rest: a body (no fake player) in zero-G whose
     * digging tool breaks it ({@code Drilling.dropsAtRest}) or whose Salvage Tool takes it apart ({@code Salvage.salvages}).
     */
    public static boolean bodyBreakPutsAtRest(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (player instanceof FakePlayer || !ZeroGravity.isZeroG(level, pos)) {
            return false;
        }
        return com.voidreclaimer.asteroid.Drilling.dropsAtRest(player, level, pos)
                || com.voidreclaimer.salvage.Salvage.salvages(player, level.getBlockState(pos));
    }

    /**
     * Runs {@code removal} of the block at {@code pos} with the scope open: every item that joins {@code level} inside the block's cube
     * meanwhile is put at rest ({@link #putAtRest}). The scope closes when {@code removal} ends, also when it throws.
     */
    public static <T> T removing(ServerLevel level, BlockPos pos, Supplier<T> removal) {
        OPEN.push(new Scope(level, pos.immutable()));
        try {
            return removal.get();
        } finally {
            OPEN.pop();
        }
    }

    /** Whether a removal scope is open now (tests and readouts). */
    public static boolean open() {
        return !OPEN.isEmpty();
    }

    /**
     * Called for every entity added to {@code level} ({@code ZeroGDropsAddMixin}, ahead of Sable's move of what spawns in a ship's plot):
     * an item inside the cube of a block being removed now is put at rest there.
     */
    public static void onAdd(ServerLevel level, Entity entity) {
        if (OPEN.isEmpty() || !(entity instanceof ItemEntity item)) {
            return;
        }
        for (Scope scope : OPEN) {
            // The block's own cube only: a neighbour's drop pops in its own cube, a player's toss leaves from the eyes.
            if (scope.level == level && new AABB(scope.pos).inflate(1.0E-6).contains(item.position())) {
                putAtRest(item, scope.pos);
                return;
            }
        }
    }
}
