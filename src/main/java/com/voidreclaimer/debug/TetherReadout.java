package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.tether.RecallState;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code debug tether [player]} (idea n1130a-debug-tether): a player's own tether from the clip's side, where {@code tether who <pos>}
 * asks from the anchor's. Its clip as {@code link docks} writes a tether, what stands at the clip's place (or that its chunk is not
 * loaded) and the recall key. Reads only: it stores no default on a player who has none and loads no chunk.
 */
public final class TetherReadout {
    private TetherReadout() {}

    /** The readout from its parts: {@code place} is null when the tether keeps no anchor. */
    public static List<String> lines(String name, TetherData tether, String place, boolean holding, int holdTicks, long now) {
        List<String> lines = new ArrayList<>();
        lines.add(name + "'s tether: " + DocksReadout.tether(tether, now));
        if (place != null) {
            lines.add("The clip's place: " + place);
        }
        lines.add("Recall key: " + (holding ? "held for " + holdTicks + " ticks" : "not held"));
        return lines;
    }

    /** The readout for a player online. */
    public static List<String> lines(ServerPlayer player) {
        MinecraftServer server = player.server;
        TetherData tether = player.getExistingDataOrNull(ModAttachments.TETHER);
        if (tether == null) {
            tether = TetherData.NONE;
        }
        String place = tether.anchor().map(at -> place(server, at)).orElse(null);
        RecallState recall = player.getExistingDataOrNull(ModAttachments.RECALL_STATE);
        return lines(player.getGameProfile().getName(), tether, place, recall != null && recall.holding(),
                recall == null ? 0 : recall.holdTicks(), server.overworld().getGameTime());
    }

    /** What stands at the clip's place, without loading its chunk. */
    static String place(MinecraftServer server, GlobalPos at) {
        ServerLevel level = server.getLevel(at.dimension());
        if (level == null) {
            return "no such level as " + at.dimension().location();
        }
        if (!level.isLoaded(at.pos())) {
            return "its chunk is not loaded, so whether a Tether Anchor stands there is not known";
        }
        BlockState state = level.getBlockState(at.pos());
        return "the block there is " + BuiltInRegistries.BLOCK.getKey(state.getBlock())
                + (state.is(ModBlocks.TETHER_ANCHOR.get()) ? ", a Tether Anchor" : ", no Tether Anchor");
    }
}
