package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DustSpillTest {
    private static final ResourceLocation METALLIC = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic");
    private static final ResourceLocation ICE = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ice");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "glitter");
    private static final UUID ONE = new UUID(1L, 1L);
    private static final UUID TWO = new UUID(2L, 2L);

    @Test
    void aBodyGathersTheLeastOfItsRateWhatIsLeftAndItsRoom() {
        DustData spill = new DustData(Map.of(METALLIC, 100f, ICE, 3f, GONE, 50f));
        DustData body = new DustData(Map.of(METALLIC, 195f));
        Map<ResourceLocation, Float> taken = DustSpill.gathered(spill, body, kind -> !kind.equals(GONE), 10f, 200f);
        assertEquals(Map.of(METALLIC, 5f, ICE, 3f), taken, "room for 5 Metallic, only 3 Ice left, and a kind no mod knows stays in the puff");
        assertTrue(DustSpill.gathered(spill, new DustData(Map.of(METALLIC, 250f, ICE, 200f)), kind -> true, 10f, 200f).equals(Map.of(GONE, 10f)),
                "a reserve past full, as taking off a storage part leaves one, gathers none of that kind");
        assertTrue(DustSpill.gathered(spill, body, kind -> true, 0f, 200f).isEmpty(), "a body that gathers nothing takes nothing");
        assertTrue(DustSpill.gathered(spill, body, kind -> true, Float.NaN, 200f).isEmpty(), "nor does a rate that is not a number");
    }

    @Test
    void whatIsTakenIsKeptBackForTheSaveUntilThePlayersFileIsSaved() {
        DustSpill spill = new DustSpill(new Vec3(1, 2, 3), new DustData(Map.of(METALLIC, 30f, ICE, 10.0005f)));
        DustSpill taken = spill.takenBy(ONE, Map.of(METALLIC, 10f, ICE, 10f)).takenBy(TWO, Map.of(METALLIC, 5f)).takenBy(ONE, Map.of(METALLIC, 1f));
        assertEquals(Map.of(METALLIC, 14f), taken.dust().amounts(), "what is left; the crumb of Ice under the least worth a row goes");
        assertEquals(Map.of(METALLIC, 30f, ICE, 10f), taken.saved().amounts(), "a save writes the puff as it was before the gathering no player's file holds");
        DustSpill oneSaved = taken.savedBy(ONE);
        assertEquals(Map.of(METALLIC, 19f), oneSaved.saved().amounts(), "once player one's file is saved, their part is gone from the puff on the disk too");
        assertSame(oneSaved, oneSaved.savedBy(ONE), "a player with no part changes nothing");
        assertFalse(oneSaved.gone(), "dust is left");

        DustSpill emptied = new DustSpill(Vec3.ZERO, new DustData(Map.of(METALLIC, 4f))).takenBy(ONE, Map.of(METALLIC, 4f));
        assertTrue(emptied.empty() && !emptied.gone(), "gathered whole, the row stays while what was taken is still kept back");
        assertTrue(emptied.savedBy(ONE).gone(), "and goes once the player's file has it");
    }

    @Test
    void aSaveWritesWhatPlayersHaveNotSavedAndReadsBackWithNoneKeptBack() {
        DustSpill taken = new DustSpill(new Vec3(0.5, 80.5, -3), new DustData(Map.of(METALLIC, 20f, GONE, 2f))).takenBy(ONE, Map.of(METALLIC, 15f));
        var json = DustSpill.CODEC.encodeStart(JsonOps.INSTANCE, taken).getOrThrow();
        DustSpill read = DustSpill.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(new DustSpill(new Vec3(0.5, 80.5, -3), new DustData(Map.of(METALLIC, 20f, GONE, 2f))), read,
                "read back, it holds all it held before the unsaved gathering, a kind no mod knows too");
    }

    @Test
    void aSpillInsideAnotherJoinsIt() {
        List<DustSpill> one = DustSpill.add(List.of(), new Vec3(0, 0, 0), new DustData(Map.of(METALLIC, 900f)), 3.0);
        List<DustSpill> joined = DustSpill.add(one, new Vec3(2, 0, 0), new DustData(Map.of(METALLIC, 900f, ICE, 1f)), 3.0);
        assertEquals(List.of(new DustSpill(Vec3.ZERO, new DustData(Map.of(METALLIC, 1800f, ICE, 1f)))), joined,
                "a tank broken beside another adds to its puff, past any tank's room, and the puff stays where it was");
        List<DustSpill> apart = DustSpill.add(joined, new Vec3(3.5, 0, 0), new DustData(Map.of(ICE, 5f)), 3.0);
        assertEquals(2, apart.size(), "one broken farther off makes its own");
        assertTrue(apart.get(0).holds(new Vec3(0, 3, 0), 3.0) && !apart.get(0).holds(new Vec3(0, 3.01, 0), 3.0), "a puff reaches its radius and no farther");
    }

    @Test
    void aPuffIsACloudsRateTimesItsRichness() {
        assertEquals(DustTicker.gainPerTick(1.0, 0.5, 0.1, 0.1) * 100f, DustSpill.perTick(0.5, 0.1, 0.1, 100.0), 1.0E-5f);
        assertEquals(0.5f, DustSpill.perTick(0.0, 0.1, 0.1, 100.0), 1.0E-5f, "held still, 10 a second");
    }
}
