package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LinkStateTest {
    private static final LinkState.Place PLACE = new LinkState.Place(Level.END, new Vec3(1.5, 80, -2.5), 90f, -10f);
    private static final UUID SHELL = new UUID(1L, 2L);

    private static CompoundTag body(int marker) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("marker", marker);
        return tag;
    }

    private static LinkState throughASave(LinkState state) {
        Tag saved = LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        return LinkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    /** A seat aboard a ship through the Atmospheric Portal carries the body to the other level; a carry by position alone keeps the level. */
    @Test
    void aCarryToAnotherLevelMovesTheBodyThere() {
        LinkState.Link link = new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(new UUID(7L, 8L)), 1234L, true, 55L);
        LinkState.Link carried = link.carriedTo(Level.OVERWORLD, new Vec3(4, 5, 6));
        assertEquals(new LinkState.Place(Level.OVERWORLD, new Vec3(4, 5, 6), PLACE.yaw(), PLACE.pitch()), carried.from(),
                "the carry did not take the body to the other level, facing as it was");
        assertEquals(link.seat(), carried.seat());
        assertEquals(link.since(), carried.since());
        assertEquals(link.seatEnd(), carried.seatEnd());
        assertTrue(carried.shielded());
        assertEquals(PLACE.dimension(), link.carriedTo(new Vec3(4, 5, 6)).from().dimension(), "a carry by position changed the level");
    }

    @Test
    void nobodyIsLinkedAtFirst() {
        assertFalse(LinkState.NONE.linked());
        assertEquals(LinkState.NONE, throughASave(LinkState.NONE));
    }

    @Test
    void aLinkAndItsMainBodyComeBackFromASave() {
        LinkState state = LinkState.NONE.withLink(new LinkState.Link(SHELL, 7L, body(1), PLACE));
        assertTrue(state.linked());
        assertEquals(state, throughASave(state));
    }

    @Test
    void aLinkKeepsItsSeatThroughASaveAndOlderLinksHaveNone() {
        UUID seat = new UUID(7L, 8L);
        LinkState state = LinkState.NONE.withLink(new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(seat)));
        assertEquals(Optional.of(seat), throughASave(state).link().orElseThrow().seat());
        LinkState old = LinkState.NONE.withLink(new LinkState.Link(SHELL, 1L, body(1), PLACE));
        assertTrue(throughASave(old).link().orElseThrow().seat().isEmpty());
    }

    @Test
    void aLinkKeepsWhenItBeganThroughASave() {
        LinkState state = LinkState.NONE.withLink(new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.empty(), 1234L));
        assertEquals(1234L, throughASave(state).link().orElseThrow().since());
    }

    @Test
    void aLinkKeepsWhenItsSeatWentThroughASaveAndASaveFromBeforeHasNone() {
        LinkState.Link link = new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(new UUID(7L, 8L)), 1234L).withSeatEnd(2345L);
        LinkState state = LinkState.NONE.withLink(link);
        assertEquals(2345L, throughASave(state).link().orElseThrow().seatEnd());
        CompoundTag old = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        assertTrue(old.getCompound("link").contains("seat_end"), "the field is written");
        old.getCompound("link").remove("seat_end");
        assertEquals(0L, LinkState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().link().orElseThrow().seatEnd(), "a player file from before: the seat stands");
        assertEquals(0L, new LinkState.Link(SHELL, 1L, body(1), PLACE).seatEnd(), "a new link has lost nothing");
        assertEquals(0L, link.carriedTo(new Vec3(1, 2, 3)).withShielded(true).withSeatEnd(0L).seatEnd());
        assertEquals(2345L, link.carriedTo(new Vec3(1, 2, 3)).withShielded(true).seatEnd(), "a carry or a shield change keeps the loss");
    }

    @Test
    void anOldCopyOnTheListComesBackFromASave() {
        LinkState state = LinkState.NONE.withKnown(new LinkState.KnownShell(SHELL, 3L, PLACE, false, false, Optional.of(PLACE), true));
        assertEquals(state, throughASave(state));
    }

    @Test
    void aShellThatPassesTheSignalOnSaysSoThroughASaveAndASaveFromBeforeSaysNot() {
        LinkState.KnownShell scout = new LinkState.KnownShell(SHELL, 3L, PLACE, false, false).withRelays(true);
        assertTrue(scout.relays());
        LinkState state = LinkState.NONE.withKnown(scout);
        assertEquals(state, throughASave(state));
        CompoundTag old = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        CompoundTag entry = old.getList("shells", Tag.TAG_COMPOUND).getCompound(0);
        assertTrue(entry.getBoolean("relays"), "the field is written");
        entry.remove("relays");
        assertFalse(LinkState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().shells().get(0).relays(), "a player file from before: no shell passes it on");
        entry.putString("relays", "yes");
        java.util.List<LinkState.KnownShell> read = LinkState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().shells();
        assertEquals(1, read.size(), "a bad mark cost the entry");
        assertFalse(read.get(0).relays(), "a bad mark reads as none");
        assertTrue(scout.withOldCopy(Optional.of(PLACE)).withMissing(true).relays(), "an old copy's note keeps the mark");
        assertFalse(new LinkState.KnownShell(SHELL, 3L, PLACE, true, false).withRelays(true).relays(), "a wreck passes nothing on");
        assertFalse(scout.destroyed().relays(), "a shell that is gone passes nothing on");
        assertFalse(new LinkState.KnownShell(SHELL, 3L, PLACE, false, false, Optional.of(PLACE), true).relays(), "an entry made without it has none");
    }

    /**
     * L76: a dock keeps the frame's own tether and effects through a save, one of a mod that has gone among them, as saved; a dock saved
     * before they were kept reads as keeping none, and a tether that can't be read costs the tether alone.
     */
    @Test
    void aDockKeepsTheFramesTetherAndEffectsThroughASaveAndADockFromBeforeHasNone() {
        TetherData tether = TetherData.NONE.withClip(GlobalPos.of(Level.END, new BlockPos(4, 70, -9))).withTeleportReadyAt(1_234L);
        CompoundTag speed = new CompoundTag();
        speed.putString("id", "minecraft:speed");
        speed.putInt("duration", 600);
        CompoundTag gone = new CompoundTag();
        gone.putString("id", "gone_mod:glow");
        gone.putInt("duration", 40);
        LinkState.Dock dock = new LinkState.Dock(SHELL, 3L, 12f, 40f, tether, List.of(speed, gone));
        speed.putInt("duration", 1);
        assertEquals(600, dock.frameEffects().get(0).getInt("duration"), "the dock holds its own copy of the effects");
        dock.frameEffects().get(0).putInt("duration", 2);
        assertEquals(600, dock.frameEffects().get(0).getInt("duration"), "the dock hands out a copy of the effects");

        LinkState.Dock read = throughASave(LinkState.NONE.withDock(dock)).docks().get(0);
        assertEquals(dock, read);
        assertEquals(tether, read.frameTether());
        assertEquals(List.of("minecraft:speed", "gone_mod:glow"), read.frameEffects().stream().map(effect -> effect.getString("id")).toList());

        CompoundTag old = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, LinkState.NONE.withDock(dock)).getOrThrow();
        old.getList("docks", Tag.TAG_COMPOUND).getCompound(0).remove("frame_tether");
        old.getList("docks", Tag.TAG_COMPOUND).getCompound(0).remove("frame_effects");
        LinkState.Dock before = LinkState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().docks().get(0);
        assertEquals(new LinkState.Dock(SHELL, 3L, 12f, 40f), before, "a dock from before keeps no tether and no effects, and the rest as it was");

        CompoundTag bad = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, LinkState.NONE.withDock(dock)).getOrThrow();
        bad.getList("docks", Tag.TAG_COMPOUND).getCompound(0).putString("frame_tether", "not a tether");
        LinkState.Dock lenient = LinkState.CODEC.parse(NbtOps.INSTANCE, bad).getOrThrow().docks().get(0);
        assertEquals(TetherData.NONE, lenient.frameTether());
        assertEquals(40f, lenient.frameEnergy(), "a tether that can't be read costs the tether alone");
        assertEquals(2, lenient.frameEffects().size(), "a tether that can't be read costs the tether alone");
    }

    @Test
    void oneBadEntryCostsOnlyThatEntry() {
        LinkState.KnownShell good = new LinkState.KnownShell(SHELL, 3L, PLACE, false, false);
        CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, LinkState.NONE.withKnown(good)).getOrThrow();
        saved.getList("shells", Tag.TAG_COMPOUND).add(0, new CompoundTag());
        assertEquals(java.util.List.of(good), LinkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().shells());
    }

    @Test
    void theShellListComesBackFromASave() {
        LinkState.KnownShell idle = new LinkState.KnownShell(SHELL, 3L, PLACE, false, false);
        LinkState.KnownShell wreck = new LinkState.KnownShell(new UUID(3L, 4L), 1L, PLACE, true, true);
        LinkState state = LinkState.NONE.withKnown(idle).withKnown(wreck);
        assertEquals(state, throughASave(state));
        assertEquals(java.util.List.of(idle, wreck), state.shells());
    }

    @Test
    void aSaveFromBeforeTheListReadsAsNoShells() {
        CompoundTag old = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, LinkState.NONE).getOrThrow();
        old.remove("shells");
        assertEquals(LinkState.NONE, LinkState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow());
    }

    @Test
    void aShellHasOneEntryAndKeepsItsPlaceInTheList() {
        UUID other = new UUID(3L, 4L);
        LinkState state = LinkState.NONE
                .withKnown(new LinkState.KnownShell(SHELL, 1L, PLACE, false, false))
                .withKnown(new LinkState.KnownShell(other, 1L, PLACE, false, false))
                .withKnown(new LinkState.KnownShell(SHELL, 2L, PLACE, true, false));
        assertEquals(2, state.shells().size());
        assertEquals(SHELL, state.shells().get(0).shell());
        assertEquals(2L, state.known(SHELL).orElseThrow().epoch());
        assertTrue(state.known(SHELL).orElseThrow().wrecked());
        assertTrue(state.known(new UUID(9L, 9L)).isEmpty());
    }

    private static LinkState.KnownShell parked(int id) {
        return new LinkState.KnownShell(new UUID(77L, id), 1L, PLACE, false, false);
    }

    /** The numbers the pickers show of the bodies still there, as "id:number". */
    private static String numbered(LinkState state) {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < state.shells().size(); i++) {
            if (!state.shells().get(i).gone()) {
                all.append(all.isEmpty() ? "" : " ").append(state.shells().get(i).shell().getLeastSignificantBits()).append(':').append(state.numbers().get(i));
            }
        }
        return all.toString();
    }

    /** Each climb makes a new id for the body left, which takes the number of the one entered; the third body's stays, and none goes up. */
    @Test
    void aClimbGivesTheBodyLeftTheNumberOfTheOneEntered() {
        LinkState state = LinkState.NONE.withKnown(parked(1)).withKnown(parked(2)).withKnown(parked(3));
        assertEquals("1:1 2:2 3:3", numbered(state));
        state = state.withClimb(parked(2), parked(4));
        assertEquals("1:1 4:2 3:3", numbered(state));
        state = state.withClimb(parked(4), parked(5));
        assertEquals("1:1 5:2 3:3", numbered(state));
        assertTrue(state.known(new UUID(77L, 2)).orElseThrow().gone() && state.known(new UUID(77L, 4)).orElseThrow().climbed(), "a row a crash's copy is told by went: " + state.shells());
        assertEquals("1:1 5:2 3:3", numbered(throughASave(state)));
        assertEquals("1:1 5:2 3:3 6:4", numbered(state.withKnown(parked(6))), "a new body after the climbs");
    }

    /** A body that was destroyed keeps its number to itself, so a new one never takes the name of a lost one; so do rows from before the field. */
    @Test
    void aDestroyedBodysNumberIsNotUsedAgain() {
        LinkState state = LinkState.NONE.withKnown(parked(1)).withKnown(parked(1).destroyed()).withKnown(parked(2));
        assertEquals("2:2", numbered(state));
        assertFalse(throughASave(state).shells().get(0).climbed());
    }

    @Test
    void theBodyLeftIsFoundByTheOneEntered() {
        LinkState state = LinkState.NONE.withKnown(parked(1)).withKnown(parked(2)).withClimb(parked(1), parked(4));
        assertEquals(Optional.of(new UUID(77L, 4)), state.leftFor(new UUID(77L, 1)));
        assertEquals(Optional.empty(), state.leftFor(new UUID(77L, 2)), "one nobody climbed into");
        // One the list did not have yet, as an old save's: it goes at the end.
        assertEquals("4:1 2:2 9:3", numbered(state.withClimb(parked(8), parked(9))));
    }

    @Test
    void theShellListStaysThroughEveryOtherChange() {
        LinkState known = LinkState.NONE.withKnown(new LinkState.KnownShell(SHELL, 1L, PLACE, false, false));
        LinkState.Outbox outbox = new LinkState.Outbox(SHELL, 1L, body(2), PLACE, false);
        LinkState changed = known.withLink(new LinkState.Link(SHELL, 2L, body(1), PLACE)).withOutbox(outbox).withoutOutbox(SHELL).withoutLink();
        assertEquals(known, changed);
    }

    @Test
    void outboxesComeBackFromASaveBesideALink() {
        LinkState state = LinkState.NONE
                .withLink(new LinkState.Link(SHELL, 7L, body(1), PLACE))
                .withOutbox(new LinkState.Outbox(new UUID(3L, 4L), 2L, body(2), PLACE, false))
                .withOutbox(new LinkState.Outbox(new UUID(5L, 6L), 1L, body(3), PLACE, true));
        assertEquals(state, throughASave(state));
    }

    @Test
    void endingALinkLeavesTheOutboxesAndTheOtherWayRound() {
        LinkState.Link link = new LinkState.Link(SHELL, 7L, body(1), PLACE);
        LinkState.Outbox outbox = new LinkState.Outbox(SHELL, 8L, body(2), PLACE, false);
        LinkState both = LinkState.NONE.withLink(link).withOutbox(outbox);
        assertEquals(Optional.of(outbox), both.withoutLink().outbox(SHELL));
        assertEquals(Optional.of(link), both.withoutOutbox(SHELL).link());
    }

    /** Waking two shells before either reaches the disk must not lose the first. */
    @Test
    void eachShellHasItsOwnOutbox() {
        UUID other = new UUID(3L, 4L);
        LinkState state = LinkState.NONE
                .withOutbox(new LinkState.Outbox(SHELL, 1L, body(1), PLACE, false))
                .withOutbox(new LinkState.Outbox(other, 1L, body(2), PLACE, false));
        assertEquals(2, state.outboxes().size());
        assertTrue(state.withoutOutbox(SHELL).outbox(SHELL).isEmpty());
        assertTrue(state.withoutOutbox(SHELL).outbox(other).isPresent());
    }

    @Test
    void aNewerCopyOfAShellReplacesTheOlder() {
        LinkState state = LinkState.NONE
                .withOutbox(new LinkState.Outbox(SHELL, 1L, body(1), PLACE, false))
                .withOutbox(new LinkState.Outbox(SHELL, 2L, body(2), PLACE, false));
        assertEquals(1, state.outboxes().size());
        assertEquals(2L, state.outbox(SHELL).orElseThrow().epoch());
    }

    @Test
    void aSaveFromBeforeThisExistedReadsAsNotLinked() {
        assertEquals(LinkState.NONE, LinkState.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow());
    }

    @Test
    void aDroneRowComesBackFromASaveAndARowFromBeforeIsAShell() {
        UUID drone = new UUID(5L, 6L);
        LinkState state = LinkState.NONE.withKnown(new LinkState.KnownShell(SHELL, 3L, PLACE, false, false)).withKnown(LinkState.KnownShell.drone(drone, 0L, PLACE));
        LinkState back = throughASave(state);
        assertEquals(state, back);
        assertTrue(back.known(drone).orElseThrow().drone(), "the drone row lost its mark");
        assertFalse(back.known(SHELL).orElseThrow().drone(), "a shell came back as a drone");
        CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        net.minecraft.nbt.ListTag rows = saved.getList("shells", Tag.TAG_COMPOUND);
        assertTrue(rows.getCompound(1).getBoolean("drone"), "the field is written");
        rows.getCompound(1).remove("drone");
        assertFalse(LinkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().known(drone).orElseThrow().drone(), "a row from before the field reads as a shell");
    }

    @Test
    void aDroneRowStartsWithNoLinkNeverPassesTheSignalOnAndComesOffAlone() {
        UUID drone = new UUID(5L, 6L);
        LinkState.KnownShell row = LinkState.KnownShell.drone(drone, 0L, PLACE);
        assertEquals(0L, row.epoch());
        assertFalse(row.wrecked() || row.gone() || row.missing() || row.oldCopy().isPresent());
        assertFalse(row.withRelays(true).relays(), "a drone never passes the signal on");
        assertTrue(row.withOldCopy(Optional.of(PLACE)).withMissing(true).withRelays(true).drone(), "a change lost the drone mark");
        LinkState state = LinkState.NONE.withKnown(new LinkState.KnownShell(SHELL, 3L, PLACE, false, false)).withKnown(row);
        LinkState without = state.withoutKnown(drone);
        assertTrue(without.known(drone).isEmpty(), "the drone's row stayed");
        assertEquals(state.known(SHELL), without.known(SHELL), "the shell's entry went with it");
    }

    @Test
    void aDronesTagRidesInTheLinkAndTheOutboxAndASaveFromBeforeHasNone() {
        UUID drone = new UUID(5L, 6L);
        LinkState.Link link = new LinkState.Link(drone, 2L, body(1), PLACE, Optional.empty(), 0L, false, 0L, Optional.of(body(9)));
        LinkState.Outbox outbox = new LinkState.Outbox(drone, 2L, body(2), PLACE, false, false, Optional.of(body(8)));
        LinkState state = LinkState.NONE.withLink(link).withOutbox(outbox).withKnown(LinkState.KnownShell.drone(drone, 2L, PLACE));
        LinkState back = throughASave(state);
        assertEquals(state, back);
        assertEquals(Optional.of(body(9)), back.link().orElseThrow().drone());
        assertTrue(back.link().orElseThrow().flyingADrone());
        assertEquals(Optional.of(body(8)), back.outbox(drone).orElseThrow().drone());
        assertEquals(2L, back.known(drone).orElseThrow().epoch(), "a drone row lost its link number");
        assertEquals(link.drone(), link.carriedTo(Vec3.ZERO).withShielded(true).withSeatEnd(5L).drone(), "a change to the link lost the drone");
        assertEquals(outbox.drone(), outbox.seenInASave(Vec3.ZERO).drone(), "a save lost the drone's tag");
        assertTrue(link.withShell(SHELL, 3L, link.home(), Optional.empty()).drone().isEmpty(), "a hop to a shell took the drone's tag along");
        LinkState.Link hopped = link.withShell(new UUID(7L, 8L), 3L, body(4), Optional.of(body(7)));
        assertEquals(Optional.of(body(7)), hopped.drone(), "a hop to a drone lost its tag");
        assertEquals(body(4), hopped.home(), "a hop lost the main body it was given (with a drone body's other things)");
        assertEquals(link.from(), hopped.from(), "a hop moved the seat's side of the link");
        CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        saved.getCompound("link").remove("drone");
        saved.getList("outboxes", Tag.TAG_COMPOUND).getCompound(0).remove("drone");
        LinkState old = LinkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertTrue(old.link().orElseThrow().drone().isEmpty() && !old.link().orElseThrow().flyingADrone(), "a link from before the field flies a drone");
        assertTrue(old.outbox(drone).orElseThrow().drone().isEmpty(), "an outbox from before the field holds a drone");
        assertTrue(new LinkState.Link(SHELL, 1L, body(1), PLACE).drone().isEmpty() && new LinkState.Outbox(SHELL, 1L, body(1), PLACE, false).drone().isEmpty());
    }

    @Test
    void aBodyLeftOnAShipKeepsItsShipAndSpotThroughASaveAndEveryChangeAndASaveFromBeforeHasNone() {
        UUID seat = new UUID(7L, 8L);
        LinkState.Aboard aboard = new LinkState.Aboard(new UUID(3L, 4L), new Vec3(2.5, 1.0, -0.5));
        LinkState.Link link = new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(seat), 1234L).withAboard(Optional.of(aboard));
        LinkState state = LinkState.NONE.withLink(link);
        LinkState back = throughASave(state);
        assertEquals(state, back);
        assertEquals(Optional.of(aboard), back.link().orElseThrow().aboard());
        LinkState.Link changed = link.carriedTo(new Vec3(1, 2, 3)).withShielded(true).withSeatEnd(5L).withShell(new UUID(9L, 9L), 2L, body(2), Optional.empty());
        assertEquals(Optional.of(aboard), changed.aboard(), "a carry, a shield change, a seat's loss or a hop lost the ship the body rides");
        assertEquals(new Vec3(1, 2, 3), link.carriedTo(new Vec3(1, 2, 3)).from().position(), "a carry did not move the body");
        assertTrue(link.withAboard(Optional.empty()).aboard().isEmpty());
        CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        assertTrue(saved.getCompound("link").contains("aboard"), "the field is written");
        saved.getCompound("link").remove("aboard");
        LinkState.Link old = LinkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().link().orElseThrow();
        assertTrue(old.aboard().isEmpty(), "a link from before the field rides a ship");
        assertEquals(link.withAboard(Optional.empty()), old, "a link from before the field lost something else");
        assertTrue(new LinkState.Link(SHELL, 1L, body(1), PLACE).aboard().isEmpty(), "a new link rides a ship");
    }

    /** The reach of a short-range Uplink's link, through a save and every change; one from before the field is a seat's (empty). */
    @Test
    void aShortReachStaysWithItsLinkThroughASaveAndEveryChange() {
        LinkState.Link link = new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(new UUID(7L, 8L)), 1234L).withReach(Optional.of(64.0));
        LinkState state = LinkState.NONE.withLink(link);
        assertEquals(state, throughASave(state));
        LinkState.Aboard aboard = new LinkState.Aboard(new UUID(3L, 4L), new Vec3(2.5, 1.0, -0.5));
        LinkState.Link changed = link.carriedTo(new Vec3(1, 2, 3)).withShielded(true).withSeatEnd(5L).withHome(body(3)).withAboard(Optional.of(aboard))
                .withShell(new UUID(9L, 9L), 2L, body(2), Optional.empty());
        assertEquals(Optional.of(64.0), changed.reach(), "a carry, a shield change, a seat's loss, a new home, a ship or a hop lost the reach");
        CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        assertTrue(saved.getCompound("link").contains("reach"), "the field is written");
        saved.getCompound("link").remove("reach");
        assertEquals(link.withReach(Optional.empty()), LinkState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().link().orElseThrow());
    }

    /** A reach that can't be read costs only the reach: the link, which holds the main body, still loads. */
    @Test
    void aReachThatCantBeReadLeavesTheLinkWhole() {
        LinkState.Link link = new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(new UUID(7L, 8L)), 1234L).withReach(Optional.of(64.0));
        for (net.minecraft.nbt.Tag bad : java.util.List.of(net.minecraft.nbt.StringTag.valueOf("far"), net.minecraft.nbt.DoubleTag.valueOf(-1.0))) {
            CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, LinkState.NONE.withLink(link)).getOrThrow();
            saved.getCompound("link").put("reach", bad);
            LinkState back = LinkState.CODEC.parse(NbtOps.INSTANCE, saved).result().orElse(LinkState.NONE);
            assertEquals(Optional.of(link.withReach(Optional.empty())), back.link(), "a reach of " + bad + " lost the link");
        }
    }

    /** A ship and spot that can't be read cost only the ride: the link, which holds the main body, still loads. */
    @Test
    void aShipAndSpotThatCantBeReadLeaveTheLinkWhole() {
        LinkState.Link link = new LinkState.Link(SHELL, 1L, body(1), PLACE, Optional.of(new UUID(7L, 8L)), 1234L)
                .withAboard(Optional.of(new LinkState.Aboard(new UUID(3L, 4L), new Vec3(2.5, 1.0, -0.5))));
        CompoundTag saved = (CompoundTag) LinkState.CODEC.encodeStart(NbtOps.INSTANCE, LinkState.NONE.withLink(link)).getOrThrow();
        saved.getCompound("link").putString("aboard", "not a ship");
        LinkState back = LinkState.CODEC.parse(NbtOps.INSTANCE, saved).result().orElse(LinkState.NONE);
        assertEquals(Optional.of(link.withAboard(Optional.empty())), back.link(), "a ship and spot that can't be read lost the link");
    }

    /** The facing goes through a save; one from before the field is empty, and one that can't be read costs only the facing. */
    @Test
    void theFacingGoesThroughASaveAndAnOldOrBadOneIsEmpty() {
        LinkState.Aboard aboard = new LinkState.Aboard(new UUID(3L, 4L), new Vec3(2.5, 1.0, -0.5), Optional.of(new Vec3(0.0, 0.0, 1.0)));
        CompoundTag saved = (CompoundTag) LinkState.Aboard.CODEC.encodeStart(NbtOps.INSTANCE, aboard).getOrThrow();
        assertEquals(aboard, LinkState.Aboard.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        CompoundTag old = saved.copy();
        old.remove("facing");
        assertEquals(new LinkState.Aboard(aboard.ship(), aboard.local()), LinkState.Aboard.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow(),
                "a save from before the field");
        CompoundTag bad = saved.copy();
        bad.putString("facing", "not a facing");
        assertEquals(new LinkState.Aboard(aboard.ship(), aboard.local()), LinkState.Aboard.CODEC.parse(NbtOps.INSTANCE, bad).getOrThrow(),
                "a facing that can't be read lost the ship or the spot");
    }

    @Test
    void aTurningCarryMovesAndTurnsTheBodyAndKeepsTheRest() {
        LinkState.Place place = new LinkState.Place(net.minecraft.world.level.Level.OVERWORLD, new Vec3(1, 2, 3), 10f, 5f);
        LinkState.Link link = new LinkState.Link(new UUID(1L, 2L), 1L, new CompoundTag(), place, Optional.of(new UUID(7L, 8L)), 99L)
                .withAboard(Optional.of(new LinkState.Aboard(new UUID(3L, 4L), Vec3.ZERO)));
        LinkState.Link carried = link.carriedTo(place.dimension(), new Vec3(4, 5, 6), -80f, 7f);
        assertEquals(new LinkState.Place(place.dimension(), new Vec3(4, 5, 6), -80f, 7f), carried.from());
        assertEquals(link.aboard(), carried.aboard());
        assertEquals(link.seat(), carried.seat());
        assertEquals(link.since(), carried.since());
    }
}
