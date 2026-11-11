package com.voidreclaimer.mixin;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.WarmRuns;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Test infrastructure only: the warm GameTest server ({@link WarmRuns}). It starts idle, runs the tests a request file names, prints
 * the usual summary, and goes idle again where a normal GameTest server would stop. Without {@code -PgametestWarm} nothing changes.
 */
@Mixin(GameTestServer.class)
abstract class GameTestWarmMixin {
    @Shadow
    private List<GameTestBatch> testBatches;
    @Shadow
    @Nullable
    private MultipleTestTracker testTracker;

    @Unique
    private boolean void_reclaimer$idle = true;
    @Unique
    private boolean void_reclaimer$ready;
    /** The tests of a request taken, while the world settles; null with none waiting. */
    @Unique
    @Nullable
    private List<TestFunction> void_reclaimer$picked;
    @Unique
    private String void_reclaimer$filter = "";
    @Unique
    private int void_reclaimer$steady;
    @Unique
    private int void_reclaimer$waited;
    @Unique
    private int void_reclaimer$chunks;

    @Inject(
            method = "tickServer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V", shift = At.Shift.AFTER),
            cancellable = true)
    private void void_reclaimer$waitForARequest(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        if (!WarmRuns.on() || !void_reclaimer$idle) {
            return;
        }
        if (!void_reclaimer$ready) {
            void_reclaimer$ready = true;
            VoidReclaimer.LOGGER.info("VR_WARM ready");
        }
        MinecraftServer server = (MinecraftServer) (Object) this;
        if (void_reclaimer$picked == null) {
            String filter = WarmRuns.takeRequest();
            if (filter == null) {
                try {
                    // An idle server has nothing to hurry for.
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                ci.cancel();
                return;
            }
            List<TestFunction> picked = WarmRuns.pick(filter);
            if (picked.isEmpty()) {
                VoidReclaimer.LOGGER.info("VR_WARM none: no registered test matches '{}'", filter);
                ci.cancel();
                return;
            }
            WarmRuns.clean(server);
            void_reclaimer$picked = picked;
            void_reclaimer$filter = filter;
            void_reclaimer$steady = 0;
            void_reclaimer$waited = 0;
            void_reclaimer$chunks = -1;
        }
        // What the last run left unloads over the next ticks: start on a world at rest.
        int chunks = WarmRuns.loadedChunks(server);
        void_reclaimer$steady = chunks == void_reclaimer$chunks ? void_reclaimer$steady + 1 : 0;
        void_reclaimer$chunks = chunks;
        if (!WarmRuns.settled(void_reclaimer$steady, ++void_reclaimer$waited)) {
            ci.cancel();
            return;
        }
        WarmRuns.begin(server);
        testBatches = new ArrayList<>(GameTestBatchFactory.fromTestFunction(void_reclaimer$picked, server.overworld()));
        testTracker = null;
        void_reclaimer$idle = false;
        VoidReclaimer.LOGGER.info("VR_WARM start: {} tests for '{}' ({} chunks loaded after {} ticks)",
                void_reclaimer$picked.size(), void_reclaimer$filter, chunks, void_reclaimer$waited);
        void_reclaimer$picked = null;
    }

    @Redirect(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/gametest/framework/GameTestServer;halt(Z)V"))
    private void void_reclaimer$stayUp(GameTestServer server, boolean wait) {
        if (WarmRuns.on()) {
            void_reclaimer$idle = true;
            WarmRuns.clean((MinecraftServer) (Object) this);
            VoidReclaimer.LOGGER.info("VR_WARM done");
        } else {
            server.halt(wait);
        }
    }
}
