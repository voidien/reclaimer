package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.ar.ProgramAr;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.network.DisplayScenePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.util.List;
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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Programs drawing through the global {@code display} ({@code compat/cc/DisplayApi}; docs/design/ui.md, "Display scene API"; the
 * {@code display-core} PR, from {@code ar-api}'s tests): on the {@code world} display through the HUD Link Mk II ({@code marks/ar/ProgramAr}),
 * and on a display an addon registers ({@link GameTestPack#PANEL}, the {@code display_target} registry's GameTest). Three real computers
 * run programs; the last test places real computers as a player places them (so CC's own registry knows each and its placer) and calls
 * {@code ProgramAr} as the world display does. Every computer has an id of its own far past what CC hands out, as in
 * {@link CCHudLinkGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCDisplayGameTests {
    private static final int REAL = 1_258_001;
    private static final int REAL_NO_MK2 = 1_259_001;
    private static final int REAL_PANEL = 1_264_001;
    private static final int REAL_REBIND = 1_265_001;
    /** Notes each value a call gave, joined by spaces, as a line of {@code said}. */
    private static final String NOTE = """
            local said = {}
            local function note(...)
              local got = table.pack(...)
              local out = {}
              for i = 1, got.n do out[i] = tostring(got[i]) end
              said[#said + 1] = table.concat(out, " ")
            end
            """;

    private CCDisplayGameTests() {}

    /** A survival player in deep space by {@code at} whose core carries {@code link}. */
    private static ServerPlayer carrying(GameTestHelper helper, BlockPos at, ItemStack link) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 4, at.getZ() + 0.5);
        helper.assertTrue(HudLinks.fit(player, link) == HudLinks.Fit.OK, "the test player's core took no Link");
        return player;
    }

    /** The changes the server sent in {@code got}, in order. */
    private static List<DisplayChange> changes(List<CustomPacketPayload> got) {
        return got.stream().map(payload -> ((DisplayScenePayload) payload).change()).toList();
    }

    /** Runs {@code startupLua} on a real computer at {@code at} placed by {@code player}; its folder. */
    private static WritableMount realComputer(GameTestHelper helper, ServerLevel level, BlockPos at, int id, ServerPlayer player, String startupLua)
            throws IOException {
        WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
        CCRealComputerGameTests.forgetWhole(folder, "drawn.txt", "go");
        WritableMount started = CCRealComputerGameTests.startComputerWith(helper, level, at, id, CCRealComputerGameTests.WRITE_WHOLE + startupLua);
        level.getBlockEntity(at).setData(ModAttachments.COMPUTER_PLACER, player.getUUID());
        return started;
    }

    private static boolean exists(GameTestHelper helper, WritableMount folder, String file) {
        try {
            return folder.exists(file);
        } catch (IOException e) {
            helper.fail("reading the computer's folder: " + e);
            return false;
        }
    }

    private static String read(GameTestHelper helper, WritableMount folder, String file) {
        try {
            return CCRealComputerGameTests.read(folder, file).strip();
        } catch (IOException e) {
            helper.fail("reading the computer's folder: " + e);
            return "";
        }
    }

    /**
     * A real computer the player placed, the player's core carrying a HUD Link Mk II: {@code display.list()} names the world, whose handle
     * says what it is and draws; the program makes a layer and puts a box, each {@code true}, and a kind or frame the world lacks is
     * {@code false, "unsupported"}. The player's scene holds the layer and box and the client is sent the layer's place and the box, with
     * no dimension. Then the computer shuts down: the scene goes and the client is told to clear it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerDrawsOnTheWorldForItsPlacerWithAMk2AndTurningItOffClearsIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_258_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            List<CustomPacketPayload> sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL, player, NOTE + """
                        said[#said + 1] = table.concat(display.list(), ",")
                        local world = display.get("world")
                        said[#said + 1] = world.getType()
                        local caps = world.getCapabilities()
                        said[#said + 1] = caps.dimensions .. " " .. table.concat(caps.kinds, ",") .. " " .. table.concat(caps.frames, ",") .. " "
                          .. table.concat(caps.units, ",") .. " " .. #caps.events .. " " .. tostring(caps.public)
                        said[#said + 1] = tostring(world.getSize())
                        local limits = world.getLimits()
                        said[#said + 1] = limits.objects .. " " .. limits.triangles .. " " .. limits.layers .. " " .. limits.rate .. " " .. limits.distance
                        note(world.setLayer("marks", { x = 10, y = 80, z = -20, yaw = 90 }))
                        note(world.put("marks", "dock", { kind = "box", w = 2, h = 3, d = 4, colour = 0x55FF55, through = true }))
                        note(world.put("marks", "panel", { kind = "rect" }))
                        note(world.setLayer("marks", { frame = "projector" }))
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        repeat sleep(0.05) until fs.exists("go")
                        os.shutdown()
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn.txt"), "the program has not drawn yet");
                    })
                    .thenExecute(() -> {
                        List<String> said = read(helper, written, "drawn.txt").lines().toList();
                        ArLimits limits = ArLimits.current();
                        List<String> expected = List.of("world", "void_reclaimer:world",
                                "3 box,sphere,cylinder,line,arrow,text,mesh,block,item world,body,head,vessel blocks 0 false", "nil",
                                limits.shapes() + " " + limits.triangles() + " " + limits.groups() + " " + limits.rate() + " " + limits.distance(),
                                "true", "true", "false unsupported", "false unsupported");
                        helper.assertTrue(said.equals(expected), "the program's calls said:\n" + String.join("\n", said));
                        ArScene scene = ProgramAr.scene(player.getUUID(), REAL);
                        ArGroup group = scene == null ? null : scene.groups().get("marks");
                        helper.assertTrue(group != null && group.x() == 10 && group.y() == 80 && group.z() == -20 && group.yaw() == 90
                                        && group.frame() == ArGroup.Frame.WORLD && group.shown(),
                                "the player's scene holds the layer " + group);
                        ArShape dock = group.shapes().get("dock");
                        helper.assertTrue(dock != null && dock.form().equals(new ArShape.Box(0, 0, 0, 2, 3, 4)) && dock.colour() == 0x55FF55
                                        && dock.through() && dock.alpha() == 1f && group.shapes().size() == 1,
                                "the player's scene holds the shapes " + group.shapes());
                        List<DisplayChange> got = changes(sent);
                        helper.assertTrue(got.size() == 2 && got.get(0) instanceof DisplayChange.Layer layer && layer.computer() == REAL
                                        && layer.display().equals(Displays.WORLD_ID) && layer.name().equals("marks") && layer.place().x() == 10
                                        && got.get(1).equals(new DisplayChange.Put(Displays.WORLD_ID, REAL, "marks", "dock", dock)),
                                "the client was sent " + got);
                        try {
                            CCRealComputerGameTests.write(written, "go", "");
                        } catch (IOException e) {
                            helper.fail("writing the computer's folder: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(!ProgramAr.computers(player.getUUID()).contains(REAL), "the computer is off and its shapes stayed");
                        helper.assertTrue(changes(sent).getLast().equals(new DisplayChange.Clear(Displays.WORLD_ID, REAL)),
                                "the client was not told to clear: " + changes(sent));
                    })
                    .thenExecute(() -> {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A real computer whose player's core carries the HUD Link Mk I: {@code hud} is linked, but the computer reaches no display, and
     * {@code display.get("world")} is {@code nil, "no_display"}.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerWithoutAMk2ReachesNoWorld(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_259_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK.get()));
            List<CustomPacketPayload> sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_NO_MK2, player, NOTE + """
                        note(hud.isLinked())
                        note(#display.list())
                        note(display.get("world"))
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn.txt"), "the program has not drawn yet");
                    })
                    .thenExecute(() -> {
                        String said = read(helper, written, "drawn.txt");
                        helper.assertTrue(said.equals("true\n0\nnil no_display"), "the program's calls said:\n" + said);
                        helper.assertTrue(ProgramAr.computers(player.getUUID()).isEmpty() && sent.isEmpty(),
                                "a computer with no Mk II drew: " + ProgramAr.computers(player.getUUID()) + ", sent " + changes(sent));
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A display an addon registers ({@link GameTestPack#PANEL}, 2D text in cells): a real computer it lets reach it finds it in
     * {@code display.list()}, reads its kind, capabilities and size through the handle, and every edit reaches the addon's target; a kind
     * or frame the panel does not list is {@code false, "unsupported"} and never reaches it. The world is still out of reach: no Mk II.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aDisplayAnAddonRegistersIsReachedThroughTheGlobal(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_264_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK.get()));
            GameTestPack.PANEL_EDITS.clear();
            GameTestPack.PANEL_COMPUTERS.add(REAL_PANEL);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_PANEL, player, NOTE + """
                        note(table.concat(display.list(), ","))
                        local panel = display.get("panel")
                        said[#said + 1] = panel.getType()
                        local caps = panel.getCapabilities()
                        said[#said + 1] = caps.dimensions .. " " .. table.concat(caps.kinds, ",") .. " " .. table.concat(caps.frames, ",") .. " " .. tostring(caps.public)
                        local size = panel.getSize()
                        said[#said + 1] = size.width .. "x" .. size.height .. " " .. panel.getLimits().objects
                        note(panel.setLayer("l", { frame = "cells" }))
                        note(panel.put("l", "a", { kind = "text" }))
                        note(panel.put("l", "b", { kind = "box" }))
                        note(panel.setLayer("l", { frame = "world" }))
                        note(panel.remove("l", "a"))
                        note(panel.removeLayer("l"))
                        note(panel.clear())
                        note(display.get("world"))
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        """);
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn.txt"), "the program has not drawn yet");
                    })
                    .thenExecute(() -> {
                        String said = read(helper, written, "drawn.txt");
                        helper.assertTrue(said.equals(String.join("\n", "panel", GameTestPack.PANEL.location().toString(), "2 text cells true",
                                        "20x4 4", "true", "true", "false unsupported", "false unsupported", "true", "true", "true", "nil no_display")),
                                "the program's calls said:\n" + said);
                        helper.assertTrue(GameTestPack.PANEL_EDITS.equals(List.of("setLayer l cells", "put l a text", "remove l a", "removeLayer l", "clear")),
                                "the addon's display was asked " + GameTestPack.PANEL_EDITS);
                        GameTestPack.PANEL_COMPUTERS.remove(REAL_PANEL);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A real computer draws a layer in the world at a point, turned, then moves it to the player's body with {@code keepWorld = true} (the
     * {@code display-rebind} PR): the layer is where it was in the world and keeps its world turn, read through the body's place and yaw
     * now. Then it moves to the head with {@code keepWorld}, read through the eyes and the look, and is still there. Then the player moves
     * and the body layer goes with the body: before the move it stood at the first point.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aLayerMovedToTheBodyWithKeepWorldStaysWhereItWasInTheWorld(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_265_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            player.setYRot(-70);
            player.setYBodyRot(40);
            player.setXRot(25);
            List<CustomPacketPayload> sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
            Vector3d point = new Vector3d(at.getX() + 6.5, 83.25, -4.75);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_REBIND, player, NOTE + """
                        local world = display.get("world")
                        note(world.setLayer("m", { x = %s, y = 83.25, z = -4.75, yaw = 30, pitch = 10 }))
                        note(world.setLayer("m", { frame = "body", keepWorld = true }))
                        note(world.setLayer("m", { keepPlace = "yes" }))
                        note(world.setLayer("m", { frame = "head", keepWorld = true }))
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        """.formatted(at.getX() + 6.5));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn.txt"), "the program has not drawn yet");
                    })
                    .thenExecute(() -> {
                        String said = read(helper, written, "drawn.txt");
                        helper.assertTrue(said.equals("true\ntrue\nfalse bad_group\ntrue"), "the program's calls said:\n" + said);
                        List<DisplayChange> got = changes(sent);
                        helper.assertTrue(got.size() == 3 && got.get(1) instanceof DisplayChange.Layer, "the client was sent " + got);
                        ArGroup layer = ((DisplayChange.Layer) got.get(1)).place();
                        helper.assertTrue(layer.frame() == ArGroup.Frame.PLAYER && layer.anchor() == ArGroup.Anchor.BODY,
                                "the layer was not moved to the body: " + layer);
                        // Read through the body as the test set it (feet, body yaw 40), not through the code under test.
                        ArRebind.Pose body = ArRebind.body(player.getX(), player.getY(), player.getZ(), 40);
                        Vector3d before = ArRebind.toWorld(body, layer.x(), layer.y(), layer.z());
                        helper.assertTrue(before.distance(point) < 1e-6, "the layer jumped from " + point + " to " + before);
                        Quaterniond turn = new Quaterniond(body.turn()).mul(ArRebind.turn(layer.yaw(), layer.pitch(), layer.roll()));
                        double[] angles = ArRebind.angles(turn);
                        helper.assertTrue(Math.abs(angles[0] - 30) < 1e-6 && Math.abs(angles[1] - 10) < 1e-6 && Math.abs(angles[2]) < 1e-6,
                                "the layer's world turn is " + angles[0] + ", " + angles[1] + ", " + angles[2]);
                        helper.assertTrue(got.get(1).equals(new DisplayChange.Layer(Displays.WORLD_ID, REAL_REBIND, "m", layer)),
                                "the client was sent " + got);
                        // Then to the head with keepWorld: read through the eyes and the look as the test set them (yaw -70, down 25).
                        ArScene scene = ProgramAr.scene(player.getUUID(), REAL_REBIND);
                        ArGroup onHead = scene == null ? null : scene.groups().get("m");
                        helper.assertTrue(onHead != null && onHead.anchor() == ArGroup.Anchor.HEAD, "the layer is not on the head: " + onHead);
                        ArRebind.Pose head = ArRebind.head(player.getX(), player.getEyeY(), player.getZ(), -70, 25);
                        Vector3d fromHead = ArRebind.toWorld(head, onHead.x(), onHead.y(), onHead.z());
                        helper.assertTrue(fromHead.distance(point) < 1e-6, "the head layer jumped from " + point + " to " + fromHead);
                        double[] headAngles = ArRebind.angles(new Quaterniond(head.turn()).mul(ArRebind.turn(onHead.yaw(), onHead.pitch(),
                                onHead.roll())));
                        helper.assertTrue(Math.abs(headAngles[0] - 30) < 1e-6 && Math.abs(headAngles[1] - 10) < 1e-6
                                && Math.abs(headAngles[2]) < 1e-6, "the head layer's world turn is " + headAngles[0] + ", " + headAngles[1] + ", "
                                + headAngles[2]);
                        player.teleportTo(player.getX() + 3, player.getY() - 2, player.getZ() + 1);
                        Vector3d after = ArRebind.toWorld(ArRebind.body(player.getX(), player.getY(), player.getZ(), 40), layer.x(), layer.y(),
                                layer.z());
                        helper.assertTrue(after.distance(new Vector3d(point).add(3, -2, 1)) < 1e-6, "the layer did not go with the body: " + after);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Computers placed by hand, called as the API calls: a vessel's frame on no vessel is {@code no_vessel}; one computer's 21st change in a
     * second is too fast, and {@code clear} still goes through; another computer draws on; and when the Mk II comes out of the core, every
     * computer's shapes go and the client is told to clear them all.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theRateNoVesselAndTheMk2LeavingTheCore(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_260_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            List<CustomPacketPayload> sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
            ProgramHud.Caller fast = placed(helper, player, level, at.south(2), 1_260_001);
            ProgramHud.Caller other = placed(helper, player, level, at.south(4), 1_260_002);
            ProgramHud.Result noVessel = ProgramAr.setGroup(server, fast, "hull", ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL), () -> null);
            helper.assertTrue(!noVessel.done() && ProgramAr.NO_VESSEL.equals(noVessel.why()), "a vessel's frame on no vessel gave " + noVessel);
            helper.assertTrue(ProgramAr.setGroup(server, fast, "g", ArGroup.Options.NONE, () -> null).done(), "the group was refused");
            int rate = ArLimits.current().rate();
            for (int i = 2; i < rate; i++) {
                helper.assertTrue(ProgramAr.add(server, fast, "g", "s" + i, ArShape.of(new ArShape.Box(i, 0, 0, 1, 1, 1))).done(), "change " + (i + 1) + " was refused");
            }
            ProgramHud.Result tooFast = ProgramAr.add(server, fast, "g", "one more", ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1)));
            helper.assertTrue(!tooFast.done() && ProgramHud.TOO_FAST.equals(tooFast.why()), "change " + (rate + 1) + " in a tick gave " + tooFast);
            helper.assertTrue(!ProgramAr.scene(player.getUUID(), fast.id()).groups().get("g").shapes().containsKey("one more"), "a change too fast was drawn");
            helper.assertTrue(ProgramAr.setGroup(server, other, "g", ArGroup.Options.NONE, () -> null).done()
                    && ProgramAr.add(server, other, "g", "s", ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1))).done(), "another computer shared the rate");
            helper.assertTrue(ProgramAr.clear(server, fast).done() && ProgramAr.scene(player.getUUID(), fast.id()) == null, "clear was counted toward the rate");
            helper.assertTrue(ProgramAr.setGroup(server, fast, "back", ArGroup.Options.NONE, () -> null).why().equals(ProgramHud.TOO_FAST),
                    "a change after the clear was not too fast");
            HudLinks.remove(player);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        helper.assertTrue(ProgramAr.computers(player.getUUID()).isEmpty(), "the Mk II came out and shapes stayed");
                        helper.assertTrue(changes(sent).getLast().equals(new DisplayChange.ClearAll(Displays.WORLD_ID)),
                                "the client was not told to clear all: " + changes(sent).getLast());
                    })
                    .thenExecute(() -> {
                        ProgramHud.Result noMk2 = ProgramAr.clear(server, other);
                        helper.assertTrue(!noMk2.done() && ProgramAr.NO_MK2.equals(noMk2.why()), "clear with the Mk II out gave " + noMk2);
                        for (BlockPos pos : BlockPos.betweenClosed(at, at.offset(0, 1, 4))) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        }
                        TestPlayers.stopRecording(player);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** A computer {@code player} placed by hand on a stone at {@code under}, given the id {@code id} before it starts. */
    private static ProgramHud.Caller placed(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos under, int id) {
        BlockEntity block = CCComputerPlacerGameTests.placeAs(helper, player, level, under, "computer_normal");
        CCComputerPlacerGameTests.setId(block, id);
        helper.assertTrue(CCComputerPlacerGameTests.start(block) == id, "the placed computer did not take the id " + id);
        return new ProgramHud.Caller(id, "", level.dimension());
    }
}
