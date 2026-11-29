package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.tether.TetherData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code tether who}'s lines: only what keeps this anchor, clipped or not, and what it can't see. */
class TetherWhoTest {
    private static final ResourceKey<net.minecraft.world.level.Level> SPACE = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.parse("void_reclaimer:deep_space"));
    private static final GlobalPos ANCHOR = GlobalPos.of(SPACE, new BlockPos(10, 64, -3));
    private static final GlobalPos OTHER = GlobalPos.of(SPACE, new BlockPos(16, 64, -3));

    @Test
    void nothingKeepingItSaysSoAndWhatItCantSee() {
        List<TetherWho.Holder> holders = List.of(new TetherWho.Holder("Dev (the body worn now)", TetherData.NONE.withClip(OTHER)),
                new TetherWho.Holder("shell 1a2b3c4d", TetherData.NONE));
        assertEquals(List.of("At 10 64 -3 in void_reclaimer:deep_space: the block there is void_reclaimer:tether_anchor",
                "Nothing seen keeps it as a recall point",
                "Not seen: players offline, and bodies in chunks not loaded"),
                TetherWho.lines(ANCHOR, "the block there is void_reclaimer:tether_anchor", holders, 100));
    }

    @Test
    void onlyWhatKeepsThisAnchorIsListedAndTheClippedAreCounted() {
        List<TetherWho.Holder> holders = List.of(
                new TetherWho.Holder("Dev (the body worn now)", TetherData.NONE.withClip(ANCHOR).withTeleportReadyAt(140)),
                new TetherWho.Holder("Dev's docked frame 1a2b3c4d (kept for its undock)", TetherData.NONE.withClip(OTHER)),
                new TetherWho.Holder("shell 5e6f7a8b at 10 70 1 in void_reclaimer:deep_space", TetherData.NONE.withClip(ANCHOR).withClipped(false)));
        assertEquals(List.of("At 10 64 -3 in void_reclaimer:deep_space: its chunk is not loaded",
                "2 seen keep it as a recall point, 1 of them clipped:",
                "  Dev (the body worn now): anchored at 10 64 -3 in void_reclaimer:deep_space, clipped, recall ready in 2 s",
                "  shell 5e6f7a8b at 10 70 1 in void_reclaimer:deep_space: anchored at 10 64 -3 in void_reclaimer:deep_space, not clipped, recall ready",
                "Not seen: players offline, and bodies in chunks not loaded"),
                TetherWho.lines(ANCHOR, "its chunk is not loaded", holders, 100));
    }
}
