package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Black holes (`docs/design/plans.md`, "Black holes and the Matter Extractor"), Phase 1: their kinds, from data, where they lie and what a level keeps of each. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleGameTests {
    private BlackHoleGameTests() {}

    /** The shipped kinds load from the mod's data, and a pack's kind loads beside them with every field it set. */
    @GameTest(template = "empty")
    public static void blackHoleKindsLoadFromData(GameTestHelper helper) {
        var kinds = helper.getLevel().registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
        BuiltinBlackHoles.ALL.forEach((key, kind) -> {
            BlackHoleKind loaded = kinds.get(key);
            helper.assertTrue(kind.equals(loaded), "the shipped kind " + key.location() + " loaded as " + loaded + ", not " + kind);
        });
        BlackHoleKind test = kinds.get(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole"));
        helper.assertTrue(new BlackHoleKind(4.0, 0, 0.5, 1.5, 6.0, 12.0).equals(test), "the test pack's kind loaded as " + test);
        helper.succeed();
    }

    /** Deep space has black holes where its seed says, none near spawn and none of a kind that is never placed; other levels have none. */
    @GameTest(template = "empty")
    public static void blackHolesLieWhereTheSeedSays(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoleField field = BlackHoles.fieldOf(space);
        helper.assertTrue(field != null, "deep space has no black holes");
        helper.assertTrue(BlackHoles.fieldOf(helper.getLevel().getServer().overworld()) == null, "the overworld has black holes");
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = BlackHoles.nearest(space, spawn, 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        double across = Math.hypot(hole.centre().x - spawn.x, hole.centre().z - spawn.z);
        helper.assertTrue(across >= Config.BLACK_HOLE_CLEARANCE.get(), "a black hole lies " + across + " blocks from spawn");
        helper.assertTrue(hole.spot().equals(field.in(hole.spot().regionX(), hole.spot().regionZ())), "the nearest isn't its region's: " + hole);
        int found = 0;
        for (int rx = -6; rx <= 6; rx++) {
            for (int rz = -6; rz <= 6; rz++) {
                BlackHoleField.Spot spot = field.in(rx, rz);
                if (spot != null) {
                    found++;
                    helper.assertTrue(spot.kind().getNamespace().equals(VoidReclaimer.MOD_ID), "a kind of weight 0 was placed: " + spot);
                }
            }
        }
        helper.assertTrue(found >= 160, "only " + found + " of 169 regions hold a black hole");
        BlackHoles.Hole again = BlackHoles.nearest(space, spawn, 3);
        helper.assertTrue(hole.equals(again), "asked twice, the nearest moved: " + hole + " then " + again);
        helper.succeed();
    }

    /**
     * A level keeps a black hole's mass, which sizes its edge, pull and reach, and the kind it was when the row was written, whatever the
     * seed would place there now; a row of a kind that is gone keeps its place and shows no black hole.
     */
    @GameTest(template = "empty")
    public static void aBlackHoleKeepsItsMassAndItsKind(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get(), Config.SPAWN_Y.get(), Config.SPAWN_Z.get()), 3);
        helper.assertTrue(hole != null && hole.mass() == 1.0, "the nearest black hole starts at its kind's mass: " + hole);
        try {
            BlackHoles.setMass(space, hole, 1.5);
            BlackHoles.Hole grown = BlackHoles.of(space, hole.spot());
            helper.assertTrue(grown != null && grown.mass() == 1.5, "the mass wasn't kept: " + grown);
            helper.assertTrue(Math.abs(grown.edge() - 1.5 * hole.kind().radius()) < 1.0e-9, "its edge didn't grow with it: " + grown.edge());
            helper.assertTrue(grown.strength() > hole.strength() && grown.reach() > hole.reach(), "its pull and reach didn't grow with it");
            var kinds = space.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
            ResourceLocation testKind = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole");
            BlackHoles.setMass(space, new BlackHoles.Hole(hole.spot(), testKind, kinds.get(testKind), 1.0), 1.0);
            BlackHoles.Hole kept = BlackHoles.of(space, hole.spot());
            helper.assertTrue(kept != null && kept.kindId().equals(testKind) && kept.kind().radius() == 4.0, "the saved kind didn't win: " + kept);
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "hole");
            BlackHoles.setMass(space, new BlackHoles.Hole(hole.spot(), gone, hole.kind(), 1.0), 1.0);
            helper.assertTrue(BlackHoles.of(space, hole.spot()) == null, "a black hole of a kind that is gone still shows");
        } finally {
            BlackHoles.setMass(space, hole, 1.0);
        }
        helper.succeed();
    }
}
