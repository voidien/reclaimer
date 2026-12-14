package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.GameTestFilter;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Test infrastructure only: each test forces chunks of its own, and each forced area keeps about 625 half-made chunks of 254 sections
 * in memory. Held for a whole run, that outgrew a 10 GB heap at about 400 tests. Every test in a batch has finished when the next
 * batch starts, so nothing needs them then. This also clears what an earlier run left forced in a local world. It works with real
 * saves too, because no test run writes half-made chunks (GameTestChunkSaveMixin).
 */
@Mixin(GameTestRunner.class)
abstract class GameTestBatchChunkMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "runBatch", at = @At("HEAD"))
    private void void_reclaimer$release(int index, CallbackInfo ci) {
        // The batch before has ended: none of its spots are held or waited on now (wait-spot-marks).
        com.voidreclaimer.gametest.WaitSpots.batchStarts();
        if (GameTestFilter.releasesChunks()) {
            for (ServerLevel each : level.getServer().getAllLevels()) {
                // The batch before's catch-up landings stand a while on tickets of their own (catchup-batch-tickets).
                com.voidreclaimer.ship.motion.ShipCatchUp.letGoOfHolds(each);
                for (long chunk : new LongArrayList(each.getForcedChunks())) {
                    each.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
                }
            }
        }
    }
}
