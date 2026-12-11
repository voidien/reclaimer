package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.GravitySync;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Gravity sync PR 2: which client level flies by the server's list ({@link ClientGravityFields#goesBy}), and which by its own generators. */
class ClientGravityFieldsTest {
    @Test
    void onlyThePlayersOwnLevelInTheDimensionTheListCameForGoesByIt() {
        assertTrue(ClientGravityFields.goesBy(true, "deep_space", "deep_space"), "the player's level, the list's dimension");
        assertFalse(ClientGravityFields.goesBy(true, null, "deep_space"), "no list came yet: its own generators");
        assertFalse(ClientGravityFields.goesBy(true, "deep_space", "ruined_earth"), "a list for the dimension it left");
        assertFalse(ClientGravityFields.goesBy(false, "deep_space", "deep_space"), "another level, Ponder's or a render world");
    }

    /** {@code /vrclient statics} tells no list from an empty one (the owner's idea n1119f-statics-no-list). */
    @Test
    void staticsSaysWhenNoListCameForHere() {
        assertEquals("no list yet", ClientGravityFields.waiting(null, "deep_space"));
        assertEquals("no list yet", ClientGravityFields.waiting(null, null));
        assertNull(ClientGravityFields.waiting("deep_space", "deep_space"), "a list for here: its count is read");
        assertEquals("no list yet for this dimension (the last was for deep_space)", ClientGravityFields.waiting("deep_space", "ruined_earth"));
        assertNull(ClientGravityFields.waiting("deep_space", null), "outside a world: its count is read");
    }

    @Test
    void fieldsSaysThePullEachListGivesAtThePlayer() {
        List<String> lines = ClientGravityFields.pullLines(new Vec3(0, -0.04, 0), new Vec3(0.08, 0, 0), Vec3.ZERO, new Vec3(0, -0.04, 0));
        assertEquals("Pull at you, fields only: the server's 0.5 g toward (0.00, -1.00, 0.00); yours 1 g toward (1.00, 0.00, 0.00)", lines.get(0));
        assertEquals("Spin throw at you: none; flight feels 0.5 g toward (0.00, -1.00, 0.00)", lines.get(1));
        assertEquals("Pull at you, fields only: the server's unknown (no list yet); yours none",
                ClientGravityFields.pullLines(null, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO).get(0));
        assertEquals("0.25 g toward (0.60, 0.00, 0.80)", ClientGravityFields.pull(new Vec3(0.012, 0, 0.016)));
    }

    @Test
    void fieldsSaysWhatPlacedTheServersFieldsAndEachServerOnlyRowToo() {
        java.util.UUID ship = java.util.UUID.fromString("6f1c2a5e-0000-4000-8000-000000000002");
        GravitySync.Sent world = new GravitySync.Sent(GravityMode.PLANE, java.util.Optional.empty(), new Vec3(30.5, 64.5, 30.5), Direction.UP, 9.0, 0.5,
                java.util.Optional.empty());
        GravitySync.Sent onShip = new GravitySync.Sent(GravityMode.POINT, java.util.Optional.of(ship), new Vec3(1.5, 64.5, 1.5), Direction.UP, 9.0, 0.5,
                java.util.Optional.empty());
        GravitySync.Sent other = new GravitySync.Sent(GravityMode.POINT, java.util.Optional.of(ship), new Vec3(2.5, 64.5, 2.5), Direction.UP, 9.0, 0.5,
                java.util.Optional.empty());
        GravitySync.Sent third = new GravitySync.Sent(GravityMode.POINT, java.util.Optional.of(ship), new Vec3(3.5, 64.5, 3.5), Direction.UP, 9.0, 0.5,
                java.util.Optional.empty());
        java.util.Map<GravitySync.Sent, String> by = java.util.Map.of(world, GravityFields.BY_WORLD, onShip, GravityFields.BY_SERVER, other, GravityFields.BY_OWN,
                third, GravityFields.BY_OWN);
        List<String> lines = ClientGravityFields.lines(List.of(world, onShip, other, third), List.of(world, other, third), by::get);
        assertEquals("The server's fields are placed: 2 by your game's view of their vessels, 1 by the place the server sent (vessels your game hasn't got),"
                + " 1 in the world, 0 not at all (left out)", lines.get(1));
        assertEquals(3, lines.size());
        assertTrue(lines.get(2).startsWith("  server only: point at (1.5, 64.5, 1.5) on vessel 6f1c2a5e"), lines.get(2));
        assertTrue(lines.get(2).endsWith("; placed by the place the server sent"), lines.get(2));
        assertEquals(1, ClientGravityFields.lines(List.of(), List.of(world), by::get).size() - 1, "no list from the server: no placing line");
        assertEquals("not placed: your game has neither its vessel nor a place for it", ClientGravityFields.placedWords(GravityFields.BY_NONE));
        assertEquals("placed by your game's view of its vessel", ClientGravityFields.placedWords(GravityFields.BY_OWN));
    }
}
