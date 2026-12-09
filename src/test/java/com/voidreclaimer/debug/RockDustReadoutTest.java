package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.dust.RockDust;
import com.voidreclaimer.asteroid.Drilling;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code debug rockdust}: the grind rule it shares with {@link Drilling#onBreak}, and its lines. */
class RockDustReadoutTest {
    private static final RockDust METALLIC = new RockDust(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic"), 2f);
    private static final RockDustReadout.Tool DRILL = new RockDustReadout.Tool("void_reclaimer:drill", true, true, false, true);
    private static final RockDustReadout.Tool HARVESTER = new RockDustReadout.Tool("void_reclaimer:harvester", true, false, true, true);

    @Test
    void groundFollowsTheTagsAndTheTool() {
        // ore: ground unless the tool takes it whole
        assertTrue(Drilling.ground(true, false, true, true, false));
        assertFalse(Drilling.ground(true, false, true, false, true));
        assertFalse(Drilling.ground(true, true, true, true, true), "ore taken whole stays whole even when rich");
        // rich rock: ground by any tool
        assertTrue(Drilling.ground(false, true, false, false, true));
        // plain asteroid rock: ground only by a tool that grinds
        assertTrue(Drilling.ground(false, false, true, true, false));
        assertFalse(Drilling.ground(false, false, true, false, true));
        assertFalse(Drilling.ground(false, false, false, true, false), "drill rock outside the asteroid tags comes out whole");
    }

    @Test
    void richRockMultipliesTheYield() {
        assertEquals(6f, Drilling.dustYield(3f, 2f, false, 4f), 1e-6);
        assertEquals(24f, Drilling.dustYield(3f, 2f, true, 4f), 1e-6);
    }

    @Test
    void richRockUnderTheHarvesterIsGroundForItsDust() {
        List<String> lines = RockDustReadout.lines("void_reclaimer:rich_rock", true, false, true, true, METALLIC, true, 0.5f, 3f, HARVESTER);
        assertEquals("rock_dust entry: void_reclaimer:metallic, yield 2", lines.get(1));
        assertEquals("One grind gives 3 void_reclaimer:metallic (drillDustYield 0.5 x yield 2 x richRockDust 3)", lines.get(2));
        assertEquals("Your tool void_reclaimer:harvester (grinds rock no, takes ore whole yes): ground to dust, 3 void_reclaimer:metallic",
                lines.get(3));
    }

    @Test
    void plainRockUnderTheHarvesterComesOutWhole() {
        List<String> lines = RockDustReadout.lines("void_reclaimer:asteroid_rock", true, false, false, true, METALLIC, true, 0.5f, 3f, HARVESTER);
        assertEquals("One grind gives 1 void_reclaimer:metallic (drillDustYield 0.5 x yield 2)", lines.get(2));
        assertTrue(lines.get(3).endsWith(": comes out whole"), lines.get(3));
    }

    @Test
    void anUnknownKindOrNoEntryGivesNoDust() {
        List<String> unknown = RockDustReadout.lines("pack:ore", true, true, false, false, METALLIC, false, 0.5f, 3f, DRILL);
        assertTrue(unknown.get(1).endsWith("(no pack registers this kind: grinding it gives no dust)"), unknown.get(1));
        assertTrue(unknown.get(2).endsWith(": ground to nothing (no dust)"), unknown.get(2));
        List<String> none = RockDustReadout.lines("pack:ore", true, true, false, false, null, false, 0.5f, 3f, DRILL);
        assertEquals("rock_dust entry: none, so grinding it gives no dust", none.get(1));
        assertTrue(none.get(2).endsWith(": ground to nothing (no dust)"), none.get(2));
    }

    @Test
    void refusalsAndPlainBlocksSayWhy() {
        RockDustReadout.Tool unpowered = new RockDustReadout.Tool("void_reclaimer:drill", true, true, false, false);
        assertTrue(RockDustReadout.lines("void_reclaimer:asteroid_rock", true, false, false, true, null, false, 1f, 1f, unpowered)
                .get(2).endsWith("refused: your body has no energy to power it"));
        assertEquals("Your tool: none active (an empty hand and a tool module are needed), so you can't break it",
                RockDustReadout.lines("void_reclaimer:asteroid_rock", true, false, false, true, null, false, 1f, 1f,
                        new RockDustReadout.Tool(null, false, false, false, true)).get(2));
        List<String> stone = RockDustReadout.lines("minecraft:stone", false, false, false, false, null, false, 1f, 1f, DRILL);
        assertTrue(stone.get(2).startsWith("Not drill rock"), stone.get(2));
        assertEquals(3, stone.size());
    }
}
