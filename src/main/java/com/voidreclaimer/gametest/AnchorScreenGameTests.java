package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.NoticePayload;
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
    private static String lowTime(List<CustomPacketPayload> sent) {
        return sent.stream().map(payload -> ((NoticePayload) payload).body().getContents())
                .filter(contents -> contents instanceof TranslatableContents told && told.getKey().equals(WARNINGS + "low"))
                .map(contents -> {
                    Object time = ((TranslatableContents) contents).getArgs()[1];
                    return time instanceof net.minecraft.network.chat.Component said && said.getContents() instanceof TranslatableContents unit
                            && unit.getKey().startsWith(WARNINGS) ? unit.getKey().substring(WARNINGS.length()) + " " + unit.getArgs()[0] : String.valueOf(time);
                }).findFirst().orElse("none");
    }

    /** Sets the reserve as a save would have left it: nothing outside the block entity can take charge out. */
    private static void setReserve(ServerLevel space, StationAnchorBlockEntity anchor, int energy) {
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
}
