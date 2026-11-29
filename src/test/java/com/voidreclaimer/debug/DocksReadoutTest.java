package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code link docks}'s lines (the owner's answer n1128p-dock-readout). */
class DocksReadoutTest {
    private static final Set<ResourceLocation> EFFECTS = Set.of(ResourceLocation.parse("minecraft:speed"));
    private static final UUID FRAME = UUID.fromString("1a2b3c4d-0000-0000-0000-000000000001");

    private static CompoundTag effect(String id, int amplifier, int duration) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putByte("amplifier", (byte) amplifier);
        tag.putInt("duration", duration);
        return tag;
    }

    @Test
    void noDockIsOneLine() {
        assertEquals(List.of("Dev's body is docked into no frame"), DocksReadout.lines("Dev", List.of(), 0, EFFECTS::contains));
    }

    @Test
    void aDockReadsItsHealthChargeTetherAndEffectsAndMarksOneItCantRead() {
        GlobalPos anchor = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space")), new BlockPos(10, 64, -3));
        TetherData tether = TetherData.NONE.withClip(anchor).withTeleportReadyAt(1_080L);
        LinkState.Dock dock = new LinkState.Dock(FRAME, 12, 18.04f, 4_200.4f, tether,
                List.of(effect("minecraft:speed", 1, 600), effect("gone_mod:glow", 0, 100), effect("minecraft:speed", 0, -1)));
        assertEquals(List.of("Dev's body is docked into 1 frame",
                "  frame 1a2b3c4d (link number 12): the docked body's own health 18.0, the frame's own charge 4200",
                "    its tether: anchored at 10 64 -3 in void_reclaimer:deep_space, clipped, recall ready in 4 s",
                "    its effects (3): minecraft:speed level 2, 30 s; gone_mod:glow (can't be read: kept as saved); minecraft:speed level 1, for good"),
                DocksReadout.lines("Dev", List.of(dock), 1_000L, EFFECTS::contains));
    }

    @Test
    void aFrameWithNoTetherOrEffectsSaysNone() {
        LinkState.Dock dock = new LinkState.Dock(FRAME, 3, 10f, 0f);
        List<String> lines = DocksReadout.lines("Dev", List.of(dock), 0, EFFECTS::contains);
        assertEquals("    its tether: none", lines.get(2));
        assertEquals("    its effects: none", lines.get(3));
    }

    @Test
    void anUnclippedTetherWhoseRecallIsReadySaysSo() {
        GlobalPos anchor = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld")), BlockPos.ZERO);
        assertEquals("anchored at 0 0 0 in minecraft:overworld, not clipped, recalling, recall ready",
                DocksReadout.tether(TetherData.NONE.withClip(anchor).withClipped(false).withRecalling(true), 50));
    }
}
