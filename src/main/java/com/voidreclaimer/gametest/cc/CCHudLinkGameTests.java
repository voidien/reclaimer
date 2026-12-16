package com.voidreclaimer.gametest.cc;

import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.compat.cc.ComputerBoots;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudTables;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.ProgramPanels;
import com.voidreclaimer.marks.ProgramRate;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.marks.Waypoints;
import com.voidreclaimer.network.HudPanelsPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.jump.JumpMarks;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Programs drawing on their player's HUD through the HUD Link ({@code marks/ProgramHud}; docs/design/ui.md, "HUD Link"), through the
 * {@code display} API's {@code "hud"} display since {@code display-hud-retire} took the {@code hud} global away. Two real computers run
 * programs (one draws through {@code display.get("hud")}, one finds no {@code hud}); the rest place real computers as their players place
 * them (so CC's own registry knows each and its placer) and call {@code ProgramHud} as the {@code "hud"} display does ({@code marks/HudDisplay}).
 * Every computer has an id of its own far past what CC hands out, so no other test's computer shares its boot count.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCHudLinkGameTests {
    private static final int REAL = 1_251_001;
    private static final int REAL_OTHER = 1_251_002;
    private static final int REAL_NO_HUD = 1_279_001;
    /** The layer the computers called from Java draw in. */
    private static final String LAYER = "main";

    private CCHudLinkGameTests() {}

    /** A survival player in deep space at {@code x} whose core carries a HUD Link. */
    private static ServerPlayer linked(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 4, at.getZ() + 0.5);
        helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the test player's core took no Link");
        return player;
    }

    /** A computer {@code player} placed by hand on a stone at {@code under}, given the id {@code id} before it starts. */
    private static ProgramHud.Caller placed(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos under, int id, String label) {
        BlockEntity block = CCComputerPlacerGameTests.placeAs(helper, player, level, under, "computer_normal");
        CCComputerPlacerGameTests.setId(block, id);
        helper.assertTrue(CCComputerPlacerGameTests.start(block) == id, "the placed computer did not take the id " + id);
        return new ProgramHud.Caller(id, label, level.dimension());
    }

    /** Makes the layer {@link #LAYER} on the computer's {@code "hud"} display, or keeps it: one change toward the rate. */
    private static ProgramHud.Result layer(MinecraftServer server, ProgramHud.Caller caller) {
        return ProgramHud.setLayer(server, caller, LAYER, null, null);
    }

    /** Puts a line at {@code row} in {@link #LAYER} as {@code display.get("hud").put} does, its id {@code "row <row>"}. */
    private static ProgramHud.Result line(MinecraftServer server, ProgramHud.Caller caller, int row, String text) {
        return put(server, caller, "row " + row, Map.of("kind", "text", "row", (double) row, "text", text));
    }

    /** Puts a gauge at {@code slot} in {@link #LAYER}, its id {@code "slot <slot>"}. */
    private static ProgramHud.Result gauge(MinecraftServer server, ProgramHud.Caller caller, int slot, String label, double value) {
        return put(server, caller, "slot " + slot, Map.of("kind", "gauge", "slot", (double) slot, "label", label, "value", value));
    }

    private static ProgramHud.Result put(MinecraftServer server, ProgramHud.Caller caller, String id, Map<?, ?> table) {
        HudTables.Read<HudTables.Spec> spec = HudTables.object(table);
        return ProgramHud.put(server, caller, LAYER, id, spec.value(), spec.why());
    }

    private static void clear(ServerLevel level, BlockPos at, int south) {
        for (BlockPos pos : BlockPos.betweenClosed(at, at.offset(0, 1, south))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** A wait until the last panels the server sent in {@code got} pass {@code test}; it fails after {@link #CLIENT_WAIT} ticks. */
    private static Runnable untilClientHolds(GameTestHelper helper, List<CustomPacketPayload> got, String what,
            java.util.function.Predicate<List<ProgramPanel>> test) {
        return TestPlayers.untilLastSent(helper, got, HudPanelsPayload.class, CLIENT_WAIT, what, payload -> test.test(payload.panels()));
    }

    /** How long a test waits, once the server's side holds, for the panels the client is sent to show it: a tick or two is usual. */
    private static final int CLIENT_WAIT = 100;

    /**
     * A real computer the player placed runs a program: it reaches the {@code "hud"} display, puts three lines and two gauges under its
     * label and marks a waypoint through it; the panel reaches the player's client and the waypoint is the player's, by the computer, and no jump mark. Then it
     * reboots: its panel goes and another computer's stays; that one is broken, and its panel goes too.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_hud")
    public static void aRealComputerDrawsOnItsPlacersHudAndARebootTakesOnlyItsPanel(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_251_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = linked(helper, at);
            List<CustomPacketPayload> sent = TestPlayers.record(player, HudPanelsPayload.TYPE);
            ProgramHud.Caller other = placed(helper, player, level, at.south(3), REAL_OTHER, "Other");
            helper.assertTrue(layer(server, other).done() && line(server, other, 1, "other's line").done(), "the other computer could not draw");
            WritableMount folder;
            try {
                folder = ComputerCraftAPI.createSaveDirMount(server, "computer/" + REAL, 1_000_000L);
                CCRealComputerGameTests.forgetWhole(folder, "drawn.txt", "after.txt", "go");
                folder = CCRealComputerGameTests.startComputerWith(helper, level, at, REAL, CCRealComputerGameTests.WRITE_WHOLE + """
                        if fs.exists("drawn.txt") then
                          writeWhole("after.txt", "again")
                          return
                        end
                        os.setComputerLabel("Reactor")
                        local said = {}
                        local function note(ok, why) said[#said + 1] = tostring(ok) .. " " .. tostring(why) end
                        local h = display.get("hud")
                        note(h ~= nil)
                        note(h.setLayer("reactor"))
                        note(h.put("reactor", "state", { kind = "text", row = 1, text = "Reactor online" }))
                        note(h.put("reactor", "fuel", { kind = "text", row = 2, text = "Fuel 82%", colour = "lime" }))
                        note(h.put("reactor", "cargo", { kind = "text", row = 3, text = "Cargo 3/8" }))
                        note(h.put("reactor", "fuelBar", { kind = "gauge", slot = 1, label = "Fuel", value = 0.82, colour = 0x55FF55 }))
                        note(h.put("reactor", "heat", { kind = "gauge", slot = 2, label = "Heat", value = 0.3 }))
                        note(h.addWaypoint("Depot", 10, 80, -20, "orange"))
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        repeat sleep(0.05) until fs.exists("go")
                        os.reboot()
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            level.getBlockEntity(at).setData(ModAttachments.COMPUTER_PLACER, player.getUUID());
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        try {
                            helper.assertTrue(written.exists("drawn.txt"), "the program has not drawn yet");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    // The program's puts run on CC's thread, and a panel goes out at the end of the tick it changed in, so the
                    // program can finish a tick before its last put reaches the client: wait for the whole panel, not the first one.
                    .thenWaitUntil(untilClientHolds(helper, sent, "the player's client was not sent the program's whole panel",
                            last -> last.stream().anyMatch(panel -> panel.computer() == REAL && panel.gauges().size() == 2)))
                    .thenExecute(() -> {
                        String said;
                        try {
                            said = CCRealComputerGameTests.read(written, "drawn.txt").strip();
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                            return;
                        }
                        helper.assertTrue(said.lines().allMatch(line -> line.equals("true nil")), "the program's calls said:\n" + said);
                        ProgramPanel panel = TestPlayers.lastSent(sent, HudPanelsPayload.class).panels().stream().filter(p -> p.computer() == REAL).findFirst().orElseThrow();
                        helper.assertTrue(panel.title().equals("Reactor") && panel.lines().size() == 3 && panel.gauges().size() == 2
                                        && panel.lines().get(1).text().equals("Fuel 82%") && Math.abs(panel.gauges().getFirst().value() - 0.82f) < 1e-6
                                        && panel.gauges().getFirst().colour() == 0x55FF55,
                                "the client got the panel " + panel);
                        Waypoints list = PlayerWaypoints.of(player);
                        Waypoint depot = list.named("Depot").orElse(null);
                        helper.assertTrue(depot != null && depot.source().equals(ProgramHud.source(REAL)) && depot.shown()
                                        && depot.at().equals(new Vec3(10, 80, -20)) && depot.dimension().equals(level.dimension()),
                                "the program's waypoint is " + depot);
                        helper.assertTrue(list.jumpMarks().stream().noneMatch(mark -> mark.name().equals("Depot")), "the program's waypoint is a jump mark");
                        try {
                            CCRealComputerGameTests.write(written, "go", "");
                        } catch (IOException e) {
                            helper.fail("writing the computer's folder: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        try {
                            helper.assertTrue(written.exists("after.txt"), "the computer has not started again yet");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        List<Integer> computers = ProgramHud.panels(player.getUUID()).stream().map(ProgramPanel::computer).toList();
                        helper.assertTrue(computers.equals(List.of(REAL_OTHER)), "after the reboot the panels are those of " + computers);
                    })
                    .thenWaitUntil(untilClientHolds(helper, sent, "after the reboot the client does not hold only the other's panel",
                            last -> last.stream().map(ProgramPanel::computer).toList().equals(List.of(REAL_OTHER))))
                    .thenExecute(() -> level.setBlock(at.south(3).above(), Blocks.AIR.defaultBlockState(), 3))
                    .thenWaitUntil(() -> helper.assertTrue(ProgramHud.panels(player.getUUID()).isEmpty(),
                            "a broken computer's panel stayed: " + ProgramHud.panels(player.getUUID())))
                    .thenWaitUntil(untilClientHolds(helper, sent, "the client still holds a broken computer's panel", List::isEmpty))
                    .thenExecute(() -> {
                        clear(level, at, 3);
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * The {@code hud} global is gone ({@code display-hud-retire}; no wrapper): on a real computer {@code hud} is nil, an old program's
     * {@code hud.setLine} stops with CC's plain error, "attempt to index global 'hud' (a nil value)", and {@code display} is there.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_hud")
    public static void aRealComputerHasNoHudGlobal(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_279_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            WritableMount folder;
            try {
                folder = ComputerCraftAPI.createSaveDirMount(server, "computer/" + REAL_NO_HUD, 1_000_000L);
                CCRealComputerGameTests.forgetWhole(folder, "said.txt");
                folder = CCRealComputerGameTests.startComputerWith(helper, level, at, REAL_NO_HUD, CCRealComputerGameTests.WRITE_WHOLE + """
                        local said = { type(hud) }
                        local ok, err = pcall(function() return hud.setLine(1, "an old program") end)
                        said[#said + 1] = tostring(ok)
                        said[#said + 1] = tostring(err)
                        said[#said + 1] = type(display)
                        writeWhole("said.txt", table.concat(said, "\\n"))
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        try {
                            helper.assertTrue(written.exists("said.txt"), "the program has not run yet");
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        List<String> said;
                        try {
                            said = CCRealComputerGameTests.read(written, "said.txt").strip().lines().toList();
                        } catch (IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                            return;
                        }
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        helper.assertTrue(said.size() == 4 && said.get(0).equals("nil") && said.get(1).equals("false")
                                        && said.get(2).matches(".*:\\d+: attempt to index global 'hud' \\(a nil value\\)")
                                        && said.get(3).equals("table"),
                                "the program said " + said);
                    })
                    .thenSucceed();
        });
    }

    /** A computer a stranger placed draws on the stranger's HUD alone, never on another's, and only once the stranger has a Link. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStrangersComputerDrawsOnlyOnItsOwnPlayersHud(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_252_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer owner = linked(helper, at);
            ServerPlayer stranger = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 4, at.getZ() + 0.5);
            ProgramHud.Caller strangers = placed(helper, stranger, level, at.south(2), 1_252_001, "Stranger");
            ProgramHud.Result refused = layer(server, strangers);
            boolean ownerEmpty = ProgramHud.panels(owner.getUUID()).isEmpty();
            HudLinks.fit(stranger, new ItemStack(ModItems.HUD_LINK.get()));
            ProgramHud.Result drawnLayer = layer(server, strangers);
            ProgramHud.Result drawn = line(server, strangers, 1, "hello");
            List<ProgramPanel> ownerAfter = ProgramHud.panels(owner.getUUID());
            List<ProgramPanel> strangerAfter = ProgramHud.panels(stranger.getUUID());
            clear(level, at, 2);
            TestPlayers.remove(owner);
            TestPlayers.remove(stranger);
            helper.assertTrue(!refused.done() && ProgramHud.NO_LINK.equals(refused.why()), "a computer of a player with no Link drew: " + refused);
            helper.assertTrue(ownerEmpty && ownerAfter.isEmpty(), "a stranger's computer drew on another player's HUD: " + ownerAfter);
            helper.assertTrue(drawnLayer.done() && drawn.done() && strangerAfter.size() == 1 && strangerAfter.getFirst().computer() == 1_252_001,
                    "a stranger's computer did not draw on the stranger's own HUD: " + drawn + ", " + strangerAfter);
            helper.succeed();
        });
    }

    /** Without a player the computer counts as, or without a Link, a draw gives false and why and a read gives nothing and why. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void noPlayerOrNoLinkGivesFalseAndWhy(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_253_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 4, at.getZ() + 0.5);
            ProgramHud.Caller own = placed(helper, player, level, at.south(2), 1_253_001, "");
            level.setBlock(at.south(4), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(at.south(4), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal")).defaultBlockState(), 3);
            BlockEntity nobodys = level.getBlockEntity(at.south(4));
            CCComputerPlacerGameTests.setId(nobodys, 1_253_002);
            CCComputerPlacerGameTests.start(nobodys);
            ProgramHud.Caller nobody = new ProgramHud.Caller(1_253_002, "", level.dimension());
            ProgramHud.Result noLink = gauge(server, own, 1, "Fuel", 0.5);
            ProgramHud.Result noLinkLayer = layer(server, own);
            ProgramHud.Read<List<Waypoint>> noLinkRead = ProgramHud.waypoints(server, own);
            ProgramHud.Result noLinkWaypoint = ProgramHud.addWaypoint(server, own, "Here", Vec3.ZERO, Waypoint.DEFAULT_COLOUR);
            ProgramHud.Result noPlayer = line(server, nobody, 1, "hello");
            ProgramHud.Read<List<Waypoint>> noPlayerRead = ProgramHud.waypoints(server, nobody);
            boolean drewNothing = ProgramHud.panels(player.getUUID()).isEmpty() && PlayerWaypoints.of(player).named("Here").isEmpty();
            clear(level, at, 4);
            TestPlayers.remove(player);
            helper.assertTrue(!noLink.done() && ProgramHud.NO_LINK.equals(noLink.why()), "a draw with no Link gave " + noLink);
            helper.assertTrue(!noLinkLayer.done() && ProgramHud.NO_LINK.equals(noLinkLayer.why()), "a layer with no Link gave " + noLinkLayer);
            helper.assertTrue(noLinkRead.value() == null && ProgramHud.NO_LINK.equals(noLinkRead.why()), "a read with no Link gave " + noLinkRead);
            helper.assertTrue(!noLinkWaypoint.done() && ProgramHud.NO_LINK.equals(noLinkWaypoint.why()), "a waypoint with no Link gave " + noLinkWaypoint);
            helper.assertTrue(!noPlayer.done() && ProgramHud.NO_PLAYER.equals(noPlayer.why()), "a computer no player placed drew: " + noPlayer);
            helper.assertTrue(noPlayerRead.value() == null && ProgramHud.NO_PLAYER.equals(noPlayerRead.why()), "a read with no player gave " + noPlayerRead);
            helper.assertTrue(drewNothing, "a refused call drew or marked something");
            helper.succeed();
        });
    }

    /**
     * Two computers of one player share 16 lines and 8 gauges: a line or gauge past the total is refused from either, a line already there
     * still changes; and one computer's eleventh change in a second (its layer counts) is refused as too fast. The gauges are drawn a second
     * later, when the rate has room again.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void twoComputersShareTheLimits(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_254_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = linked(helper, at);
            ProgramHud.Caller first = placed(helper, player, level, at.south(2), 1_254_001, "First");
            ProgramHud.Caller second = placed(helper, player, level, at.south(4), 1_254_002, "Second");
            List<String> results = new ArrayList<>();
            // Each computer: its layer and 8 lines, 9 changes in this tick.
            for (ProgramHud.Caller caller : List.of(first, second)) {
                results.add(layer(server, caller).why());
                for (int i = 1; i <= 8; i++) {
                    results.add(line(server, caller, i, "line " + i).why());
                }
            }
            String seventeenth = line(server, second, 9, "one too many").why();
            String changed = line(server, first, 1, "changed at the limit").why();
            String fast = line(server, first, 2, "the eleventh").why();
            int[] lines = ProgramHud.used(player.getUUID());
            List<String> gauges = new ArrayList<>();
            helper.startSequence()
                    .thenIdle(ProgramRate.WINDOW + 1)
                    .thenExecute(() -> {
                        for (int i = 1; i <= 5; i++) {
                            gauges.add(gauge(server, first, i, "f" + i, i / 10.0).why());
                        }
                        for (int i = 1; i <= 3; i++) {
                            gauges.add(gauge(server, second, i, "s" + i, i / 10.0).why());
                        }
                        String ninth = gauge(server, second, 4, "one too many", 1).why();
                        int[] used = ProgramHud.used(player.getUUID());
                        clear(level, at, 4);
                        TestPlayers.remove(player);
                        helper.assertTrue(results.stream().allMatch(why -> why == null), "draws within the limits were refused: " + results);
                        helper.assertTrue(ProgramPanels.TOO_MANY_LINES.equals(seventeenth), "a 17th line over two computers gave " + seventeenth);
                        helper.assertTrue(changed == null, "a line already there could not change at the limit: " + changed);
                        helper.assertTrue(ProgramHud.TOO_FAST.equals(fast), "an 11th change in a second gave " + fast);
                        helper.assertTrue(lines[0] == 16, "the computers use " + lines[0] + " lines");
                        helper.assertTrue(gauges.stream().allMatch(why -> why == null), "gauges within the limits were refused: " + gauges);
                        helper.assertTrue(ProgramPanels.TOO_MANY_GAUGES.equals(ninth), "a 9th gauge over two computers gave " + ninth);
                        helper.assertTrue(used[0] == 16 && used[1] == 8, "the computers use " + used[0] + " lines and " + used[1] + " gauges");
                    })
                    .thenSucceed();
        });
    }

    /**
     * A program's waypoints are saved with the computer as their source, count toward the player's 32 and the computers' 16, are never jump
     * marks, and a program removes only its own computer's.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aProgramsWaypointIsSavedCountsAndIsNoJumpMark(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_255_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = linked(helper, at);
            ProgramHud.Caller a = placed(helper, player, level, at.south(2), 1_255_001, "A");
            ProgramHud.Caller b = placed(helper, player, level, at.south(4), 1_255_002, "B");
            ProgramHud.Caller c = placed(helper, player, level, at.south(6), 1_255_003, "C");
            for (int i = 1; i <= 16; i++) {
                PlayerWaypoints.put(player, Waypoint.mark("Mine" + i, level.dimension(), new Vec3(i, 80, 0)));
            }
            List<String> adds = new ArrayList<>();
            // Seven from A, eight from B and one from C: the computers' 16. Each computer keeps to its ten changes a second.
            for (int i = 1; i <= 8; i++) {
                if (i <= 7) {
                    adds.add(ProgramHud.addWaypoint(server, a, "A" + i, new Vec3(i, 90, 0), 0xFF8000).why());
                }
                adds.add(ProgramHud.addWaypoint(server, b, "B" + i, new Vec3(i, 100, 0), 0xFF8000).why());
            }
            adds.add(ProgramHud.addWaypoint(server, c, "C1", Vec3.ZERO, 0xFF8000).why());
            String pastComputers = ProgramHud.addWaypoint(server, b, "B9", Vec3.ZERO, 0xFF8000).why();
            String removedOwn = ProgramHud.removeWaypoint(server, a, "A1").why();
            PlayerWaypoints.put(player, Waypoint.mark("Mine17", level.dimension(), Vec3.ZERO));
            String pastAll = ProgramHud.addWaypoint(server, b, "B9", Vec3.ZERO, 0xFF8000).why();
            String notYours = ProgramHud.removeWaypoint(server, c, "Mine1").why();
            String othersName = ProgramHud.addWaypoint(server, c, "a2", Vec3.ZERO, 0xFF8000).why();
            String playersName = ProgramHud.addWaypoint(server, c, "Mine2", Vec3.ZERO, 0xFF8000).why();
            String moved = ProgramHud.addWaypoint(server, a, "A2", new Vec3(5, 5, 5), 0xFF8000).why();
            String hidden = ProgramHud.showWaypoint(server, a, "A2", false).why();
            Waypoints list = PlayerWaypoints.of(player);
            ProgramHud.Read<List<Waypoint>> read = ProgramHud.waypoints(server, c);
            HudMarks saved = HudMarks.CODEC.parse(JsonOps.INSTANCE,
                    HudMarks.CODEC.encodeStart(JsonOps.INSTANCE, player.getData(ModAttachments.HUD_MARKS)).getOrThrow()).getOrThrow();
            Waypoint savedA2 = saved.waypoints().named("A2").orElse(null);
            clear(level, at, 6);
            TestPlayers.remove(player);
            helper.assertTrue(adds.stream().allMatch(why -> why == null), "waypoints within the caps were refused: " + adds);
            helper.assertTrue(ProgramHud.TOO_MANY_WAYPOINTS.equals(pastComputers), "a 17th computer's waypoint gave " + pastComputers);
            helper.assertTrue(removedOwn == null, "a computer could not remove its own waypoint: " + removedOwn);
            helper.assertTrue(ProgramHud.FULL.equals(pastAll), "a 33rd waypoint gave " + pastAll);
            helper.assertTrue(ProgramHud.NOT_YOURS.equals(notYours), "a program removing the player's waypoint gave " + notYours);
            helper.assertTrue(ProgramHud.NAME_TAKEN.equals(othersName) && ProgramHud.NAME_TAKEN.equals(playersName),
                    "taking another's name gave " + othersName + " and " + playersName);
            helper.assertTrue(moved == null && hidden == null, "a computer moving and hiding its own waypoint gave " + moved + ", " + hidden);
            helper.assertTrue(list.size() == 32 && ProgramHud.computers(list) == 15, "the list holds " + list.size() + ", " + ProgramHud.computers(list) + " by computers");
            helper.assertTrue(list.jumpMarks().size() == 17 && list.jumpMarks().stream().allMatch(mark -> mark.source().equals(Waypoint.PLAYER)),
                    "the jump marks are " + list.jumpMarks().stream().map(Waypoint::name).toList());
            helper.assertTrue(read.value() != null && read.value().size() == 32, "a program read " + read);
            helper.assertTrue(savedA2 != null && savedA2.source().equals(ProgramHud.source(1_255_001)) && !savedA2.shown()
                    && savedA2.at().equals(new Vec3(5, 5, 5)), "the saved waypoint read back as " + savedA2);
            helper.succeed();
        });
    }

    /** Taking the Link out of the core takes every program's panel off the HUD, and the client is told; a draw after is refused. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void takingTheLinkOutClearsThePanels(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_256_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = linked(helper, at);
            List<CustomPacketPayload> sent = TestPlayers.record(player, HudPanelsPayload.TYPE);
            ProgramHud.Caller first = placed(helper, player, level, at.south(2), 1_256_001, "First");
            ProgramHud.Caller second = placed(helper, player, level, at.south(4), 1_256_002, "Second");
            helper.assertTrue(layer(server, first).done() && line(server, first, 1, "one").done()
                    && layer(server, second).done() && gauge(server, second, 1, "two", 0.5).done(), "the computers could not draw");
            helper.startSequence()
                    .thenWaitUntil(untilClientHolds(helper, sent, "the panels were not sent", last -> last.size() == 2))
                    .thenExecute(() -> HudLinks.remove(player))
                    .thenWaitUntil(() -> helper.assertTrue(ProgramHud.panels(player.getUUID()).isEmpty(),
                            "with the Link out the panels are " + ProgramHud.panels(player.getUUID())))
                    .thenWaitUntil(untilClientHolds(helper, sent, "with the Link out the client still holds panels", List::isEmpty))
                    .thenExecute(() -> {
                        ProgramHud.Result after = line(server, first, 1, "again");
                        boolean noScene = ProgramHud.scene(player.getUUID(), 1_256_001) == null;
                        clear(level, at, 4);
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                        helper.assertTrue(!after.done() && ProgramHud.NO_LINK.equals(after.why()), "a draw with the Link out gave " + after);
                        helper.assertTrue(noScene, "with the Link out the computer's layers stayed");
                    })
                    .thenSucceed();
        });
    }

    /**
     * A draw that reaches the server thread after its computer stopped (its boot taken when the program called) is refused and leaves no
     * panel; the player's own mark on a name a program's waypoint has makes that waypoint the player's, a jump place the program cannot touch.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDrawFromBeforeAStopLeavesNoPanelAndAPlayersMarkTakesAProgramsName(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_257_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = linked(helper, at);
            ProgramHud.Caller before = placed(helper, player, level, at.south(2), 1_257_001, "Before");
            ComputerBoots.bump(1_257_001);
            ProgramHud.Result lateLayer = layer(server, before);
            ProgramHud.Result late = line(server, before, 1, "from before the stop");
            boolean noPanel = ProgramHud.panels(player.getUUID()).isEmpty() && ProgramHud.scene(player.getUUID(), 1_257_001) == null;
            ProgramHud.Caller now = new ProgramHud.Caller(1_257_001, "Now", level.dimension());
            String added = ProgramHud.addWaypoint(server, now, "Depot", Vec3.ZERO, 0xFF8000).why();
            boolean marked = JumpMarks.mark(player, "Depot").isPresent();
            Waypoint depot = PlayerWaypoints.of(player).named("Depot").orElse(null);
            String removed = ProgramHud.removeWaypoint(server, now, "Depot").why();
            boolean jumpPlace = PlayerWaypoints.of(player).jumpMarks().stream().anyMatch(mark -> mark.name().equals("Depot"));
            clear(level, at, 2);
            TestPlayers.remove(player);
            helper.assertTrue(!late.done() && ProgramHud.STOPPED.equals(late.why()) && ProgramHud.STOPPED.equals(lateLayer.why()),
                    "a draw from before the stop gave " + late + ", its layer " + lateLayer);
            helper.assertTrue(noPanel, "a draw from before the stop left a panel: " + ProgramHud.panels(player.getUUID()));
            helper.assertTrue(added == null && marked, "the program's waypoint gave " + added + ", the player's mark " + marked);
            helper.assertTrue(depot != null && depot.source().equals(Waypoint.PLAYER), "the player's mark over the program's name is " + depot);
            helper.assertTrue(ProgramHud.NOT_YOURS.equals(removed) && jumpPlace, "the program then removing it gave " + removed + ", a jump place " + jumpPlace);
            helper.succeed();
        });
    }
}
