package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.earth.ClimateShieldGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.AnchorMissed;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** A Station Anchor holding its station still on its reserve (Station Anchor A2): a deck with an Anchor aboard, pushed through Sable's handle as a hit pushes. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnchorHoldGameTests {
    private AnchorHoldGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** A deck with an Anchor on its middle, its reserve empty, a second after it was assembled: the Anchor's own station. */
    public static void withAnchoredDeck(GameTestHelper helper, BlockPos pos, BiConsumer<HeldDecks.Deck, StationAnchorBlockEntity> test) {
        withDeck(helper, pos, true, test);
    }

    /** The same deck; with {@code station} false it is a ship with an Anchor aboard that the Anchor did not assemble. */
    private static void withDeck(GameTestHelper helper, BlockPos pos, boolean station, BiConsumer<HeldDecks.Deck, StationAnchorBlockEntity> test) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(),
                    (level, top) -> level.setBlock(top, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3));
            helper.runAfterDelay(20, () -> {
                StationAnchorBlockEntity anchor = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof StationAnchorBlockEntity found) {
                        anchor = found;
                    }
                }
                if (anchor == null) {
                    deck.remove(space);
                    helper.fail("no Station Anchor aboard the deck");
                    return;
                }
                if (station) {
                    StationAssembly.mark(deck.ship(), anchor);
                }
                test.accept(deck, anchor);
            });
        });
    }

    private static double speed(HeldDecks.Deck deck) {
        return deck.speed().length();
    }

    private static double turning(HeldDecks.Deck deck) {
        return deck.turning();
    }

    /** What stopping the deck from {@code speed} blocks a second costs, in Forge Energy. */
    private static long stopCost(HeldDecks.Deck deck, double speed) {
        double energy = AnchorRules.energy(deck.ship().getMassTracker().getMass(), new Vector3d(speed, 0, 0), new Vector3d(), new Matrix3d());
        return AnchorRules.cost(energy, Config.ANCHOR_FE_PER_ENERGY.get());
    }

    private static List<String> eventsOf(HeldDecks.Deck deck) {
        String id = deck.ship().getUniqueId().toString();
        return TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
    }

    private static void push(HeldDecks.Deck deck, double speed, double spin) {
        RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(speed, 0, 0), new Vector3d(0, spin, 0));
    }

    /**
     * A charged Anchor holds: a push and a spin are gone within ticks and the deck has hardly moved, the stop is paid for from the
     * reserve by its energy, and it stays still. With no charge the same push sets the deck drifting. Switched to drift it lets
     * go, pays nothing and the deck drifts. Addons hear it take hold and let go ({@code ShipAnchoredEvent}, {@code ShipLetGoEvent}).
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "anchor_hold")
    public static void aChargedAnchorHoldsItsStationStill(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(5_200, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            helper.assertTrue(!anchor.holds() && eventsOf(deck).isEmpty(), "an empty Anchor holds: " + eventsOf(deck));
            push(deck, 1.0, 0.0);
            helper.runAfterDelay(5, () -> {
                double drifting = speed(deck);
                anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
                helper.runAfterDelay(3, () -> {
                    // Taking hold stopped the drift; now a hit and a spin.
                    double caught = speed(deck);
                    int before = anchor.storedEnergy();
                    Vec3 from = deck.world(deck.top());
                    long cost = stopCost(deck, 2.0);
                    push(deck, 2.0, 0.5);
                    helper.runAfterDelay(60, () -> {
                        double moved = deck.world(deck.top()).distanceTo(from);
                        int spent = before - anchor.storedEnergy();
                        int upkeep = 61 * anchor.energyPerTick();
                        String facts = String.format(Locale.ROOT, "drifted at %.3f with no charge, %.5f once charged; after a hit moved %.4f, speed %.6f, turning %.6f, spent %d FE"
                                + " (the stop alone %d, upkeep up to %d), events %s", drifting, caught, moved, speed(deck), turning(deck), spent, cost, upkeep, eventsOf(deck));
                        VoidReclaimer.LOGGER.info("ANCHOR hold: {}, mass {}", facts, deck.ship().getMassTracker().getMass());
                        try {
                            helper.assertTrue(drifting > 0.9, "an empty Anchor held: " + facts);
                            helper.assertTrue(caught == 0.0 && speed(deck) == 0.0 && turning(deck) == 0.0 && moved < 0.25, "a charged Anchor did not hold: " + facts);
                            helper.assertTrue(cost > 100 && spent > cost && spent <= cost * 3 + upkeep, "the stop was not paid for by its energy: " + facts);
                            helper.assertTrue(eventsOf(deck).equals(List.of("anchored " + deck.ship().getUniqueId())), "taking hold was not told once: " + facts);
                        } catch (RuntimeException failed) {
                            deck.remove(space);
                            throw failed;
                        }
                        anchor.setHoldSwitch(false);
                        helper.runAfterDelay(2, () -> {
                            int switched = anchor.storedEnergy();
                            push(deck, 1.0, 0.0);
                            helper.runAfterDelay(10, () -> {
                                String after = String.format(Locale.ROOT, "switched to drift: speed %.3f, spent %d FE, events %s", speed(deck), switched - anchor.storedEnergy(), eventsOf(deck));
                                List<String> events = eventsOf(deck);
                                double drift = speed(deck);
                                int left = anchor.storedEnergy();
                                deck.remove(space);
                                helper.assertTrue(drift > 0.9 && switched == left, "an Anchor switched to drift still held or used energy: " + after);
                                helper.assertTrue(events.size() == 2 && events.get(1).equals("let_go " + deck.ship().getUniqueId()), "letting go was not told: " + after);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A pilot who presses a key at the Helm of a vessel its own Anchor holds is told why nothing moves, once a press; with the Anchor's Hold
     * switched off, nothing is said.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "anchor_hold")
    public static void aPilotIsToldTheirAnchorHoldsTheVessel(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(5_600, 230, 400), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            BlockPos at = anchor.getBlockPos().east();
            space.setBlock(at, ModBlocks.HELM.get().defaultBlockState(), 3);
            var helm = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(at);
            Vec3 where = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(at));
            var player = com.voidreclaimer.gametest.TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
            var said = com.voidreclaimer.gametest.TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            var keys = com.voidreclaimer.registry.ModAttachments.PILOT_INPUT;
            var forward = com.voidreclaimer.ship.PilotInput.of(true, false, false, false, false, false, false, false, false, false, false, false);
            boolean sat = helm.seat(player);
            long[] told = new long[3];
            helper.startSequence().thenExecuteAfter(5, () -> {
                told[0] = heldLines(said);
                player.setData(keys, forward);
            }).thenExecuteAfter(10, () -> {
                told[1] = heldLines(said);
                player.setData(keys, com.voidreclaimer.ship.PilotInput.NONE);
                anchor.setHoldSwitch(false);
            }).thenExecuteAfter(5, () -> player.setData(keys, forward)).thenExecuteAfter(5, () -> {
                told[2] = heldLines(said);
                com.voidreclaimer.gametest.TestPlayers.remove(player);
                deck.remove(space);
                helper.assertTrue(sat, "the pilot could not sit");
                helper.assertTrue(told[0] == 0 && told[1] == 1, "told " + told[0] + " times before a key, " + told[1] + " times by one held 10 ticks");
                helper.assertTrue(told[2] == 1, "told again with the Hold switched off: " + told[2]);
                helper.succeed();
            });
        });
    }

    private static long heldLines(List<net.minecraft.network.protocol.Packet<?>> said) {
        return said.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat && chat.overlay()
                && chat.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                && text.getKey().equals("message.void_reclaimer.helm.anchor_holds")).count();
    }

    /**
     * Out of every black hole's reach and with nothing pushing it, a charged Anchor's hold costs nothing beyond its upkeep, and its goggles
     * and Jade lines say only what it is doing (black holes Phase 5, {@code bh5-anchor-goggles-line}): the hold-cost line is for a pull.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "anchor_goggles")
    public static void anAnchorWithNothingToHoldAgainstShowsNoHoldCost(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(5_200, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            // Past the second in which it caught the deck that drifted while its reserve was empty.
            helper.runAfterDelay(30, () -> {
                List<net.minecraft.network.chat.Component> goggles = new java.util.ArrayList<>();
                anchor.addMachineLines(goggles);
                int sent = anchor.getUpdateTag(space.registryAccess()).getInt("anchor_hold_cost");
                String facts = String.format(Locale.ROOT, "holds %s, cost %.3f FE/t beyond the upkeep, shown %d, sent %d: %s", anchor.holds(), anchor.holdCostPerTick(),
                        anchor.holdCostShown(), sent, goggles.stream().map(net.minecraft.network.chat.Component::getString).toList());
                boolean holds = anchor.holds();
                int shown = anchor.holdCostShown();
                deck.remove(space);
                VoidReclaimer.LOGGER.info("ANCHOR goggles, nothing to hold against: {}", facts);
                helper.assertTrue(holds, "a charged Anchor does not hold: " + facts);
                helper.assertTrue(shown == 0 && sent == 0, "holding with nothing to hold against cost something: " + facts);
                helper.assertTrue(goggles.stream().noneMatch(one -> one.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said
                        && said.getKey().equals("goggles.void_reclaimer.station_anchor.hold_cost")), "the goggles show a hold cost with nothing to hold against: " + facts);
                helper.succeed();
            });
        });
    }

    /**
     * A hit station is put back where its Anchor holds it (the owner's answer of 2026-11-29, {@code n1128o-anchor-put-back}; known issue
     * L94: it was stopped a physics step after the hit and stayed where that step left it): a hit and a spin, and within two seconds it is
     * back at its place, turned back and still, the stops and the way back paid from the reserve.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_put_back")
    public static void aHitStationIsPutBackWhereItIsHeld(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(6_100, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                Vec3 place = deck.world(deck.top());
                Quaterniond turn = new Quaterniond(deck.ship().logicalPose().orientation());
                int before = anchor.storedEnergy();
                push(deck, 4.0, 0.5);
                helper.runAfterDelay(1, () -> {
                    double knocked = deck.world(deck.top()).distanceTo(place);
                    helper.runAfterDelay(40, () -> {
                        double off = deck.world(deck.top()).distanceTo(place);
                        double turned = Math.toDegrees(new Quaterniond(deck.ship().logicalPose().orientation()).difference(turn, new Quaterniond()).angle());
                        int spent = before - anchor.storedEnergy();
                        String facts = String.format(Locale.ROOT, "the hit moved it %.4f; 40 ticks on it is %.5f from its place, turned %.4f° off, speed %.6f, turning %.6f; spent %d FE",
                                knocked, off, turned, speed(deck), turning(deck), spent);
                        VoidReclaimer.LOGGER.info("ANCHOR put back: {}", facts);
                        double still = speed(deck) + turning(deck);
                        deck.remove(space);
                        helper.assertTrue(knocked > 0.05, "the hit did not move the station, so this proves nothing: " + facts);
                        // Near the origin Sable's float grid is fine (half a thousandth a step): the Anchor stops within AnchorHold.AT_PLACE, 0.005.
                        helper.assertTrue(off < 0.006 && turned < 0.5, "the station was not put back where it is held: " + facts);
                        helper.assertTrue(still == 0.0, "the station was not left still at its place: " + facts);
                        // The stop of the hit alone, and the upkeep of those ticks: the way back is paid on top, as the next steps' stops.
                        helper.assertTrue(spent > stopCost(deck, 4.0), "the hit's stop was not paid for: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * {@code debug anchor} reads the place a held station is put back to (n1128t-debug-anchor-place): at rest it is at its place with no
     * step back; a tick after a hit it is off it, by more than the hit's first tick moved it a little, with a step back toward it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "anchor_put_back_readout")
    public static void debugAnchorReadsTheKeptPlaceAndTheStepBack(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(7_900, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                List<String> still = anchor.debugLines();
                push(deck, 4.0, 0.5);
                helper.runAfterDelay(1, () -> {
                    List<String> hit = anchor.debugLines();
                    deck.remove(space);
                    helper.assertTrue(offIt(still) >= 0.0 && still.contains("  at its place: no step back"), "at rest, debug anchor says " + still);
                    double off = offIt(hit);
                    helper.assertTrue(off > 0.05 && off < 8.0, "a tick after the hit, debug anchor says it is off its place by " + off + ": " + hit);
                    helper.assertTrue(hit.stream().anyMatch(line -> line.startsWith("  the step back: ")), "a tick after the hit, debug anchor gives no step back: " + hit);
                    helper.succeed();
                });
            });
        });
    }

    /** How far off its kept place {@code debug anchor}'s lines say the station is, in blocks, or -1 if they give no kept place. */
    private static double offIt(List<String> lines) {
        java.util.regex.Pattern off = java.util.regex.Pattern.compile("^Kept place: its centre of mass at .*; off it ([0-9.]+) blocks and ");
        return lines.stream().map(off::matcher).filter(java.util.regex.Matcher::find).mapToDouble(m -> Double.parseDouble(m.group(1))).findFirst().orElse(-1.0);
    }

    /**
     * A held station moved on purpose, far off its place in one go (a jump, a teleport), is held where it is now, not dragged back (the
     * reviewer of {@code anchor-put-back}, 2026-11-29: a jumped station was sent back toward where it jumped from).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_put_back_moved")
    public static void aStationMovedOnPurposeIsHeldWhereItIsNow(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(6_300, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                Vector3d to = new Vector3d(deck.ship().logicalPose().position()).add(0.0, 0.0, 30.0);
                RigidBodyHandle.of(deck.ship()).teleport(to, new Quaterniond(deck.ship().logicalPose().orientation()));
                helper.runAfterDelay(2, () -> {
                    Vec3 there = deck.world(deck.top());
                    helper.runAfterDelay(40, () -> {
                        double off = deck.world(deck.top()).distanceTo(there);
                        String facts = String.format(Locale.ROOT, "40 ticks after the teleport it is %.5f from where it landed, speed %.6f", off, speed(deck));
                        VoidReclaimer.LOGGER.info("ANCHOR moved on purpose: {}", facts);
                        double still = speed(deck) + turning(deck);
                        deck.remove(space);
                        helper.assertTrue(off < 0.006 && still == 0.0, "a station moved on purpose was dragged back: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A station let go while it is being put back is left still, not drifting on at the way back's speed, which no stop would pay for
     * (the reviewer of {@code anchor-put-back}, 2026-11-29).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_put_back_let_go")
    public static void aStationLetGoMidPutBackIsLeftStill(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(6_500, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                push(deck, 4.0, 0.0);
                helper.runAfterDelay(3, () -> {
                    anchor.setHoldSwitch(false);
                    helper.runAfterDelay(2, () -> {
                        Vec3 from = deck.world(deck.top());
                        helper.runAfterDelay(20, () -> {
                            double drifted = deck.world(deck.top()).distanceTo(from);
                            String facts = String.format(Locale.ROOT, "let go mid put-back: drifted %.5f in 20 ticks, speed %.6f", drifted, speed(deck));
                            VoidReclaimer.LOGGER.info("ANCHOR let go mid put-back: {}", facts);
                            double still = speed(deck) + turning(deck);
                            deck.remove(space);
                            helper.assertTrue(drifted < 0.006 && still == 0.0, "a station let go mid put-back drifted on: " + facts);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * A block built on a held station moves its centre of mass, not the station: the place is its pose when first held, so no block of it
     * slides (the reviewer of {@code anchor-put-back}, 2026-11-29: a docked ship or a block placed slid the whole station).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_put_back_built")
    public static void aBlockBuiltOnAHeldStationDoesNotSlideIt(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(6_700, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                Vec3 before = deck.world(deck.top());
                Vec3 corner = deck.local(2.0, 0.5, 2.0);
                for (int up = 0; up < 4; up++) {
                    space.setBlock(BlockPos.containing(corner.x, corner.y + up, corner.z), net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                double[] at40 = new double[2];
                helper.runAfterDelay(1, () -> at40[0] = deck.world(deck.top()).distanceTo(before));
                helper.runAfterDelay(40, () -> at40[1] = deck.world(deck.top()).distanceTo(before));
                helper.runAfterDelay(80, () -> {
                    double slid = deck.world(deck.top()).distanceTo(before);
                    String facts = String.format(Locale.ROOT, "four blocks built on a corner: the station was %.5f off a tick after, %.5f at 40 ticks, %.5f at 80, speed %.6f, mass %.1f",
                            at40[0], at40[1], slid, speed(deck), deck.ship().getMassTracker().getMass());
                    VoidReclaimer.LOGGER.info("ANCHOR built on: {}", facts);
                    double still = speed(deck) + turning(deck);
                    deck.remove(space);
                    // A place kept by the centre of mass slid it by the shift of that centre, about four tenths here.
                    helper.assertTrue(slid < 0.006 && still == 0.0, "a block built on a held station slid it: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * An Anchor holds only a station (the owner's answers of 2026-11-12): charged and switched to hold aboard a ship built another
     * way, it reads "Can't hold: not its station", holds nothing, tells nothing and uses no energy, and the ship drifts. Once the ship is a
     * station, the same Anchor stops it, though another heart assembled it: a Station Core, or an Anchor no longer aboard.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "anchor_own_station")
    public static void anAnchorHoldsOnlyItsOwnStation(GameTestHelper helper) {
        withDeck(helper, new BlockPos(6_200, 230, 0), false, (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            push(deck, 1.0, 0.0);
            helper.runAfterDelay(10, () -> {
                String facts = String.format(Locale.ROOT, "aboard a ship that is not its station: speed %.3f, holds %s, state %d, reserve %d of %d, events %s",
                        speed(deck), anchor.holds(), anchor.state(), anchor.storedEnergy(), anchor.energyCapacity(), eventsOf(deck));
                try {
                    helper.assertTrue(speed(deck) > 0.9 && !anchor.holds() && !anchor.holding() && eventsOf(deck).isEmpty(), "an Anchor held a ship it did not assemble: " + facts);
                    helper.assertTrue(anchor.state() == AnchorRules.NOT_ITS_STATION && anchor.storedEnergy() == anchor.energyCapacity(), "it read as a station or used energy: " + facts);
                    String says = ClimateShieldGameTests.goggles(anchor::addMachineLines);
                    helper.assertTrue(says.contains("Not its station: ") && says.contains(" blocks") && !says.contains("Assembled"),
                            "the goggles on an Anchor aboard a vessel that is not its station said: " + says);
                } catch (RuntimeException failed) {
                    deck.remove(space);
                    throw failed;
                }
                // Another heart's station: a Station Core that is not aboard assembled it.
                StationAssembly.mark(deck.ship(), new com.voidreclaimer.station.StationCoreBlockEntity(anchor.getBlockPos(), ModBlocks.STATION_CORE.get().defaultBlockState()));
                helper.runAfterDelay(5, () -> {
                    String after = String.format(Locale.ROOT, "once a station: speed %.5f, holds %s, state %d, events %s", speed(deck), anchor.holds(), anchor.state(), eventsOf(deck));
                    List<String> events = eventsOf(deck);
                    double left = speed(deck);
                    boolean holds = anchor.holds();
                    int state = anchor.state();
                    String says = ClimateShieldGameTests.goggles(anchor::addMachineLines);
                    deck.remove(space);
                    helper.assertTrue(left == 0.0 && holds && state == AnchorRules.HOLDING && events.equals(List.of("anchored " + deck.ship().getUniqueId())),
                            "an Anchor did not hold a station another heart assembled: " + after);
                    helper.assertTrue(says.contains("Assembled: ") && !says.contains("Not its station"), "the goggles on an Anchor of a station said: " + says);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A break that cuts a station in two leaves its heart's part the station (the owner's answer of 2026-11-19, {@code t1119d-station-split-heart}).
     * Sable gives the vessel it keeps the station's user data and the piece none, whichever part the heart is on, so the test makes the state a
     * split leaves directly: an Anchor aboard a vessel that is no station ("not its station"), and another vessel, a station that names this
     * Anchor's id as the heart that assembled it with none aboard. Within the station lists' refresh the Anchor's vessel is the station: it holds,
     * and the other vessel stays a station too, as an Anchor may hold a station whose heart is gone (the owner's answer of 2026-11-12).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_split_heart")
    public static void aHeartCutOffFromItsStationMakesItsOwnVesselTheStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8_200, 230, 0);
        withDeck(helper, pos, false, (deck, anchor) -> {
            ServerLevel space = space(helper);
            HeldDecks.Deck left = HeldDecks.build(space, pos.east(20), 2, new Quaterniond(), (level, top) -> { });
            try {
                helper.assertTrue(!StationAssembly.isStation(deck.ship()) && anchor.state() == AnchorRules.NOT_ITS_STATION,
                        "the Anchor's vessel was a station before the cut: state " + anchor.state());
                StationAssembly.mark(left.ship(), anchor);
            } catch (RuntimeException failed) {
                left.remove(space);
                deck.remove(space);
                throw failed;
            }
            waitForStation(helper, space, deck, left, anchor, 0);
        });
    }

    private static void waitForStation(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, HeldDecks.Deck left, StationAnchorBlockEntity anchor, int waited) {
        if (StationAssembly.isStation(deck.ship())) {
            boolean named = anchor.id().equals(StationAssembly.heartOf(deck.ship()));
            int state = anchor.state();
            boolean leftStays = StationAssembly.isStation(left.ship());
            left.remove(space);
            deck.remove(space);
            helper.assertTrue(named, "the vessel is a station, but not of the Anchor's id");
            helper.assertTrue(state != AnchorRules.NOT_ITS_STATION && state != AnchorRules.NOT_A_STATION, "the Anchor on its own station reads state " + state);
            helper.assertTrue(leftStays, "the other vessel stopped being a station");
            helper.succeed();
        } else if (waited >= 120) {
            left.remove(space);
            deck.remove(space);
            helper.fail("the Anchor's vessel is no station 120 ticks after a station named the Anchor as its heart: state " + anchor.state());
        } else {
            helper.runAfterDelay(1, () -> waitForStation(helper, space, deck, left, anchor, waited + 1));
        }
    }

    /**
     * Two Anchors holding one station share one upkeep (the owner's answer of 2026-11-12): over 30 ticks at rest the two reserves
     * together lose 30 ticks of the station's upkeep, half each, and each says its own half as its use.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "anchor_shared_upkeep")
    public static void twoAnchorsShareOneUpkeep(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(6_400, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            BlockPos beside = anchor.getBlockPos().east();
            space.setBlock(beside, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            if (!(space.getBlockEntity(beside) instanceof StationAnchorBlockEntity second)) {
                deck.remove(space);
                helper.fail("no second Station Anchor aboard the deck");
                return;
            }
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            second.energy().receiveEnergy(second.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                int first = anchor.storedEnergy();
                int other = second.storedEnergy();
                helper.runAfterDelay(30, () -> {
                    int upkeep = anchor.stationUpkeep();
                    int a = first - anchor.storedEnergy();
                    int b = other - second.storedEnergy();
                    String facts = String.format(Locale.ROOT, "two Anchors on one station over 30 ticks: spent %d and %d FE, the station's upkeep %d FE/t, each says %d and %d FE/t, both hold %s",
                            a, b, upkeep, anchor.energyPerTick(), second.energyPerTick(), anchor.holds() && second.holds());
                    boolean hold = anchor.holds() && second.holds();
                    int says = anchor.energyPerTick();
                    int saysToo = second.energyPerTick();
                    deck.remove(space);
                    helper.assertTrue(hold && upkeep >= 2 && upkeep % 2 == 0, "the two did not both hold, or the upkeep is no even number to halve: " + facts);
                    helper.assertTrue(a + b == 30 * upkeep && a == b, "two Anchors did not share one upkeep: " + facts);
                    helper.assertTrue(says == upkeep / 2 && saysToo == upkeep / 2, "an Anchor did not say its own half: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A new Anchor with an empty reserve is drifting but has not run out, so it does not tell its owner so; once it has had charge and
     * the charge runs out, it does ({@code StationAnchorBlockEntity.warn}). Its saved {@code told_empty} says which.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_fresh_quiet")
    public static void aNewAnchorDoesNotSayItRanOutUntilItHasHadCharge(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(7_400, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            helper.runAfterDelay(10, () -> {
                boolean toldFresh = anchor.saveWithoutMetadata(space.registryAccess()).getBoolean("told_empty");
                anchor.energy().receiveEnergy(5 * Math.max(1, anchor.stationUpkeep()), false);
                helper.runAfterDelay(40, () -> {
                    int left = anchor.storedEnergy();
                    boolean toldAfter = anchor.saveWithoutMetadata(space.registryAccess()).getBoolean("told_empty");
                    deck.remove(space);
                    helper.assertTrue(!toldFresh, "a new Anchor that never had charge said its reserve ran out");
                    helper.assertTrue(left == 0, "the charge given did not run out: " + left + " FE left");
                    helper.assertTrue(toldAfter, "an Anchor whose charge ran out did not say so");
                    helper.succeed();
                });
            });
        });
    }

    private static final java.util.UUID LOAD_GRACE_OWNER = java.util.UUID.fromString("0b5e6a1c-2f4d-4c1a-9e3b-7d8f00a1c100");

    /**
     * An Anchor that loads before its station (known issue L100): saved holding a station ({@code held}), having told its away owner that
     * its reserve ran out ({@code told_low}, {@code told_empty}, and the line in the ledger), with no ship under it. For its first
     * {@link StationAnchorBlockEntity#LOAD_GRACE_TICKS} ticks it waits for the station: the owner's line stays, it still says it holds, and
     * addons hear no let-go. After that, with still no ship, it reads the station as gone, as it always did: the line goes, and addons hear
     * it let go, once. It stands in the world here, where no ship can come, as Sable's own load leaves no gap to put it in.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_load_grace")
    public static void anAnchorLoadedBeforeItsStationWaitsForIt(GameTestHelper helper) {
        ServerLevel space = space(helper);
        var server = space.getServer();
        BlockPos pos = new BlockPos(8_600, 230, 0);
        java.util.UUID station = java.util.UUID.randomUUID();
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            if (!(space.getBlockEntity(pos) instanceof StationAnchorBlockEntity anchor)) {
                helper.fail("no Station Anchor was placed");
                return;
            }
            // Loaded with what it saved: its block entity loads before its first tick, as a chunk's do.
            net.minecraft.core.GlobalPos here = net.minecraft.core.GlobalPos.of(space.dimension(), pos);
            net.minecraft.nbt.CompoundTag saved = anchor.saveWithoutMetadata(space.registryAccess());
            saved.putUUID("owner", LOAD_GRACE_OWNER);
            saved.putString("station_name", "AnchorLoadGrace");
            saved.putUUID("held", station);
            saved.putBoolean("told_low", true);
            saved.putBoolean("told_empty", true);
            net.minecraft.core.GlobalPos.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, here).result().ifPresent(at -> saved.put("told_at", at));
            anchor.loadWithComponents(saved, space.registryAccess());
            AnchorMissed.Line line = new AnchorMissed.Line(here, "AnchorLoadGrace", true, 0, false);
            AnchorMissed.write(server, LOAD_GRACE_OWNER, line);
            String id = station.toString();
            helper.runAfterDelay(20, () -> {
                boolean holding = anchor.holding();
                boolean told = anchor.saveWithoutMetadata(space.registryAccess()).getBoolean("told_empty");
                List<AnchorMissed.Line> waiting = AnchorMissed.of(server, LOAD_GRACE_OWNER);
                List<String> heard = TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
                String facts = String.format(Locale.ROOT, "says it holds %s, told it ran out %s, the owner's ledger %s, addons heard %s", holding, told, waiting, heard);
                List<String> graceLines = anchor.debugLines().stream().filter(l -> l.startsWith("Waiting for its station: ")).toList();
                List<String> graceRead = anchor.debugLines();
                String graceFacts = anchor.setDownFacts(space);
                int graceLeft = graceLines.size() == 1 ? Integer.parseInt(graceLines.get(0).replaceAll("\\D", "")) : -1;
                boolean waited = holding && told && waiting.equals(List.of(line)) && heard.isEmpty() && graceLeft > 0 && graceLeft <= StationAnchorBlockEntity.LOAD_GRACE_TICKS - 10;
                if (!waited) {
                    space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                helper.assertTrue(heard.isEmpty(), "an Anchor 20 ticks after it loaded told addons it let go: " + facts);
                helper.assertTrue(waiting.equals(List.of(line)), "an Anchor 20 ticks after it loaded took back its away owner's line: " + facts);
                helper.assertTrue(holding && told, "an Anchor 20 ticks after it loaded forgot what it was saved with: " + facts);
                // debug anchor shows the grace (n1201d-anchor-grace-debug): some 80 of its 100 ticks left 20 ticks after it loaded (19 game ticks went by in a run).
                helper.assertTrue(graceLeft > 0 && graceLeft <= StationAnchorBlockEntity.LOAD_GRACE_TICKS - 10,
                        "debug anchor 20 ticks after it loaded does not say how long it waits for its station: " + graceRead + "; " + graceFacts);
                helper.runAfterDelay(StationAnchorBlockEntity.LOAD_GRACE_TICKS, () -> {
                    boolean holdingAfter = anchor.holding();
                    boolean toldAfter = anchor.saveWithoutMetadata(space.registryAccess()).getBoolean("told_empty");
                    List<AnchorMissed.Line> left = AnchorMissed.of(server, LOAD_GRACE_OWNER);
                    List<String> heardAfter = TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
                    boolean graceAfter = anchor.debugLines().stream().anyMatch(l -> l.startsWith("Waiting for its station: "));
                    // When it loaded and last ticked: an Anchor whose chunk's block entities never ran (still loading its entities) says so here.
                    String ticked = anchor.setDownFacts(space);
                    space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    helper.assertFalse(graceAfter, "debug anchor still says it waits for its station after the grace");
                    String after = String.format(Locale.ROOT, "says it holds %s, told it ran out %s, the owner's ledger %s, addons heard %s; %s", holdingAfter,
                            toldAfter, left, heardAfter, ticked);
                    helper.assertTrue(left.isEmpty(), "with no station after the grace, the Anchor kept its away owner's line: " + after);
                    helper.assertTrue(heardAfter.equals(List.of("let_go " + id)), "with no station after the grace, addons did not hear it let go once: " + after);
                    helper.assertTrue(!holdingAfter && !toldAfter, "with no station after the grace, the Anchor still says it holds or ran out: " + after);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A broken Anchor lets its station go at once ({@code StationAnchorBlock.onRemove}, {@code letGoRemoved}): addons hear
     * {@code ShipLetGoEvent}, not as an empty reserve's, and the station drifts with the next push, held by nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_broken")
    public static void aBrokenAnchorLetsItsStationGo(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(6_600, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(3, () -> {
                boolean held = anchor.holds();
                space.destroyBlock(anchor.getBlockPos(), false);
                helper.runAfterDelay(2, () -> {
                    push(deck, 1.0, 0.0);
                    helper.runAfterDelay(10, () -> {
                        double drift = speed(deck);
                        List<String> events = eventsOf(deck);
                        String id = deck.ship().getUniqueId().toString();
                        String facts = String.format(Locale.ROOT, "held before %s, drifting at %.3f after, events %s", held, drift, events);
                        deck.remove(space);
                        helper.assertTrue(held, "the charged Anchor did not take hold first: " + facts);
                        helper.assertTrue(events.equals(List.of("anchored " + id, "let_go " + id)), "breaking the Anchor was not told as a let-go: " + facts);
                        helper.assertTrue(drift > 0.9, "the station was still held with its Anchor broken: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A held station set down lets go as its Anchor's block leaves the plot, once: the copy of the Anchor set down in the world
     * remembers the station but stays quiet ({@code AnchorHold.toldLetGo}), and holds nothing. It does not wait for the station as a
     * just-loaded Anchor would (known issue L100): it lets go of it at once, so breaking it soon after tells addons nothing more.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_set_down")
    public static void aHeldStationSetDownLetsGoOnce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6_800, 230, 0);
        withAnchoredDeck(helper, pos, (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(3, () -> {
                boolean held = anchor.holds();
                String id = deck.ship().getUniqueId().toString();
                StationAssembly.Result result = StationAssembly.disassemble(anchor);
                helper.runAfterDelay(20, () -> {
                    List<String> events = TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
                    StationAnchorBlockEntity down = null;
                    for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                        if (space.getBlockEntity(at) instanceof StationAnchorBlockEntity found) {
                            down = found;
                        }
                    }
                    boolean downHolds = down != null && down.holds();
                    boolean downHolding = down != null && down.holding();
                    String downFacts = down == null ? "" : " (" + down.setDownFacts(space) + ")";
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        deck.remove(space);
                    }
                    // Breaking the copy, 20 ticks after it was set down.
                    for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6))) {
                        if (!space.getBlockState(at).isAir()) {
                            space.setBlock(at.immutable(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                    List<String> afterBreak = TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
                    String facts = String.format(Locale.ROOT, "held before %s, set down %s, the copy in the world %s, holds %s, says it holds %s, events %s,"
                            + " after it was broken %s", held, result, down == null ? "missing" : "at " + down.getBlockPos().toShortString() + downFacts, downHolds,
                            downHolding, events, afterBreak);
                    helper.assertTrue(held, "the charged Anchor did not take hold first: " + facts);
                    helper.assertTrue(result == StationAssembly.Result.DISASSEMBLED && down != null, "the station was not set down with its Anchor: " + facts);
                    helper.assertTrue(events.equals(List.of("anchored " + id, "let_go " + id)), "setting the station down was not told as one let-go: " + facts);
                    helper.assertTrue(!downHolds, "the Anchor set down in the world still holds: " + facts);
                    helper.assertTrue(!downHolding, "the Anchor set down in the world still says it holds its old station: " + facts);
                    helper.assertTrue(afterBreak.equals(events), "breaking the Anchor set down in the world told addons it let go again: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A held station removed whole with its Anchor aboard, as a black hole's edge takes one, lets go once, told after Sable's removal and
     * not in the middle of it ({@code AnchorHold.takenWhole}, known issue L96). One that only unloads tells nothing: its Anchor goes with
     * it and holds it again as it loads, as through a restart. The unloaded deck stays in Sable's store, as in
     * {@code HeldSaveGameTests.aPigWhoseShipUnloadsWaitsAndOneWhoseShipIsRemovedIsLetGo}.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_taken_whole")
    public static void aHeldStationRemovedWholeLetsGoAndOneThatUnloadsDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8_400, 230, 0);
        withAnchoredDeck(helper, pos, (removed, removedAnchor) -> withAnchoredDeck(helper, pos.east(16), (unloads, unloadsAnchor) -> {
            ServerLevel space = space(helper);
            removedAnchor.energy().receiveEnergy(removedAnchor.energyCapacity(), false);
            unloadsAnchor.energy().receiveEnergy(unloadsAnchor.energyCapacity(), false);
            helper.runAfterDelay(3, () -> {
                boolean held = removedAnchor.holds() && unloadsAnchor.holds();
                String removedId = removed.ship().getUniqueId().toString();
                String unloadsId = unloads.ship().getUniqueId().toString();
                dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(unloads.ship(),
                        dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.UNLOADED);
                removed.remove(space);
                List<String> duringRemoval = eventsOf(removed);
                helper.runAfterDelay(10, () -> {
                    List<String> removedEvents = eventsOf(removed);
                    List<String> unloadsEvents = eventsOf(unloads);
                    String facts = String.format(Locale.ROOT, "both held before %s; removed whole: %s during the removal, %s after; unloaded: %s",
                            held, duringRemoval, removedEvents, unloadsEvents);
                    helper.assertTrue(held, "the charged Anchors did not both take hold first: " + facts);
                    helper.assertTrue(removedEvents.equals(List.of("anchored " + removedId, "let_go " + removedId)),
                            "the station removed whole was not told as one let-go: " + facts);
                    helper.assertTrue(duringRemoval.equals(List.of("anchored " + removedId)), "the let-go was told in the middle of Sable's removal: " + facts);
                    helper.assertTrue(unloadsEvents.equals(List.of("anchored " + unloadsId)), "the station that only unloaded was told as let go: " + facts);
                    helper.succeed();
                });
            });
        }));
    }

    /**
     * A hit the reserve can't pay for: it pays what it has and the deck keeps the speed of the energy left (half the cost paid leaves
     * 0.71 of the speed), the empty Anchor lets go, and with charge again it takes hold on its own and stops the deck where it is.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "anchor_give_way")
    public static void anAnchorGivesWayToAHitItsReserveCannotPay(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(5_400, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            // Fast enough that the stop costs 40,000 FE, far over a few ticks of upkeep.
            double hit = Math.sqrt(40_000.0 / stopCost(deck, 1.0));
            long cost = stopCost(deck, hit);
            anchor.energy().receiveEnergy((int) (cost / 2), false);
            push(deck, hit, 0.0);
            helper.runAfterDelay(5, () -> {
                double left = speed(deck) / hit;
                int stored = anchor.storedEnergy();
                List<String> events = eventsOf(deck);
                anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
                helper.runAfterDelay(5, () -> {
                    String facts = String.format(Locale.ROOT, "a hit at %.2f costing %d FE with %d in the reserve left %.4f of the speed and %d FE, events %s;"
                            + " charged again: speed %.6f, %d FE, events %s", hit, cost, cost / 2, left, stored, events, speed(deck), anchor.storedEnergy(), eventsOf(deck));
                    VoidReclaimer.LOGGER.info("ANCHOR give way: {}", facts);
                    String id = deck.ship().getUniqueId().toString();
                    List<String> all = eventsOf(deck);
                    double still = speed(deck);
                    int charged = anchor.storedEnergy();
                    deck.remove(space);
                    helper.assertTrue(Math.abs(left - Math.sqrt(0.5)) < 0.02 && stored == 0, "the hit was not let through by what the reserve couldn't pay: " + facts);
                    helper.assertTrue(events.equals(List.of("anchored " + id, "let_go_empty " + id)), "an empty Anchor did not let go: " + facts);
                    helper.assertTrue(still == 0.0 && charged < anchor.energyCapacity() - cost / 3 && charged > anchor.energyCapacity() - cost,
                            "an Anchor with charge again did not take hold and pay for the rest: " + facts);
                    helper.assertTrue(all.equals(List.of("anchored " + id, "let_go_empty " + id, "anchored " + id)), "taking hold again was not told: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A steady small push, each step of it costing under one Forge Energy: the parts add up and the reserve pays for them, so a
     * thruster leaning on a held station is not held for nothing. The deck stays still all the while.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "anchor_steady")
    public static void aSteadyPushIsPaidForBitByBit(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(5_600, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(3, () -> {
                int before = anchor.storedEnergy();
                double nudge = 0.04;
                double each = AnchorRules.exactCost(AnchorRules.energy(deck.ship().getMassTracker().getMass(), new Vector3d(nudge, 0, 0), new Vector3d(), new Matrix3d()),
                        Config.ANCHOR_FE_PER_ENERGY.get());
                int nudges = 80;
                // One step asks for the next, with a new lambda each time (the framework keys its steps by the Runnable). Asking for all of them here, from inside a delayed step, grows the framework's map of
                // delayed steps while it is walking it, and the server crashes in GameTestInfo.tickInternal when the map is rebuilt.
                int[] given = {0};
                Runnable[] next = new Runnable[1];
                Runnable[] reckon = new Runnable[1];
                next[0] = () -> {
                    push(deck, nudge, 0.0);
                    if (++given[0] < nudges) {
                        helper.runAfterDelay(1, () -> next[0].run());
                    } else {
                        helper.runAfterDelay(3, () -> reckon[0].run());
                    }
                };
                reckon[0] = () -> {
                    int spent = before - anchor.storedEnergy();
                    int upkeep = (nudges + 3) * anchor.energyPerTick();
                    double still = speed(deck);
                    String facts = String.format(Locale.ROOT, "%d nudges of %.2f, each %.3f FE: spent %d FE, upkeep up to %d, speed %.6f", nudges, nudge, each, spent, upkeep, still);
                    VoidReclaimer.LOGGER.info("ANCHOR steady: {}", facts);
                    deck.remove(space);
                    helper.assertTrue(each > 0.5 && each < 1.0, "the nudge is not under one Forge Energy: " + facts);
                    helper.assertTrue(still == 0.0, "the Anchor did not hold against the nudges: " + facts);
                    helper.assertTrue(spent >= upkeep + (int) (nudges * each * 0.5), "the nudges were held for nothing: " + facts);
                    helper.succeed();
                };
                next[0].run();
            });
        });
    }

    /**
     * A station over {@code station.anchorMaxBlocks} costs more to hold by the share it is over ({@code AnchorRules.upkeep}), in a
     * running game: with the limit at half the deck's blocks, the Anchor says and pays the base times one plus the over-drain, each
     * tick. Its own batch: it sets a config value every Anchor reads, and puts it back.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_over_limit")
    public static void aStationOverTheLimitCostsMoreToHold(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(7_000, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            int blocks = StationAssembly.blocksOf(space, deck.ship()).size();
            int was = Config.ANCHOR_MAX_BLOCKS.get();
            int limit = Math.max(2, blocks / 2);
            Config.ANCHOR_MAX_BLOCKS.set(limit);
            int base = Config.ANCHOR_FE_UPKEEP.get();
            int over = AnchorRules.upkeep(base, blocks, limit, Config.ANCHOR_OVER_DRAIN.get());
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(3, () -> {
                int before = anchor.storedEnergy();
                helper.runAfterDelay(20, () -> {
                    int spent = before - anchor.storedEnergy();
                    int says = anchor.energyPerTick();
                    boolean held = anchor.holds();
                    Config.ANCHOR_MAX_BLOCKS.set(was);
                    deck.remove(space);
                    String facts = String.format(Locale.ROOT, "%d blocks over a limit of %d: the upkeep %d FE/t (base %d), the Anchor says %d, spent %d FE in 20 ticks,"
                            + " holds %s", blocks, limit, over, base, says, spent, held);
                    helper.assertTrue(held && over > base, "the station is not over its limit, or not held: " + facts);
                    helper.assertTrue(says == over && spent == 20 * over, "a station over the limit did not pay the upkeep for its size: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Two Anchors on one station read one size of it (the count is kept per station, {@code StationCounts}): a second Anchor set down
     * after the station grew reads the count the first took, not a fresh one of its own, so the two upkeeps agree for as long as the
     * count is kept. Its own batch: it sets a config value every Anchor reads, and puts it back.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_one_size")
    public static void twoAnchorsReadOneSizeOfAStationThatGrows(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(7_800, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            int was = Config.ANCHOR_MAX_BLOCKS.get();
            Config.ANCHOR_MAX_BLOCKS.set(2);
            int base = Config.ANCHOR_FE_UPKEEP.get();
            double drain = Config.ANCHOR_OVER_DRAIN.get();
            int blocks = StationAssembly.blocksOf(space, deck.ship()).size();
            // The first Anchor takes the count of the station as it is.
            int first = anchor.stationUpkeep();
            for (int i = 2; i <= 6; i++) {
                space.setBlock(anchor.getBlockPos().east(i), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
            BlockPos beside = anchor.getBlockPos().east();
            space.setBlock(beside, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            if (!(space.getBlockEntity(beside) instanceof StationAnchorBlockEntity second)) {
                Config.ANCHOR_MAX_BLOCKS.set(was);
                deck.remove(space);
                helper.fail("no second Station Anchor aboard the deck");
                return;
            }
            int grown = StationAssembly.blocksOf(space, deck.ship()).size();
            int again = anchor.stationUpkeep();
            int other = second.stationUpkeep();
            int old = AnchorRules.upkeep(base, blocks, 2, drain);
            int now = AnchorRules.upkeep(base, grown, 2, drain);
            Config.ANCHOR_MAX_BLOCKS.set(was);
            deck.remove(space);
            String facts = String.format(Locale.ROOT, "the station had %d blocks and grew to %d: the first Anchor read upkeep %d, then %d; the second read %d (%d for the old size, %d for the new)",
                    blocks, grown, first, again, other, old, now);
            helper.assertTrue(grown > blocks && now > old, "the station did not grow enough to cost more: " + facts);
            helper.assertTrue(first == old, "the first Anchor did not read the station's size as it was: " + facts);
            helper.assertTrue(again == first, "the station was counted again inside the time its count is kept: " + facts);
            helper.assertTrue(again == other, "two Anchors on one station read two sizes of it: " + facts);
            helper.succeed();
        });
    }

    /**
     * {@code debug anchor} (p1116-debug-batch): an empty Anchor on its station reads empty and drifting, with no stop paid for; charged,
     * it reads holding with a full reserve; after a hit it reads the stop it paid for, what it paid in the last second and how far the
     * station shifted; a second later the last second's payments are gone but the last stop stays; switched to drift, not holding.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_debug")
    public static void theDebugAnchorReadsTheReserveTheStopsAndTheShift(GameTestHelper helper) {
        withAnchoredDeck(helper, new BlockPos(7_200, 230, 0), (deck, anchor) -> {
            ServerLevel space = space(helper);
            try {
                List<String> empty = anchor.debugLines();
                helper.assertTrue(empty.get(0).contains("empty: drifting") && empty.get(0).contains("switch hold"), "an empty Anchor reads " + empty);
                helper.assertTrue(empty.contains("Last stop: none paid for since the level loaded"), "an empty Anchor read a stop: " + empty);
                helper.assertTrue(empty.contains("Shifted: not holding"), "an empty Anchor read a shift: " + empty);
            } catch (RuntimeException failed) {
                deck.remove(space);
                throw failed;
            }
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(3, () -> {
                List<String> held = anchor.debugLines();
                long cost = stopCost(deck, 2.0);
                push(deck, 2.0, 0.0);
                helper.runAfterDelay(4, () -> {
                    List<String> hit = anchor.debugLines();
                    helper.runAfterDelay(30, () -> {
                        List<String> later = anchor.debugLines();
                        anchor.setHoldSwitch(false);
                        helper.runAfterDelay(2, () -> {
                            List<String> off = anchor.debugLines();
                            deck.remove(space);
                            String facts = "held " + held + "; after the hit (a stop of about " + cost + " FE) " + hit + "; a second later " + later + "; off " + off;
                            helper.assertTrue(held.get(0).contains("holding") && held.get(0).contains("told it holds: yes")
                                    && held.get(1).matches("Reserve: [0-9]+ of [0-9]+ FE \\((9[0-9]|100)%\\).*"),
                                    "a charged Anchor does not read holding with a full reserve: " + facts);
                            helper.assertTrue(hit.stream().anyMatch(line -> line.matches("Last stop: [1-9][0-9]* FE, [1-9][0-9]* paid, [0-9]+ ticks ago")),
                                    "the hit's stop is not read: " + facts);
                            helper.assertTrue(hit.stream().anyMatch(line -> line.matches("Paid for stops in the last second: [1-9][0-9]* FE in [1-9][0-9]* steps; owed .*")),
                                    "what it paid in the last second is not read: " + facts);
                            helper.assertTrue(hit.stream().anyMatch(line -> line.matches("Shifted [0-9.]+ blocks since it took hold .*") && !line.startsWith("Shifted 0.000 ")),
                                    "the hit's shift is not read: " + facts);
                            helper.assertTrue(later.stream().anyMatch(line -> line.startsWith("Paid for stops in the last second: 0 FE in 0 steps"))
                                    && later.stream().anyMatch(line -> line.matches("Last stop: [1-9][0-9]* FE, .*")), "the last second did not move on: " + facts);
                            helper.assertTrue(off.get(0).contains("switched to drift") && off.contains("Shifted: not holding"), "switched off, it still reads holding: " + facts);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * A station's remembered speeds are pinned, never evicted by the 4,096-row cap (n1129d-bh5-pin-speeds), and a plain ship's are not:
     * an anchored deck and a deck no heart assembled, side by side, after a second of steps.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationsRememberedSpeedsArePinnedAndAShipsAreNot(GameTestHelper helper) {
        ServerLevel space = space(helper);
        BlockPos pos = new BlockPos(63_000, 120, 7_000);
        withAnchoredDeck(helper, pos, (station, anchor) -> {
            HeldDecks.Deck ship = HeldDecks.build(space, pos.offset(0, 0, 16), 2, new org.joml.Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                try {
                    boolean stationRow = com.voidreclaimer.ship.motion.ShipResume.remembered(space, station.ship().getUniqueId()).isPresent();
                    boolean shipRow = com.voidreclaimer.ship.motion.ShipResume.remembered(space, ship.ship().getUniqueId()).isPresent();
                    helper.assertTrue(stationRow && shipRow, "a deck's speeds were not remembered: station " + stationRow + ", ship " + shipRow);
                    helper.assertTrue(com.voidreclaimer.ship.motion.ShipResume.pinned(space, station.ship().getUniqueId()), "the station's remembered speeds are not pinned");
                    helper.assertFalse(com.voidreclaimer.ship.motion.ShipResume.pinned(space, ship.ship().getUniqueId()), "a plain ship's remembered speeds are pinned");
                    helper.succeed();
                } finally {
                    station.remove(space);
                    ship.remove(space);
                }
            });
        });
    }
}
