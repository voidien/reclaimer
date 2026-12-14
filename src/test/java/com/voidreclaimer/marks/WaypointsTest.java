package com.voidreclaimer.marks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpPlaces;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WaypointsTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));

    private static Waypoint at(String name, double x) {
        return Waypoint.mark(name, SPACE, new Vec3(x, 0, 0));
    }

    private static List<String> names(Waypoints waypoints) {
        return waypoints.list().stream().map(Waypoint::name).toList();
    }

    /** A jump mark as a save from before the waypoints wrote it: a name, a dimension and a point. */
    private static CompoundTag oldMark(String name, double x) {
        CompoundTag mark = new CompoundTag();
        mark.putString("name", name);
        mark.putString("dimension", "void_reclaimer:deep_space");
        ListTag point = new ListTag();
        point.add(net.minecraft.nbt.DoubleTag.valueOf(x));
        point.add(net.minecraft.nbt.DoubleTag.valueOf(5));
        point.add(net.minecraft.nbt.DoubleTag.valueOf(-7));
        mark.put("at", point);
        return mark;
    }

    @Test
    void aWaypointPastTheMostIsRefusedAndASameNamedOneIsMovedInItsSpot() {
        Waypoints two = Waypoints.NONE.put(at("home", 1), 2).after().put(at("rock", 2), 2).after();
        Waypoints.Change third = two.put(at("third", 3), 2);
        assertEquals(Waypoints.Result.FULL, third.result(), "a third past two is refused");
        assertSame(two, third.after(), "and nothing is dropped for it");
        Waypoints moved = two.put(at("HOME", 9), 2).after();
        assertEquals(List.of("HOME", "rock"), names(moved), "a waypoint of the same name keeps its spot, at the full list too");
        assertEquals(9.0, moved.named("home").orElseThrow().at().x, 1e-9);
        assertEquals(Waypoints.Result.UNNAMED, two.put(at(" § ", 4), 32).result(), "a name with nothing left once clean is refused");
    }

    @Test
    void renameRecolourShowAndRemoveChangeOneWaypointAndRefuseWhatTheyCannot() {
        Waypoints list = Waypoints.NONE.put(at("Home", 1), 32).after().put(at("Rock", 2), 32).after();
        assertEquals(Waypoints.Result.NAME_TAKEN, list.renamed("Home", "rock").result(), "a rename onto another waypoint's name is refused");
        assertEquals(Waypoints.Result.UNNAMED, list.renamed("Home", "§").result());
        assertEquals(Waypoints.Result.NONE_NAMED, list.renamed("Nowhere", "Base").result());
        assertEquals(List.of("HOME", "Rock"), names(list.renamed("home", "HOME").after()), "a waypoint may take its own name in another case");
        Waypoints renamed = list.renamed("home", "Base").after();
        assertEquals(List.of("Base", "Rock"), names(renamed));
        Waypoint base = renamed.changed("base", w -> w.coloured(0x12FF3456).showing(true)).after().named("Base").orElseThrow();
        assertEquals(0xFF3456, base.colour(), "a colour keeps only its red, green and blue");
        assertTrue(base.shown());
        assertEquals(Waypoints.Result.NONE_NAMED, renamed.without("Home").result());
        assertEquals(List.of("Rock"), names(renamed.without("BASE").after()));
    }

    @Test
    void aSaveRoundTripsAndKeepsAWaypointItCannotReadAsSaved() {
        Waypoint full = new Waypoint("Far", ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "hollow")),
                new Vec3(1, 2, 3), 0xABCDEF, true, ResourceLocation.fromNamespaceAndPath("gone_mod", "beacon"));
        HudMarks marks = HudMarks.NONE.withWaypoints(Waypoints.NONE.put(full, 32).after());
        CompoundTag saved = (CompoundTag) HudMarks.CODEC.encodeStart(NbtOps.INSTANCE, marks).getOrThrow();
        assertEquals(marks, HudMarks.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow(), "a round trip, a gone mod's dimension and source kept");
        saved.getList("waypoints", Tag.TAG_COMPOUND).add(new CompoundTag());
        HudMarks read = HudMarks.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(full), read.waypoints().list(), "an unreadable waypoint costs the others nothing");
        assertEquals(1, read.waypoints().unread().size(), "and is kept as saved");
        Tag again = HudMarks.CODEC.encodeStart(NbtOps.INSTANCE, read.withWaypoints(read.waypoints().cleared())).getOrThrow();
        assertEquals(1, ((CompoundTag) again).getList("waypoints", Tag.TAG_COMPOUND).size(), "a clear wrote back the unreadable one alone");
        assertEquals(HudMarks.NONE, HudMarks.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow(), "a save before the waypoints reads as none");
    }

    @Test
    void theOwnerIsSentTheWaypointsThatCanBeReadAndNeverTheUnread() {
        Waypoints list = new Waypoints(List.of(at("Home", 1), new Waypoint("Rock", SPACE, Vec3.ZERO, 0x112233, true, Waypoint.PLAYER)),
                List.of(StringTag.valueOf("odd")));
        HudMarks marks = HudMarks.NONE.withWaypoints(list);
        ByteBuf buf = Unpooled.buffer();
        HudMarks.STREAM_CODEC.encode(buf, marks);
        HudMarks sent = HudMarks.STREAM_CODEC.decode(buf);
        assertEquals(list.list(), sent.waypoints().list());
        assertTrue(sent.waypoints().unread().isEmpty(), "an unread waypoint was sent");
        List<Waypoint> many = new ArrayList<>();
        for (int i = 0; i < Waypoints.MOST_SENT + 5; i++) {
            many.add(at("W" + i, i));
        }
        ByteBuf big = Unpooled.buffer();
        HudMarks.STREAM_CODEC.encode(big, HudMarks.NONE.withWaypoints(new Waypoints(many, List.of())));
        assertEquals(Waypoints.MOST_SENT, HudMarks.STREAM_CODEC.decode(big).waypoints().size(), "a list past the most sent is sent cut, never failing");
    }

    /**
     * A {@code jump_places} compound from a save before the one list: its marks read as waypoints, with no colour given, hidden on the HUD
     * and made by the player; one that can't be read is kept as saved; joined to the waypoints, every one is there by name and point, a
     * clash of names taking "(2)"; once joined, the compound written again holds no marks, so a second load joins none.
     */
    @Test
    void oldJumpMarksJoinTheWaypointsOnceEveryOneKept() {
        CompoundTag old = new CompoundTag();
        ListTag marks = new ListTag();
        marks.add(oldMark("Home", 100));
        marks.add(oldMark("Far", 200_000_000));
        CompoundTag broken = new CompoundTag();
        broken.putString("name", "Broken");
        marks.add(broken);
        old.put("marks", marks);
        CompoundTag known = new CompoundTag();
        known.putString("kind", "void_reclaimer:relay");
        known.putUUID("id", UUID.randomUUID());
        known.putString("dimension", "void_reclaimer:deep_space");
        ListTag seen = new ListTag();
        seen.add(net.minecraft.nbt.DoubleTag.valueOf(0));
        seen.add(net.minecraft.nbt.DoubleTag.valueOf(0));
        seen.add(net.minecraft.nbt.DoubleTag.valueOf(0));
        known.put("last_seen", seen);
        ListTag knownList = new ListTag();
        knownList.add(known);
        old.put("known", knownList);

        JumpPlaces places = JumpPlaces.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        assertTrue(places.hasOldMarks());
        assertEquals(List.of("Home", "Far"), places.oldMarks().stream().map(Waypoint::name).toList());
        assertEquals(1, places.unreadOldMarks().size(), "the mark with no point is kept as saved");
        Waypoint home = places.oldMarks().get(0);
        assertEquals(new Vec3(100, 5, -7), home.at());
        assertEquals(SPACE, home.dimension());
        assertEquals(Waypoint.DEFAULT_COLOUR, home.colour());
        assertFalse(home.shown(), "an old mark is not drawn on the HUD until the player says so: it never was");
        assertEquals(Waypoint.PLAYER, home.source());

        Waypoints already = Waypoints.NONE.put(at("home", 1), 32).after();
        Waypoints joined = already.joined(places.oldMarks(), places.unreadOldMarks());
        assertEquals(List.of("home", "Home (2)", "Far"), names(joined), "every mark joined after the rest, a clash of names numbered");
        assertEquals(new Vec3(100, 5, -7), joined.named("Home (2)").orElseThrow().at());
        assertEquals(new Vec3(200_000_000, 5, -7), joined.named("Far").orElseThrow().at());
        assertEquals(places.unreadOldMarks(), joined.unread(), "the unreadable mark joins the unread waypoints, as saved");
        assertSame(joined, joined.joined(List.of(), List.of()), "nothing to join changes nothing");

        Tag after = JumpPlaces.CODEC.encodeStart(NbtOps.INSTANCE, places.withoutOldMarks()).getOrThrow();
        JumpPlaces reloaded = JumpPlaces.CODEC.parse(NbtOps.INSTANCE, after).getOrThrow();
        assertFalse(reloaded.hasOldMarks(), "a converted save still holds marks, so they would join twice: " + after);
        assertEquals(places.known(), reloaded.known(), "the known places stayed through the conversion");
        Tag unconverted = JumpPlaces.CODEC.encodeStart(NbtOps.INSTANCE, places).getOrThrow();
        assertEquals(3, ((CompoundTag) unconverted).getList("marks", Tag.TAG_COMPOUND).size(), "old marks not yet joined are written back, the unreadable too");
    }

    @Test
    void onlyThePlayersOwnWaypointsAreJumpMarks() {
        Waypoint computer = new Waypoint("Probe", SPACE, new Vec3(5, 0, 0), 0, true, ResourceLocation.fromNamespaceAndPath("computercraft", "computer"));
        Waypoints list = new Waypoints(List.of(at("Home", 1), computer, at("Rock", 2)), List.of());
        assertEquals(List.of("Home", "Rock"), list.jumpMarks().stream().map(Waypoint::name).toList(), "a computer's waypoint is a jump place");
    }

    @Test
    void aClashOfNamesAtTheLongestStillFitsItsNumber() {
        String longest = "x".repeat(Waypoint.LONGEST_NAME);
        Waypoints joined = Waypoints.NONE.put(at(longest, 1), 32).after().joined(List.of(at(longest, 2), at(longest, 3)), List.of());
        assertEquals(3, joined.size(), "a mark was lost to a name clash");
        assertEquals(List.of(longest, "x".repeat(Waypoint.LONGEST_NAME - 4) + " (2)", "x".repeat(Waypoint.LONGEST_NAME - 4) + " (3)"), names(joined));
    }
}
