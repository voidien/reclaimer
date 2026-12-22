package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.api.body.SizeClass;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The Colossus is the Mech's tree at scale 5, with heavy pieces for the torso, head, pelvis, hands and back (the Colossus Calls, 2026-11-19). */
class ColossusChassisTest {
    private static final Chassis MECH = BuiltinBodies.CHASSIS.get(BuiltinBodies.MECH);
    private static final Chassis COLOSSUS = BuiltinBodies.CHASSIS.get(BuiltinBodies.COLOSSUS);

    private static Map<String, Socket> byId(Chassis chassis) {
        return chassis.sockets().stream().collect(Collectors.toMap(Socket::id, s -> s));
    }

    @Test
    void itHasTheMechsSixteenSocketsWithTheSameIdsParentsAndPivots() {
        assertEquals(16, COLOSSUS.sockets().size());
        assertEquals(MECH.sockets().stream().map(Socket::id).toList(), COLOSSUS.sockets().stream().map(Socket::id).toList());
        for (Socket mech : MECH.sockets()) {
            Socket colossus = byId(COLOSSUS).get(mech.id());
            assertEquals(mech.parent(), colossus.parent(), mech.id() + " hangs from another socket");
            assertEquals(mech.pivot(), colossus.pivot(), mech.id() + " pivots elsewhere");
            assertEquals(mech.required(), colossus.required(), mech.id());
            assertEquals(mech.area(), colossus.area(), mech.id());
        }
        assertEquals(MECH.coreSocket(), COLOSSUS.coreSocket());
    }

    @Test
    void theTorsoTakesOnlyTheHeavyTorsoSoOnlyItNamesTheChassis() {
        assertEquals(List.of(BuiltinBodies.COLOSSUS_TORSO), byId(COLOSSUS).get("torso").accepts());
        assertFalse(byId(COLOSSUS).get("torso").accepts().containsAll(byId(MECH).get("torso").accepts()),
                "a Mech torso on a Colossus");
    }

    @Test
    void everySocketTakesTheMechsPieceAndTheHeavyOnesOnlyWhereTheyBelong() {
        Map<String, ResourceLocation> heavy = Map.of("head", BuiltinBodies.COLOSSUS_HEAD, "pelvis", BuiltinBodies.COLOSSUS_PELVIS,
                "back", BuiltinBodies.COLOSSUS_BACK_FRAME, "left_hand", BuiltinBodies.COLOSSUS_HAND, "right_hand", BuiltinBodies.COLOSSUS_HAND);
        for (Socket mech : MECH.sockets()) {
            if (mech.id().equals("torso")) {
                continue;
            }
            List<ResourceLocation> accepts = byId(COLOSSUS).get(mech.id()).accepts();
            assertTrue(accepts.containsAll(mech.accepts()), mech.id() + " no longer takes the Mech's piece");
            ResourceLocation extra = heavy.get(mech.id());
            assertEquals(extra == null ? mech.accepts().size() : mech.accepts().size() + 1, accepts.size(), mech.id() + ": " + accepts);
            if (extra != null) {
                assertTrue(accepts.contains(extra), mech.id() + " does not take its heavy piece");
            }
        }
    }

    @Test
    void itWalksLikeTheMechAndTakesItAsItsCoreButHasNoCockpitOrTrim() {
        assertTrue(COLOSSUS.walks());
        assertTrue(COLOSSUS.cockpit().isEmpty());
        assertEquals(List.of(BuiltinBodies.MECH), COLOSSUS.docks(), "a Mech rides in it, and nothing else does");
        assertTrue(COLOSSUS.basicBody().isEmpty());
        assertEquals(BuiltinBodies.COLOSSUS_SIZE, COLOSSUS.sizeClass());
    }

    @Test
    void itsSizeClassIsTheMechsShapeAtScaleFiveAtRankThreeThatNeverParksAndStaysInOrbit() {
        SizeClass size = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.COLOSSUS_SIZE);
        assertEquals(5.0, size.scale());
        assertEquals(3, size.rank());
        assertEquals(2.0, size.speedFactor());
        assertEquals(2.0, size.storageFactor());
        assertFalse(size.parksAboard(), "a walking body never parks aboard");
        assertTrue(size.staysInOrbit(), "too big for the portal: it stays in orbit");
    }
}
