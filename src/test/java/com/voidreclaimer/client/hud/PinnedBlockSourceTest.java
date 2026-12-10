package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.HudMarks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The pinned blocks' layer (the Control Panel plan's PR 52): where a pin is drawn, and which pins are named. */
class PinnedBlockSourceTest {
    private static final BlockPos PLOT = new BlockPos(20_000_000, 64, 20_000_000);
    private static final Vec3 SENT = new Vec3(100, 70, -40);
    private static final Vec3 SAVED = new Vec3(90, 70, -40);

    @Test
    void aPinOnAShipTheClientSeesFollowsTheShipsPose() {
        for (Vec3 shift : List.of(new Vec3(0, 0, 0), new Vec3(3.5, 0, 0), new Vec3(-20, 4, 7.25))) {
            Vec3 moved = new Vec3(-20_000_000, 0, -20_000_000).add(shift);
            PinnedBlockSource.Where where = PinnedBlockSource.where(PLOT, at -> at.add(moved), true, SENT, Optional.of(SAVED)).orElseThrow();
            assertEquals(Vec3.atCenterOf(PLOT).add(moved), where.at(), "the pin stands where the ship's pose puts its block, not at a sent point");
            assertEquals(PinnedBlockSource.From.SHIP, where.from());
        }
    }

    @Test
    void aShipNotSeenStandsAtTheServersLastPointThenTheSavedOne() {
        assertEquals(new PinnedBlockSource.Where(SENT, PinnedBlockSource.From.SENT),
                PinnedBlockSource.where(PLOT, null, true, SENT, Optional.of(SAVED)).orElseThrow());
        assertEquals(new PinnedBlockSource.Where(SAVED, PinnedBlockSource.From.SAVED),
                PinnedBlockSource.where(PLOT, null, true, null, Optional.of(SAVED)).orElseThrow());
        assertTrue(PinnedBlockSource.where(PLOT, null, true, null, Optional.empty()).isEmpty(), "a ship's place with no point is not drawn");
    }

    @Test
    void aBlockInTheWorldIsMarkedAtItsCentre() {
        BlockPos pos = new BlockPos(12, 70, -5);
        assertEquals(new PinnedBlockSource.Where(Vec3.atCenterOf(pos), PinnedBlockSource.From.WORLD),
                PinnedBlockSource.where(pos, null, false, SENT, Optional.of(SAVED)).orElseThrow());
    }

    @Test
    void onlyTheNearestThreeAreNamed() {
        ResourceKey<net.minecraft.world.level.Level> space = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space"));
        List<PinnedBlockSource.Placed> placed = new ArrayList<>();
        for (int i = 0; i < HudMarks.MOST_PINS; i++) {
            int far = (HudMarks.MOST_PINS - i) * 10;
            HudMarks.Pin pin = HudMarks.Pin.at(GlobalPos.of(space, new BlockPos(far, 0, 0)));
            placed.add(new PinnedBlockSource.Placed(pin, new Vec3(far, 0, 0), false));
        }
        List<MarkSource.Mark> marks = PinnedBlockSource.marksOf(placed, Vec3.ZERO, pin -> Component.literal("B" + pin.place().pos().getX()),
                text -> text.getString().length());
        assertEquals(HudMarks.MOST_PINS, marks.size(), "every pin is marked");
        for (int i = 0; i < marks.size(); i++) {
            MarkSource.Mark mark = marks.get(i);
            assertEquals(MarkerShape.PIN, mark.shape());
            assertEquals(PinnedBlockSource.COLOUR, mark.colour());
            if (i < PinnedBlockSource.LABELLED) {
                assertNotNull(mark.label(), "pin " + i + " is among the nearest three");
                assertEquals((i + 1) * 10.0, mark.at().x, "nearest first");
            } else {
                assertNull(mark.label(), "pin " + i + " is past the nearest three");
            }
        }
    }
}
