package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.NoticePayload;
import com.voidreclaimer.station.AnchorMissed;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAnchorMenu;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Station Anchor's screen and its warnings (Station Anchor A2, part three; the owner's answers of 2026-11-05). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnchorScreenGameTests {
    private AnchorScreenGameTests() {}

    private static final String WARNINGS = "toast.void_reclaimer.station_anchor.";

    /** The Anchor's warnings among {@code sent}, by the end of their keys: "low" or "empty". */
    private static List<String> warnings(List<CustomPacketPayload> sent) {
        return sent.stream().map(payload -> ((NoticePayload) payload).body().getContents())
                .filter(contents -> contents instanceof TranslatableContents told && told.getKey().startsWith(WARNINGS))
                .map(contents -> ((TranslatableContents) contents).getKey().substring(WARNINGS.length())).toList();
    }

    /**
     * The time left the first low warning among {@code sent} says, as its lang key's end and amount ("minutes 2"), or what it carries
     * in its place (a bare number of seconds was the old warning).
     */
    public static String lowTime(List<CustomPacketPayload> sent) {
        return sent.stream().map(payload -> ((NoticePayload) payload).body().getContents())
                .filter(contents -> contents instanceof TranslatableContents told && told.getKey().equals(WARNINGS + "low"))
                .map(contents -> {
                    Object time = ((TranslatableContents) contents).getArgs()[1];
                    return time instanceof net.minecraft.network.chat.Component said && said.getContents() instanceof TranslatableContents unit
                            && unit.getKey().startsWith(WARNINGS) ? unit.getKey().substring(WARNINGS.length()) + " " + unit.getArgs()[0] : String.valueOf(time);
                }).findFirst().orElse("none");
    }

    /** Sets the reserve as a save would have left it: nothing outside the block entity can take charge out. */
    public static void setReserve(ServerLevel space, StationAnchorBlockEntity anchor, int energy) {
        CompoundTag saved = anchor.saveWithFullMetadata(space.registryAccess());
        saved.putInt("energy", energy);
        anchor.loadWithComponents(saved, space.registryAccess());
    }

    /**
     * A charged Anchor aboard a station: its screen's numbers are the reserve, the capacity, the upkeep and what it is doing, and the
     * screen's switch lets the station go and takes hold again. Its owner hears nothing while the reserve is full, one line when it
     * falls under the low share, one when it runs out, nothing more when a trickle of charge runs out again, and the low line again
     * only after the reserve has been back above the share. The client is told the state for the goggles, and never the chest.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_screen")
    public static void theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6_000, 230, 0);
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 4.5, pos.getY() + 4, pos.getZ() + 0.5);
            anchor.setOwner(owner.getUUID());
            int capacity = anchor.energyCapacity();
            int lowLine = (int) (Config.ANCHOR_LOW_RESERVE.get() * capacity);
            anchor.energy().receiveEnergy(capacity, false);
            List<CustomPacketPayload> sent = TestPlayers.record(owner, NoticePayload.TYPE);
            Runnable end = () -> {
                TestPlayers.stopRecording(owner);
                TestPlayers.remove(owner);
                deck.remove(space);
            };
            helper.runAfterDelay(5, () -> {
                owner.openMenu(anchor);
                boolean opened = owner.containerMenu instanceof StationAnchorMenu;
                String screen = "not opened";
                boolean numbers = false;
                boolean switched = false;
                if (opened) {
                    StationAnchorMenu menu = (StationAnchorMenu) owner.containerMenu;
                    screen = menu.reserve() + " of " + menu.capacity() + " FE, " + menu.upkeep() + " a tick, state " + menu.state() + ", switch " + menu.holdSwitch()
                            + ", most blocks " + menu.maxBlocks() + ", amber under " + menu.lowShare();
                    numbers = menu.reserve() == anchor.storedEnergy() && menu.reserve() > 65_536 && menu.capacity() == capacity && menu.upkeep() == anchor.energyPerTick()
                            && menu.upkeep() > 0 && menu.state() == AnchorRules.HOLDING && menu.holdSwitch() && menu.maxBlocks() == anchor.maxBlocks()
                            && menu.lowShare() > 0.0 && Math.abs(menu.lowShare() - Config.ANCHOR_LOW_RESERVE.get()) < 0.001;
                    switched = menu.clickMenuButton(owner, StationAnchorMenu.HOLD) && !anchor.holdSwitch() && menu.state() == AnchorRules.SWITCHED_OFF && !menu.holdSwitch()
                            && !anchor.holds() && menu.clickMenuButton(owner, StationAnchorMenu.HOLD) && anchor.holdSwitch() && anchor.holds();
                    owner.closeContainer();
                }
                CompoundTag told = anchor.getUpdateTag(space.registryAccess());
                boolean client = told.getInt("anchor_state") == AnchorRules.HOLDING && told.getInt("anchor_percent") >= 99 && !told.contains("chest");
                List<String> whileFull = warnings(sent);
                if (!opened || !numbers || !switched || !client || !whileFull.isEmpty()) {
                    end.run();
                    helper.fail("the screen: " + screen + " (numbers right: " + numbers + ", the switch works: " + switched + "); the client is told " + told
                            + "; warnings while full: " + whileFull);
                    return;
                }
                setReserve(space, anchor, lowLine - 1_000);
                helper.runAfterDelay(5, () -> {
                    List<String> whenLow = warnings(sent);
                    int upkeep = anchor.energyPerTick();
                    String timeSaid = lowTime(sent);
                    // Said as the screen says it, for whatever the reserve was in the ticks the Anchor took to look.
                    java.util.Set<String> timeRight = java.util.stream.IntStream.rangeClosed(0, 5)
                            .mapToObj(ticks -> AnchorRules.secondsLeft(lowLine - 1_000 - ticks * upkeep, upkeep))
                            .map(seconds -> AnchorRules.timeUnit(seconds) + " " + AnchorRules.inUnit(seconds)).collect(java.util.stream.Collectors.toSet());
                    setReserve(space, anchor, 5);
                    helper.runAfterDelay(5, () -> {
                        List<String> whenEmpty = warnings(sent);
                        int state = anchor.state();
                        // A trickle that runs out again, twice: more than a tick's upkeep, so the Anchor holds on it for two ticks and is
                        // seen low and not empty in between (under one tick's upkeep it would be gone before the Anchor looked).
                        int trickle = anchor.energyPerTick() * 2 + 1;
                        setReserve(space, anchor, trickle);
                        helper.runAfterDelay(5, () -> {
                            setReserve(space, anchor, trickle);
                            helper.runAfterDelay(5, () -> {
                                List<String> afterTrickle = warnings(sent);
                                anchor.energy().receiveEnergy(capacity, false);
                                helper.runAfterDelay(5, () -> {
                                    setReserve(space, anchor, lowLine - 1_000);
                                    helper.runAfterDelay(5, () -> {
                                        List<String> again = warnings(sent);
                                        end.run();
                                        helper.assertTrue(whenLow.equals(List.of("low")), "under the low share the owner heard " + whenLow);
                                        helper.assertTrue(timeRight.contains(timeSaid), "the low warning said its time left as " + timeSaid + ", not one of " + timeRight);
                                        helper.assertTrue(whenEmpty.equals(List.of("low", "empty")) && state == AnchorRules.EMPTY,
                                                "with the reserve run out the owner heard " + whenEmpty + ", state " + state);
                                        helper.assertTrue(afterTrickle.equals(List.of("low", "empty")), "a trickle that ran out twice more: " + afterTrickle);
                                        helper.assertTrue(again.equals(List.of("low", "empty", "low")), "filled and low again, the owner heard " + again);
                                        helper.succeed();
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    }

    /** The lines of {@link AnchorMissed} for {@code owner} as "low" or "out", for a message. */
    /** The line of {@code debug anchor} on the away owner's line, or what stands in its place. */
    private static String awayLine(@javax.annotation.Nullable StationAnchorBlockEntity anchor) {
        return anchor == null ? "no Anchor" : anchor.debugLines().stream().filter(line -> line.startsWith("Away owner's line")).findFirst().orElse("no such line");
    }

    private static List<String> missed(ServerLevel space, java.util.UUID owner) {
        return AnchorMissed.of(space.getServer(), owner).stream().map(line -> (line.ranOut() ? "out" : "low") + " " + line.percent() + "% at "
                + line.at().pos().toShortString() + " " + line.station()).toList();
    }

    /**
     * An Anchor whose owner is away writes down what it found and the owner is told at their next login (the owner's answer to
     * {@code n1118g-anchor-offline}): nothing while the reserve is full, one line when it falls low, the same line becoming "ran out",
     * nothing again once it is charged, and then the toast at login (its station's name and "ran out") with the ledger empty after.
     * An Anchor that is broken before the owner returns takes its line back.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_screen")
    public static void anAnchorsOwnerWhoWasAwayIsToldAtLogin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7_600, 230, 0);
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
            java.util.UUID owner = java.util.UUID.randomUUID();
            java.util.UUID later = java.util.UUID.randomUUID();
            anchor.setOwner(owner);
            int capacity = anchor.energyCapacity();
            int lowLine = (int) (Config.ANCHOR_LOW_RESERVE.get() * capacity);
            setReserve(space, anchor, capacity);
            List<CustomPacketPayload> toasts = TestPlayers.record(owner, NoticePayload.TYPE);
            List<List<String>> seen = new java.util.ArrayList<>();
            List<ServerPlayer> back = new java.util.ArrayList<>();
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> setReserve(space, anchor, lowLine - 1_000))
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> setReserve(space, anchor, 5))
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> setReserve(space, anchor, capacity))
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> setReserve(space, anchor, lowLine - 1_000))
                    .thenIdle(5)
                    .thenExecute(() -> setReserve(space, anchor, 5))
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> back.add(TestPlayers.joinAs(helper, owner)))
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> {
                        TestPlayers.remove(back.get(0));
                        // Another owner, away: the Anchor is charged, then low, and broken before they return.
                        anchor.setOwner(later);
                        setReserve(space, anchor, capacity);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> setReserve(space, anchor, lowLine - 1_000))
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, later)))
                    .thenExecute(() -> space.setBlock(anchor.getBlockPos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3))
                    .thenExecute(() -> seen.add(missed(space, later)))
                    .thenExecute(() -> {
                        TestPlayers.stopRecording(owner);
                        String name = anchor.stationName();
                        deck.remove(space);
                        List<String> told = toasts.stream().map(payload -> ((NoticePayload) payload).title().getString() + ": "
                                + ((TranslatableContents) ((NoticePayload) payload).body().getContents()).getKey()).toList();
                        String facts = "seen " + seen + ", toasts at login " + told;
                        helper.assertTrue(seen.size() == 8, "the test did not look eight times: " + facts);
                        helper.assertTrue(seen.get(0).isEmpty(), "a full Anchor wrote to an absent owner: " + facts);
                        helper.assertTrue(seen.get(1).size() == 1 && seen.get(1).get(0).startsWith("low ") && seen.get(1).get(0).endsWith(name),
                                "a low Anchor did not write one line: " + facts);
                        helper.assertTrue(seen.get(2).size() == 1 && seen.get(2).get(0).startsWith("out 0% "), "a spent Anchor did not turn its line to ran out: " + facts);
                        helper.assertTrue(seen.get(3).isEmpty(), "a charged Anchor kept its line: " + facts);
                        helper.assertTrue(seen.get(4).size() == 1 && seen.get(4).get(0).startsWith("out "), "the second time it ran out it did not write: " + facts);
                        helper.assertTrue(seen.get(5).isEmpty(), "the owner's login did not take the ledger: " + facts);
                        helper.assertTrue(told.equals(List.of(name + ": " + WARNINGS + "empty_away")), "the owner was told " + told + " at login, not that it ran out: " + facts);
                        helper.assertTrue(seen.get(6).size() == 1 && seen.get(7).isEmpty(), "a broken Anchor kept its line: " + facts);
                        helper.succeed();
                    });
        });
    }

    /**
     * An Anchor that Sable moves (a station assembled, docked, split or set down: Sable copies the block and clears the old place) keeps its
     * away owner's line, and the line goes along to where it stands: a charge there takes it back, and so does a break, even one straight
     * after a move, before the copy has looked (known issue L99: the old place's removal took the line back while the copy, told already,
     * wrote nothing). {@code debug anchor} says where the line was written and whether the ledger holds it, as it goes along and back.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_screen")
    public static void anAnchorSableMovesKeepsItsAwayOwnersLine(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7_700, 230, 0);
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            ServerLevel space = helper.getLevel().getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
            java.util.UUID owner = java.util.UUID.randomUUID();
            anchor.setOwner(owner);
            int capacity = anchor.energyCapacity();
            int lowLine = (int) (Config.ANCHOR_LOW_RESERVE.get() * capacity);
            setReserve(space, anchor, capacity);
            BlockPos from = anchor.getBlockPos();
            // Along the deck, so it stays aboard: lifted off it, Sable splits it into a sub-level of its own and moves it a second time.
            BlockPos to = from.east();
            StationAnchorBlockEntity[] moved = new StationAnchorBlockEntity[1];
            List<List<String>> seen = new java.util.ArrayList<>();
            // What `debug anchor` says of the line at four of those looks (idea n1130c-debug-anchor-told-at).
            List<String> said = new java.util.ArrayList<>();
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> setReserve(space, anchor, lowLine - 1_000))
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> said.add(awayLine(anchor)))
                    .thenExecute(() -> {
                        // As a save from before the Anchor kept where its line was written: it takes it as written where it stands.
                        CompoundTag saved = anchor.saveWithFullMetadata(space.registryAccess());
                        saved.remove("told_at");
                        anchor.loadWithComponents(saved, space.registryAccess());
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        dev.ryanhcode.sable.api.SubLevelAssemblyHelper.moveBlocks(space, new dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform(
                                from, to, 0, net.minecraft.world.level.block.Rotation.NONE, space), List.of(from));
                        moved[0] = space.getBlockEntity(to) instanceof StationAnchorBlockEntity copy ? copy : null;
                        seen.add(missed(space, owner));
                        said.add(awayLine(moved[0]));
                    })
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> said.add(awayLine(moved[0])))
                    .thenExecute(() -> {
                        if (moved[0] != null) {
                            setReserve(space, moved[0], capacity);
                        }
                    })
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> said.add(awayLine(moved[0])))
                    .thenExecute(() -> {
                        if (moved[0] != null) {
                            setReserve(space, moved[0], lowLine - 1_000);
                        }
                    })
                    .thenIdle(5)
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> {
                        // Moved again and broken in the same tick: the copy has not looked, and its line is still said of where it stood.
                        dev.ryanhcode.sable.api.SubLevelAssemblyHelper.moveBlocks(space, new dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform(
                                to, to.above(), 0, net.minecraft.world.level.block.Rotation.NONE, space), List.of(to));
                        space.setBlock(to.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenExecute(() -> seen.add(missed(space, owner)))
                    .thenExecute(() -> {
                        boolean oldPlaceEmpty = space.getBlockState(from).isAir();
                        deck.remove(space);
                        String name = anchor.stationName();
                        String here = from.toShortString() + " " + name;
                        String there = to.toShortString() + " " + name;
                        String facts = "seen " + seen + " (the Anchor moved from " + from.toShortString() + " to " + to.toShortString() + ")";
                        helper.assertTrue(moved[0] != null && oldPlaceEmpty, "Sable did not move the Anchor: " + (moved[0] == null ? "no copy" : "the old place kept a block"));
                        helper.assertTrue(seen.size() == 6, "the test did not look six times: " + facts);
                        helper.assertTrue(seen.get(0).size() == 1 && seen.get(0).get(0).startsWith("low ") && seen.get(0).get(0).endsWith(here),
                                "a low Anchor did not write one line where it stood: " + facts);
                        helper.assertTrue(seen.get(1).size() == 1, "moving the Anchor took its away owner's line back: " + facts);
                        helper.assertTrue(seen.get(2).size() == 1 && seen.get(2).get(0).startsWith("low ") && seen.get(2).get(0).endsWith(there),
                                "the line did not go along to where the Anchor stands: " + facts);
                        helper.assertTrue(seen.get(3).isEmpty(), "charged where it stands now, the moved Anchor kept its line: " + facts);
                        helper.assertTrue(seen.get(4).size() == 1 && seen.get(4).get(0).endsWith(there), "low again, the moved Anchor did not write one line: " + facts);
                        helper.assertTrue(seen.get(5).isEmpty(), "an Anchor moved and broken before it looked kept its line: " + facts);
                        String dimension = space.dimension().location().toString();
                        helper.assertTrue(said.equals(List.of(
                                "Away owner's line: told at " + dimension + " " + from.toShortString() + "; the owner's ledger holds 1, one there, one here",
                                "Away owner's line: told at " + dimension + " " + from.toShortString() + "; the owner's ledger holds 1, one there, none here",
                                "Away owner's line: told at " + dimension + " " + to.toShortString() + "; the owner's ledger holds 1, one there, one here",
                                "Away owner's line: told at nowhere; the owner's ledger holds 0, none here")),
                                "debug anchor does not say where the line was written and whether the ledger holds it: " + said);
                        helper.succeed();
                    });
        });
    }
}
