package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * Gravity sync PR 2: a field sent by the server and placed by the client's view of its vessel is the field the server made, and both
 * sides add overlapping fields in one order ({@link GravityFields#place}, {@link GravitySync.Sent#placed}, {@link GravityFields#ORDER}).
 */
class GravityFieldsPlaceTest {
    private static final UUID SHIP = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000002");

    @Test
    void aFieldSentAndPlacedAgainIsTheFieldTheServerMade() {
        var world = GravityFields.place(GravityMode.POINT, new Vec3(12.5, 80.5, -3.5), Direction.UP, 8.0, 0.08, null, null, null);
        assertEquals(world, GravitySync.Sent.of(world).placed(null), "a world field");
        // A vessel 1,000 blocks out, turned a quarter about x and a little about y.
        var pose = new Pose3d(new Vector3d(1_000.25, 90.0, -40.75), new Quaterniond().rotateX(Math.PI / 2).rotateY(0.3), new Vector3d(), new Vector3d(1, 1, 1));
        var box = GravityFields.place(GravityMode.PLANE, new Vec3(4.5, 64.5, 9.5), Direction.NORTH, 41.2, -0.04, SHIP, pose, new Vec3(16, 6, 24));
        assertEquals(box, GravitySync.Sent.of(box).placed(pose), "a vessel's box field");
        var sphere = GravityFields.place(GravityMode.POINT, new Vec3(-2.5, 70.5, 3.5), Direction.EAST, 12.0, 1.0, SHIP, pose, null);
        assertEquals(sphere, GravitySync.Sent.of(sphere).placed(pose), "a vessel's point field");
    }

    @Test
    void aFieldOnAVesselThisGameHasNotGotIsLeftOutAndTheRestPlacedInOrder() {
        UUID unseen = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000003");
        var pose = new Pose3d(new Vector3d(-300.5, 70.0, 22.25), new Quaterniond().rotateY(1.1), new Vector3d(), new Vector3d(1, 1, 1));
        var onShip = GravityFields.place(GravityMode.POINT, new Vec3(1.5, 64.5, 1.5), Direction.UP, 9.0, 0.5, SHIP, pose, null);
        var inWorld = GravityFields.place(GravityMode.PLANE, new Vec3(30.5, 64.5, 30.5), Direction.UP, 9.0, 0.5, null, null, null);
        var onUnseen = GravityFields.place(GravityMode.POINT, new Vec3(1.5, 64.5, 1.5), Direction.UP, 9.0, 0.5, unseen, pose, null);
        List<GravitySync.Sent> sent = List.of(GravitySync.Sent.of(onShip), GravitySync.Sent.of(onUnseen), GravitySync.Sent.of(inWorld));
        assertEquals(List.of(inWorld, onShip), GravityFields.placed(sent, id -> id.equals(SHIP) ? pose : null),
                "the world's field first, the known vessel's placed by its pose, the unseen vessel's left out");
    }

    @Test
    void aFieldOnAVesselThisGameHasNotGotIsPlacedByThePlaceTheServerSent() {
        UUID unseen = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000003");
        var own = new Pose3d(new Vector3d(-300.5, 70.0, 22.25), new Quaterniond().rotateY(1.1), new Vector3d(), new Vector3d(1, 1, 1));
        var sentPlace = new Pose3d(new Vector3d(900.5, 75.0, -12.0), new Quaterniond().rotateX(0.4), new Vector3d(2.5, 64.5, 2.5), new Vector3d(1, 1, 1));
        var stale = new Pose3d(new Vector3d(0.5, 70.0, 0.5), new Quaterniond(), new Vector3d(), new Vector3d(1, 1, 1));
        java.util.function.Function<UUID, dev.ryanhcode.sable.companion.math.Pose3dc> ownPoses = id -> id.equals(SHIP) ? own : null;
        java.util.function.Function<UUID, dev.ryanhcode.sable.companion.math.Pose3dc> farPlaces = id -> id.equals(unseen) ? sentPlace : id.equals(SHIP) ? stale : null;
        assertEquals(own, GravityFields.poseOf(SHIP, ownPoses, farPlaces), "a vessel this game has goes by its own view, not a place sent");
        assertEquals(sentPlace, GravityFields.poseOf(unseen, ownPoses, farPlaces), "a vessel this game hasn't got goes by the place sent");
        assertEquals(null, GravityFields.poseOf(UUID.randomUUID(), ownPoses, farPlaces), "neither: no pose");
        var onUnseen = GravityFields.place(GravityMode.POINT, new Vec3(1.5, 64.5, 1.5), Direction.UP, 9.0, 0.5, unseen, sentPlace, null);
        var onShip = GravityFields.place(GravityMode.POINT, new Vec3(1.5, 64.5, 1.5), Direction.UP, 9.0, 0.5, SHIP, own, null);
        assertEquals(List.of(onShip, onUnseen), GravityFields.placed(List.of(GravitySync.Sent.of(onUnseen), GravitySync.Sent.of(onShip)),
                id -> GravityFields.poseOf(id, ownPoses, farPlaces)), "the unseen vessel's field is where the server made it");
    }

    @Test
    void fieldsAreAddedInOneOrderWhateverOrderTheyCameIn() {
        UUID other = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000001");
        List<GravityFields.Field> fields = new ArrayList<>(List.of(
                GravityFields.place(GravityMode.PLANE, new Vec3(0.5, 64.5, 0.5), Direction.UP, 10, 1.0, null, null, null),
                GravityFields.place(GravityMode.PLANE, new Vec3(0.5, 70.5, 0.5), Direction.DOWN, 10, 1.0, null, null, null),
                GravityFields.place(GravityMode.POINT, new Vec3(0.5, 64.5, 0.5), Direction.UP, 10, 1.0, SHIP, null, null),
                GravityFields.place(GravityMode.POINT, new Vec3(0.5, 64.5, 0.5), Direction.UP, 10, 1.0, other, null, null)));
        List<GravityFields.Field> sorted = new ArrayList<>(fields);
        sorted.sort(GravityFields.ORDER);
        for (int seed = 0; seed < 6; seed++) {
            Collections.shuffle(fields, new java.util.Random(seed));
            List<GravityFields.Field> again = new ArrayList<>(fields);
            again.sort(GravityFields.ORDER);
            assertEquals(sorted, again, "another order in, another order out (seed " + seed + ")");
        }
        assertEquals(null, sorted.get(0).ship(), "a world field first");
        assertEquals(other, sorted.get(2).ship(), "then vessels by id");
    }

    @Test
    void whatPlacesAFieldIsTheWorldTheGamesOwnVesselTheServersPlaceOrNothing() {
        UUID unseen = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000003");
        var pose = new Pose3d(new Vector3d(-300.5, 70.0, 22.25), new Quaterniond(), new Vector3d(), new Vector3d(1, 1, 1));
        java.util.function.Function<UUID, dev.ryanhcode.sable.companion.math.Pose3dc> ownPoses = id -> id.equals(SHIP) ? pose : null;
        java.util.function.Function<UUID, dev.ryanhcode.sable.companion.math.Pose3dc> farPlaces = id -> pose;
        assertEquals(GravityFields.BY_WORLD, GravityFields.placedBy(java.util.Optional.empty(), ownPoses, farPlaces));
        assertEquals(GravityFields.BY_OWN, GravityFields.placedBy(java.util.Optional.of(SHIP), ownPoses, farPlaces), "its own view first, as poseOf");
        assertEquals(GravityFields.BY_SERVER, GravityFields.placedBy(java.util.Optional.of(unseen), ownPoses, farPlaces));
        assertEquals(GravityFields.BY_NONE, GravityFields.placedBy(java.util.Optional.of(unseen), ownPoses, id -> null));
    }
}
