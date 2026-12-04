package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.RelayModems;
import com.voidreclaimer.compat.cc.RelayPeripheral;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.RelayBlock;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import dan200.computercraft.api.filesystem.WritableMount;
import dan200.computercraft.api.lua.LuaException;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Relay as a modem (CC track, item 4): its type and CC's limits, a message over the chain of relays with power, what a storm does to it
 * and what an Ion Shield Upgrade holds, and {@code rednet} between two real computers. The computers of the reach tests are stand-ins that
 * write down the events queued on them ({@code CCPeripheralGameTests.TestComputer}); the other relays are rows of the level's list written
 * by hand, as {@code RelayGameTests.aLitRelayCarriesTheSignal} does it, since what makes a row lit has its own test.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRelayModemGameTests {
    private CCRelayModemGameTests() {}

    private static final int PING_COMPUTER = 5_226_029;
    private static final int PONG_COMPUTER = 5_226_030;
    private static final int BUSY_COMPUTER = 5_226_031;

    /** What a {@code RelayPeripheral} function does, which may throw what a script sees as a Lua error. */
    private interface LuaCall {
        void run() throws LuaException;
    }

    /**
     * Runs a program with the terminal redirected into a window, then writes the window's lines to {@code out.txt}, ending with {@code END}: the
     * form {@code CCRealComputerGameTests.printed} reads. Kept here, so that this class uses nothing of that class but its computer helpers.
     */
    /**
     * What a computer of the rednet test had done: whether it opened a modem ({@code found.txt}, written right after its
     * {@code peripheral.find}) and whether its program finished ({@code out.txt}).
     */
    private static String state(WritableMount folder) {
        try {
            String found = folder.exists("found.txt") ? "modem open " + CCRealComputerGameTests.read(folder, "found.txt").strip()
                    : "never reached its modem look";
            return found + (folder.exists("out.txt") ? ", finished" : ", not finished");
        } catch (IOException e) {
            return "its folder unreadable (" + e + "), not finished";
        }
    }

    private static String wrapped(String run) {
        return """
                local window = window.create(term.current(), 1, 1, 100, 40, false)
                local previous = term.redirect(window)
                local ok, result = pcall(function() %s end)
                term.redirect(previous)
                local file = fs.open("out.txt", "w")
                file.writeLine(tostring(ok) .. " " .. tostring(result))
                for y = 1, 40 do
                  file.writeLine((window.getLine(y):gsub("%%s+$", "")))
                end
                file.writeLine("END")
                file.close()
                """.formatted(run);
    }

    private static RelayBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.RELAY.get().defaultBlockState(), 3);
        return (RelayBlockEntity) level.getBlockEntity(pos);
    }

    /** A relay with power; the test waits for it to light and for its row in the list. */
    private static RelayBlockEntity placeCharged(ServerLevel level, BlockPos pos) {
        RelayBlockEntity relay = place(level, pos);
        relay.energy().receiveEnergy(relay.energyCapacity(), false);
        return relay;
    }

    private static boolean ready(ServerLevel level, BlockPos pos, RelayBlockEntity relay) {
        return level.getBlockState(pos).getValue(RelayBlock.LIT) && Relays.find(level.getServer(), relay.id()).isPresent();
    }

    private static void row(ServerLevel level, UUID id, BlockPos unloaded, Vec3 spot, boolean lit, boolean shielded) {
        Relays.note(level, new RelayList.Entry(id, unloaded, spot, lit, Optional.empty(), shielded));
    }

    private static void forget(ServerLevel level, UUID... ids) {
        for (UUID id : ids) {
            level.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, Relays.of(level).without(id));
        }
    }

    private static void expectLua(GameTestHelper helper, String message, LuaCall call) {
        try {
            call.run();
        } catch (LuaException e) {
            helper.assertTrue(e.getMessage().equals(message), "the Lua error reads \"" + e.getMessage() + "\", not \"" + message + "\"");
            return;
        }
        helper.fail("no Lua error, which should read \"" + message + "\"");
    }

    private static int heard(CCPeripheralGameTests.TestComputer computer) {
        return (int) computer.events.stream().filter(event -> event[0].equals("modem_message")).count();
    }

    /**
     * Its type is {@code modem} first and {@code void_reclaimer:relay} too, so {@code rednet} takes it and {@code peripheral.find} still finds
     * it by its old name. Channels are CC's: 0 to 65535, 128 at a time, a channel opened twice counted once, and a Lua error where CC's own
     * modem throws one. A relay with no power sends nothing and says nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "cc_relay_modem")
    public static void aRelayIsAModemWithCCsOwnLimits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(178_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity relay = place(level, pos);
            RelayPeripheral lua = new RelayPeripheral();
            var type = lua.getType();
            helper.assertTrue("modem".equals(type.getPrimaryType()), "the Relay's first type is " + type.getPrimaryType());
            helper.assertTrue(type.getAdditionalTypes().contains("void_reclaimer:relay"), "the Relay lost its own type: " + type.getAdditionalTypes());
            helper.assertTrue(lua.isWireless(relay), "the Relay's modem is a radio");
            CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("right");
            try {
                expectLua(helper, "Expected number in range 0-65535", () -> lua.open(relay, computer, 65_536));
                expectLua(helper, "Expected number in range 0-65535", () -> lua.open(relay, computer, -1));
                expectLua(helper, "Expected number in range 0-65535", () -> lua.isOpen(relay, computer, 70_000));
                expectLua(helper, "Expected number in range 0-65535", () -> lua.transmit(relay, computer, 1, 65_536, "x"));
                for (int channel = 0; channel < 128; channel++) {
                    lua.open(relay, computer, channel);
                }
                lua.open(relay, computer, 5);
                expectLua(helper, "Too many open channels", () -> lua.open(relay, computer, 200));
                helper.assertTrue(lua.isOpen(relay, computer, 127) && !lua.isOpen(relay, computer, 200), "isOpen lost count");
                lua.close(relay, computer, 0);
                lua.open(relay, computer, 200);
                helper.assertTrue(lua.isOpen(relay, computer, 200) && !lua.isOpen(relay, computer, 0), "a closed channel did not make room");
                helper.assertTrue(!lua.isOpen(relay, new CCPeripheralGameTests.TestComputer("left"), 5), "a channel the other computer opened is this one's");
                lua.closeAll(relay, computer);
                helper.assertTrue(!lua.isOpen(relay, computer, 5) && RelayModems.computers(relay.id()) == 0, "closeAll left a channel open");
                lua.open(relay, computer, 5);
                lua.transmit(relay, computer, 5, 5, "from a relay with no power");
                helper.assertTrue(computer.events.isEmpty(), "a relay with no power sent a message");
            } catch (LuaException e) {
                helper.fail("a Lua error where CC has none: " + e.getMessage());
            } finally {
                RelayModems.closeAll(relay.id(), computer);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                // A row of a block that was here stays on the list once its area is unloaded: a later test's chain would meet it.
                forget(level, relay.id());
            }
            helper.succeed();
        });
    }

    /**
     * A message costs the sending relay {@code relayModemMessageFe} from its buffer (the owner's answer of 2026-11-16, row
     * {@code n1116m-cost}), heard or not, and a relay stops sending at the point where it could not pay and still have the energy for its
     * next tick: a chatty script cannot put it out.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_relay_modem")
    public static void aMessageCostsTheSendingRelayAFewEnergyAndNeverItsNextTick(GameTestHelper helper) {
        BlockPos pos = new BlockPos(178_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            RelayBlockEntity sender = placeCharged(level, pos);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ready(level, pos, sender), "the Relay is not lit, or not on the list yet"))
                    .thenExecute(() -> {
                        int cost = com.voidreclaimer.Config.RELAY_MODEM_MESSAGE_FE.get();
                        int perTick = sender.energyPerTick();
                        var sends = new CCPeripheralGameTests.TestComputer("sends");
                        var beside = new CCPeripheralGameTests.TestComputer("beside");
                        RelayModems.open(sender.id(), sends, 5);
                        RelayModems.open(sender.id(), beside, 5);
                        boolean passed = false;
                        try {
                            RelayPeripheral lua = new RelayPeripheral();
                            int before = sender.storedEnergy();
                            lua.transmit(sender, sends, 5, 5, "heard");
                            helper.assertTrue(heard(beside) == 1, "the message was not heard");
                            helper.assertTrue(before - sender.storedEnergy() == cost, "a message took " + (before - sender.storedEnergy()) + " FE, not " + cost);

                            before = sender.storedEnergy();
                            lua.transmit(sender, sends, 9, 9, "nobody is listening");
                            helper.assertTrue(before - sender.storedEnergy() == cost,
                                    "a message nobody heard took " + (before - sender.storedEnergy()) + " FE, not " + cost);

                            // A chatty script: it sends until the relay can no longer pay and keep a tick of its own, and then no more.
                            int sent = 0;
                            while (sent < 2000) {
                                int heardBefore = heard(beside);
                                lua.transmit(sender, sends, 5, 5, "chatter");
                                if (heard(beside) == heardBefore) {
                                    break;
                                }
                                sent++;
                            }
                            helper.assertTrue(sent > 0 && sent < 2000, "the relay sent " + sent + " messages in a row: the cost or the stop is not there");
                            helper.assertTrue(sender.storedEnergy() >= perTick && sender.storedEnergy() < perTick + cost,
                                    "it stopped with " + sender.storedEnergy() + " FE, not between " + perTick + " and " + (perTick + cost - 1));
                            helper.assertTrue(level.getBlockState(pos).getValue(RelayBlock.LIT), "the relay went dark");
                            int left = sender.storedEnergy();
                            lua.transmit(sender, sends, 5, 5, "refused");
                            helper.assertTrue(sender.storedEnergy() == left, "a message that was refused still took energy");
                            passed = true;
                        } catch (LuaException e) {
                            helper.fail("a Lua error: " + e.getMessage());
                        } finally {
                            RelayModems.closeAll(sender.id(), sends);
                            RelayModems.closeAll(sender.id(), beside);
                            if (!passed) {
                                // A row of a block that was here stays on the list: a later test's chain would meet it.
                                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                                forget(level, sender.id());
                            }
                        }
                    })
                    // The energy the messages left it is still enough for the tick it ran: it did not go dark because of them.
                    .thenExecuteAfter(1, () -> {
                        try {
                            helper.assertTrue(level.getBlockState(pos).getValue(RelayBlock.LIT), "the relay went dark for its messages");
                        } finally {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            forget(level, sender.id());
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * A message reaches the computers with its channel open on this relay (never the one that sent it, at distance 0) and on every relay
     * with power that a chain of relays with power reaches (at their distance), and not one whose relay is dark, one past the chain's end,
     * one on another channel, one that closed it or one cut off; a chain a dark relay breaks does not carry it; a relay with no power sends
     * nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_relay_modem")
    public static void aMessageGoesOverTheChainOfRelaysWithPowerAndNoFurther(GameTestHelper helper) {
        BlockPos pos = new BlockPos(178_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            RelayBlockEntity sender = placeCharged(level, pos);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ready(level, pos, sender), "the Relay is not lit, or not on the list yet"))
                    .thenExecute(() -> {
                        UUID near = new UUID(178_400L, 1L);
                        UUID chain = new UUID(178_400L, 2L);
                        UUID far = new UUID(178_400L, 3L);
                        UUID dark = new UUID(178_400L, 4L);
                        BlockPos unloaded = new BlockPos(178_400, 80, 900_000);
                        Vec3 origin = Relays.find(server, sender.id()).orElseThrow().place().position();
                        double range = Signal.relayRange(server);
                        row(level, near, unloaded, origin.add(range * 0.5, 0, 0), true, false);
                        row(level, chain, unloaded, origin.add(range * 1.4, 0, 0), true, false);
                        row(level, far, unloaded, origin.add(range * 3.0, 0, 0), true, false);
                        row(level, dark, unloaded, origin.add(range * 0.3, 0, 0), false, false);
                        var sends = new CCPeripheralGameTests.TestComputer("sends");
                        var beside = new CCPeripheralGameTests.TestComputer("beside");
                        var elsewhere = new CCPeripheralGameTests.TestComputer("elsewhere");
                        var atNear = new CCPeripheralGameTests.TestComputer("near");
                        var atChain = new CCPeripheralGameTests.TestComputer("chain");
                        var atFar = new CCPeripheralGameTests.TestComputer("far");
                        var atDark = new CCPeripheralGameTests.TestComputer("dark");
                        RelayModems.open(sender.id(), sends, 5);
                        RelayModems.open(sender.id(), beside, 5);
                        RelayModems.open(sender.id(), elsewhere, 6);
                        RelayModems.open(near, atNear, 5);
                        RelayModems.open(chain, atChain, 5);
                        RelayModems.open(far, atFar, 5);
                        RelayModems.open(dark, atDark, 5);
                        var all = List.of(sends, beside, elsewhere, atNear, atChain, atFar, atDark);
                        try {
                            RelayPeripheral lua = new RelayPeripheral();
                            lua.transmit(sender, sends, 5, 7, "hello");
                            helper.assertTrue(heard(sends) == 0, "a computer heard what it sent");
                            helper.assertTrue(heard(elsewhere) == 0, "a computer heard a channel it had not opened");
                            helper.assertTrue(heard(atFar) == 0, "a message went past the end of the chain");
                            helper.assertTrue(heard(atDark) == 0, "a relay with no power heard");
                            helper.assertTrue(heard(beside) == 1 && heard(atNear) == 1 && heard(atChain) == 1,
                                    "heard: beside " + heard(beside) + ", near " + heard(atNear) + ", chain " + heard(atChain));
                            Object[] event = beside.events.get(0);
                            helper.assertTrue(event.length == 6 && event[1].equals("beside") && event[2].equals(5) && event[3].equals(7)
                                    && event[4].equals("hello") && event[5].equals(0.0), "the computer beside it heard " + java.util.Arrays.toString(event));
                            helper.assertTrue(Math.abs((double) atNear.events.get(0)[5] - range * 0.5) < 1.0E-6, "the near relay's distance " + atNear.events.get(0)[5]);
                            helper.assertTrue(Math.abs((double) atChain.events.get(0)[5] - range * 1.4) < 1.0E-6, "the chain's distance " + atChain.events.get(0)[5]);
                            helper.assertTrue(atChain.events.get(0)[1].equals("chain") && atChain.events.get(0)[2].equals(5), "the chain's computer heard " + java.util.Arrays.toString(atChain.events.get(0)));

                            // The relay between them goes dark: the far one is out of the sender's own reach.
                            row(level, near, unloaded, origin.add(range * 0.5, 0, 0), false, false);
                            lua.transmit(sender, sends, 5, 7, "again");
                            helper.assertTrue(heard(atChain) == 1 && heard(atNear) == 1, "a dark relay carried the message on: chain " + heard(atChain) + ", near " + heard(atNear));
                            helper.assertTrue(heard(beside) == 2, "the computer beside it missed the second message");

                            // It comes back; the near computer closes its channel, and the chain's computer is cut off.
                            row(level, near, unloaded, origin.add(range * 0.5, 0, 0), true, false);
                            RelayModems.close(near, atNear, 5);
                            atChain.attached = false;
                            lua.transmit(sender, sends, 5, 7, "third");
                            helper.assertTrue(heard(atNear) == 1, "a closed channel heard");
                            helper.assertTrue(RelayModems.computers(chain) == 0, "a computer that was cut off is still listed");
                            helper.assertTrue(heard(beside) == 3, "the computer beside it missed the third message");

                            // No power here: nothing is sent.
                            level.setBlock(pos, level.getBlockState(pos).setValue(RelayBlock.LIT, false), 3);
                            lua.transmit(sender, sends, 5, 7, "dark");
                            helper.assertTrue(heard(beside) == 3, "a relay with no power sent a message");
                        } catch (LuaException e) {
                            helper.fail("a Lua error: " + e.getMessage());
                        } finally {
                            for (var computer : all) {
                                RelayModems.closeAll(sender.id(), computer);
                                for (UUID id : new UUID[] {near, chain, far, dark}) {
                                    RelayModems.closeAll(id, computer);
                                }
                            }
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            forget(level, near, chain, far, dark, sender.id());
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * A storm takes down a weak hop, as it does a link: a relay at the edge of the sender's reach does not hear in an ion storm, and does
     * when the chain is shielded from the sender to it, and not when only the sender is.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_relay_modem_storm")
    public static void aStormCutsAWeakHopAndAShieldedChainHoldsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(178_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            RelayBlockEntity sender = placeCharged(level, pos);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ready(level, pos, sender), "the Relay is not lit, or not on the list yet"))
                    .thenExecute(() -> {
                        UUID edge = new UUID(178_800L, 1L);
                        BlockPos unloaded = new BlockPos(178_800, 80, 900_000);
                        Vec3 origin = Relays.find(server, sender.id()).orElseThrow().place().position();
                        double range = Signal.relayRange(server);
                        var listener = new CCPeripheralGameTests.TestComputer("edge");
                        row(level, edge, unloaded, origin.add(range * 0.97, 0, 0), true, false);
                        RelayModems.open(edge, listener, 5);
                        var sends = new CCPeripheralGameTests.TestComputer("sends");
                        try {
                            RelayPeripheral lua = new RelayPeripheral();
                            lua.transmit(sender, sends, 5, 5, "clear");
                            helper.assertTrue(heard(listener) == 1, "the weak hop did not carry in clear space");
                            level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER,
                                    new com.voidreclaimer.weather.WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
                            lua.transmit(sender, sends, 5, 5, "storm");
                            helper.assertTrue(heard(listener) == 1, "a storm left a weak hop alone");
                            sender.setIonShield(new ItemStack(ModItems.ION_SHIELD_UPGRADE.get()));
                            row(level, edge, unloaded, origin.add(range * 0.97, 0, 0), true, true);
                            // The sender's own row says it is shielded as it ticks; the live block says so at once, the list a tick later.
                            row(level, sender.id(), pos, origin, true, true);
                            lua.transmit(sender, sends, 5, 5, "shielded chain");
                            helper.assertTrue(heard(listener) == 2, "a shielded chain did not hold in a storm: heard " + heard(listener));
                            row(level, edge, unloaded, origin.add(range * 0.97, 0, 0), true, false);
                            lua.transmit(sender, sends, 5, 5, "one bare relay");
                            helper.assertTrue(heard(listener) == 2, "a bare relay on the chain was held by the other's shield");
                        } catch (LuaException e) {
                            helper.fail("a Lua error: " + e.getMessage());
                        } finally {
                            level.setData(com.voidreclaimer.registry.ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
                            RelayModems.closeAll(edge, listener);
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            forget(level, edge, sender.id());
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * Two real computers, each beside its own Relay, find the relay with {@code peripheral.find("modem", rednet.open)} and talk by
     * {@code rednet}: the first sends "ping" to the second by its computer id until it gets an answer, the second answers what it heard.
     * What a real computer's CC does with the relay as a modem: the type check of {@code rednet.open}, {@code open}, {@code isOpen},
     * {@code transmit} with a table, and the {@code modem_message} event with the table back.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_relay_modem_real")
    public static void aRealComputerHearsAnotherOverTheRelayNetworkWithRednet(GameTestHelper helper) {
        BlockPos pingAt = new BlockPos(611_000, 80, 0);
        TestAreas.inLoadedArea(helper, pingAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos pingRelay = pingAt.east();
            BlockPos pongAt = pingAt.east(8);
            BlockPos pongRelay = pongAt.west();
            UUID pingId = placeCharged(level, pingRelay).id();
            UUID pongId = placeCharged(level, pongRelay).id();
            WritableMount ping;
            WritableMount pong;
            try {
                // Stopped by what they have done, not by seconds: the ticks of the GameTest server run faster than a computer's own thread.
                ping = CCRealComputerGameTests.startComputerWith(helper, level, pingAt, PING_COMPUTER, wrapped("""
                        peripheral.find("modem", rednet.open)
                        local found = fs.open("found.txt", "w") found.write(tostring(rednet.isOpen())) found.close()
                        local heard
                        while not heard do
                          rednet.send(%d, "ping")
                          local from, message = rednet.receive(0.2)
                          if from == %d then heard = message end
                        end
                        print("ping heard " .. heard)""".formatted(PONG_COMPUTER, PONG_COMPUTER)));
                pong = CCRealComputerGameTests.startComputerWith(helper, level, pongAt, PONG_COMPUTER, wrapped("""
                        peripheral.find("modem", rednet.open)
                        local found = fs.open("found.txt", "w") found.write(tostring(rednet.isOpen())) found.close()
                        local from, message = rednet.receive()
                        rednet.send(from, "pong " .. message)
                        print("pong heard " .. message .. " from " .. from)"""));
            } catch (IOException e) {
                helper.fail("setting up the computers: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                // Which computer stalled, and whether each opened its Relay as a modem: it failed once stuck for 900 ticks (cc-rednet-relay-stuck).
                String seen = "ping " + state(ping) + "; pong " + state(pong);
                helper.assertTrue(!seen.contains("not finished"), "the computers have not both finished: " + seen);
                List<String> pinged = CCRealComputerGameTests.printed(helper, ping);
                List<String> ponged = CCRealComputerGameTests.printed(helper, pong);
                helper.assertTrue(pinged.equals(List.of("ping heard pong ping")), "the first computer printed " + pinged);
                helper.assertTrue(ponged.equals(List.of("pong heard ping from " + PING_COMPUTER)), "the second computer printed " + ponged);
                for (BlockPos at : new BlockPos[] {pingAt, pingRelay, pongAt, pongRelay}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                forget(level, pingId, pongId);
            });
        });
    }

    /**
     * A real computer that sends all the time still hears every message that comes in meanwhile (cc-rednet-relay-stuck): the relay's
     * {@code transmit} once waited for the server thread, and while a program waits so, CC's {@code parallel} (the shell beside
     * {@code rednet.run}) gives it no event but that wait's own, so a message heard during its own send was lost. The computer sends after
     * every event it pulls; a second relay sends it ten numbered messages, one a tick, and it must hear all ten, in order.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "cc_relay_modem_real")
    public static void aRealComputerThatSendsAllTheTimeStillHearsEveryMessage(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(613_000, 80, 0);
        TestAreas.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos ownAt = computerAt.east();
            BlockPos otherAt = computerAt.east(6);
            RelayBlockEntity own = placeCharged(level, ownAt);
            RelayBlockEntity other = placeCharged(level, otherAt);
            WritableMount folder;
            try {
                WritableMount before = dan200.computercraft.api.ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + BUSY_COMPUTER, 1_000_000L);
                if (before.exists("open.txt")) {
                    before.delete("open.txt");
                }
                folder = CCRealComputerGameTests.startComputerWith(helper, level, computerAt, BUSY_COMPUTER, wrapped("""
                        local modem = peripheral.find("modem")
                        modem.open(7)
                        local open = fs.open("open.txt", "w") open.close()
                        local heard = {}
                        local timer = os.startTimer(10)
                        while #heard < 10 do
                          modem.transmit(9, 9, "busy")
                          local event, a, channel, reply, message = os.pullEvent()
                          if event == "modem_message" and channel == 7 then heard[#heard + 1] = tostring(message)
                          elseif event == "timer" and a == timer then break end
                        end
                        print("heard " .. table.concat(heard, ","))"""));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            int[] sent = {0};
            // Run each tick until it passes: one numbered message a tick, once both relays are up and the computer listens.
            helper.succeedWhen(() -> {
                CCRealComputerGameTests.pace();
                if (sent[0] < 10 && ready(level, ownAt, own) && ready(level, otherAt, other) && exists(folder, "open.txt")) {
                    sent[0]++;
                    RelayModems.transmit(other, null, 7, 7, "m" + sent[0]);
                }
                helper.assertTrue(exists(folder, "out.txt"), "the computer has not finished, with " + sent[0] + " of 10 sent");
                List<String> printed = CCRealComputerGameTests.printed(helper, folder);
                helper.assertTrue(printed.equals(List.of("heard m1,m2,m3,m4,m5,m6,m7,m8,m9,m10")),
                        "the busy computer, sent " + sent[0] + ", printed " + printed);
                for (BlockPos at : new BlockPos[] {computerAt, ownAt, otherAt}) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }
                forget(level, own.id(), other.id());
            });
        });
    }

    private static boolean exists(WritableMount folder, String name) {
        try {
            return folder.exists(name);
        } catch (IOException e) {
            return false;
        }
    }
}
