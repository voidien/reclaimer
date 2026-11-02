package com.voidreclaimer.relic;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** An old part: what the ships took with them. "Please take the seeds home." A Spire with one near it works twice as fast. */
public final class SeedVault {
    private SeedVault() {}

    /** Whether someone within range of {@code pos} carries a vault. */
    public static boolean near(ServerLevel level, BlockPos pos) {
        double range = Config.SEED_VAULT_RANGE.get();
        return level.players().stream().anyMatch(player -> player.distanceToSqr(pos.getCenter()) <= range * range
                && Bodies.data(player).hasInstalled(ModuleKind.UTILITY, stack -> stack.is(ModTags.SEED_VAULT_MODULES)));
    }
}
