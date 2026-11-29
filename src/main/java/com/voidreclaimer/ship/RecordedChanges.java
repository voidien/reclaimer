package com.voidreclaimer.ship;

import java.util.List;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps NeoForge's record of the block changes an item use makes ({@code Level.capturedBlockSnapshots}) to the use that made them.
 * NeoForge fills it while an item is used and empties it after, and the next placing tells whatever it holds as that placing's own
 * blocks. Create Aeronautics' disassembly (the block move under {@code SimAssemblyHelper.disassembleSubLevel}) turns the recording on
 * while it runs and leaves what it recorded there: docking a vessel with a Helm left the Helm's top, set to air at the old plot, to be
 * told with the next block anyone placed in the level (found 2026-11-28; it misled the far screens list, {@code far-screens-multi-place}).
 * A call of ours into it runs {@link #isolated}; at the end of every server tick, what a level holds while no use is recording is
 * dropped, whoever left it, since no use will tell it; and so it is as a use starts recording ({@link #beforeUse}), so a change left by
 * code we do not call (another mod's block move) earlier in the same tick is not told with a Deployer's placing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RecordedChanges {
    private RecordedChanges() {}

    /**
     * Runs {@code work}, then takes away the block changes it left recorded. Inside an item use (recording already on) they stay, for that
     * use to tell, as NeoForge would have them.
     */
    public static void isolated(Level level, Runnable work) {
        boolean recording = level.captureBlockSnapshots;
        int before = level.capturedBlockSnapshots.size();
        try {
            work.run();
        } finally {
            if (!recording) {
                level.captureBlockSnapshots = false;
                List<BlockSnapshot> recorded = level.capturedBlockSnapshots;
                while (recorded.size() > before) {
                    recorded.remove(recorded.size() - 1);
                }
            }
        }
    }

    /**
     * As NeoForge starts an item use's recording ({@code CommonHooks.onPlaceItemIntoWorld}, through {@code mixin/RecordedAtUseStartMixin}):
     * what the level holds while no use is recording is no part of this use. Inside another use (recording on) it stays, for that one.
     */
    public static void beforeUse(Level level) {
        if (!level.captureBlockSnapshots && !level.capturedBlockSnapshots.isEmpty()) {
            VoidReclaimer.LOGGER.debug("[ships] {} block changes left recorded with no item use in {}, first {}, dropped as a use starts",
                    level.capturedBlockSnapshots.size(), level.dimension().location(), level.capturedBlockSnapshots.get(0).getPos());
            level.capturedBlockSnapshots.clear();
        }
    }

    /** Last of the tick's listeners: a level that is not recording holds nothing a use will tell. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (!level.captureBlockSnapshots && !level.capturedBlockSnapshots.isEmpty()) {
                VoidReclaimer.LOGGER.debug("[ships] {} block changes left recorded with no item use in {}, first {}, dropped in game tick {}",
                        level.capturedBlockSnapshots.size(), level.dimension().location(), level.capturedBlockSnapshots.get(0).getPos(), level.getGameTime());
                level.capturedBlockSnapshots.clear();
            }
        }
    }
}
