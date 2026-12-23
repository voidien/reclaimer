package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.marks.display.Displays;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.marks.HudScene;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.ProgramPanels;
import com.voidreclaimer.marks.ProgramRate;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ar.ArEdits;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.ar.ProgramAr;
import com.voidreclaimer.marks.ar.WorldDisplay;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.marks.display.DisplayPoints;
import com.voidreclaimer.marks.display.RayPick;
import com.voidreclaimer.network.DisplayScenePayload;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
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
    private static final int REAL_MONITOR = 1_266_001;
    private static final int REAL_HUD = 1_271_001;
    private static final int REAL_NO_LINK = 1_272_001;
    private static final int REAL_HUD_RATE = 1_273_001;
    private static final int REAL_HUD_BATCH = 1_274_001;
    private static final int REAL_REBIND = 1_265_001;
    private static final int REAL_POINT = 1_275_001;
    private static final int REAL_MIRROR = 1_283_001;
    private static final int REAL_FEED = 1_291_001;
    private static final int REAL_LET_GO = 1_749_001;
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
        return DisplayRigs.carrying(helper, at, link);
    }

    /** The changes the server sent in {@code got}, in order. */
    private static List<DisplayChange> changes(TestPlayers.Recorder got) {
        return got.all(DisplayScenePayload.class).stream().map(DisplayScenePayload::change).toList();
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
            DisplayRigs.Rig rig = DisplayRigs.mk2(helper, at);
            ServerLevel level = rig.level();
            ServerPlayer player = rig.player();
            TestPlayers.Recorder sent = rig.sent();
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
                        List<String> expected = List.of("world,hud", "void_reclaimer:world",
                                "3 box,sphere,cylinder,line,arrow,text,mesh,block,item,feed world,body,head,vessel blocks 2 false", "nil",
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
                        rig.assertClientHolds(helper, REAL);
                        try {
                            CCRealComputerGameTests.write(written, "go", "");
                        } catch (IOException e) {
                            helper.fail("writing the computer's folder: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(!ProgramAr.computers(player.getUUID()).contains(REAL), "the computer is off and its shapes stayed");
                    })
                    .thenWaitUntil(sent.untilLastSent(helper, DisplayScenePayload.class, 100, "the client was not told to clear",
                            last -> last.change().equals(new DisplayChange.Clear(Displays.WORLD_ID, REAL))))
                    .thenExecute(() -> {
                        rig.assertClientHolds(helper, REAL);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        rig.end();
                    })
                    .thenSucceed();
        });
    }

    /**
     * A real computer whose placer carries a Mk II puts an {@code interact} box and a plain one on the world display; the player's look
     * and use, handed to {@link DisplayPoints#receive} as the payload's handler does, reach the program as {@code display_look}, then
     * {@code display_click}, then the leave: the point in the layer's frame. A look at the plain box, a point two blocks off the button
     * and a second look at the same button add nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerHearsItsPlacersLookAndClickOnAnInteractiveObject(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_275_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            DisplayRigs.Rig rig = DisplayRigs.mk2(helper, at);
            ServerLevel level = rig.level();
            ServerPlayer player = rig.player();
            Vec3 place = new Vec3(at.getX() + 0.5, at.getY() + 6, at.getZ() + 8.5);
            WritableMount folder;
            try {
                CCRealComputerGameTests.forgetWhole(ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + REAL_POINT, 1_000_000L),
                        "heard.txt");
                folder = realComputer(helper, level, at, REAL_POINT, player, NOTE + """
                        local world = display.get("world")
                        note(world.setLayer("ui", { x = PX, y = PY, z = PZ }))
                        note(world.put("ui", "button", { kind = "box", w = 2, h = 2, d = 2, interact = true }))
                        note(world.put("ui", "label", { kind = "box", z = -20, w = 2, h = 2, d = 2 }))
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        local heard = {}
                        while not fs.exists("go") do
                          local timer = os.startTimer(0.05)
                          local e = table.pack(os.pullEvent())
                          if e[1] == "display_look" or e[1] == "display_click" then
                            local out = {}
                            for i = 1, e.n do
                              out[i] = type(e[i]) == "number" and tostring(math.floor(e[i] * 10 + 0.5)) or tostring(e[i])
                            end
                            heard[#heard + 1] = table.concat(out, " ")
                            writeWhole("heard.txt", table.concat(heard, "\\n"))
                          end
                        end
                        os.shutdown()
                        """.replace("PX", Double.toString(place.x)).replace("PY", Double.toString(place.y)).replace("PZ", Double.toString(place.z)));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            String name = player.getGameProfile().getName();
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn.txt"), "the program has not drawn yet");
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(read(helper, written, "drawn.txt").equals("true\ntrue\ntrue"), "the program's calls said "
                                + read(helper, written, "drawn.txt"));
                        Vec3 eye = player.getEyePosition();
                        Vec3 to = place.subtract(eye);
                        player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
                        player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
                        Vec3 look = player.getLookAngle();
                        double t = RayPick.hit(new ArShape.Box(place.x, place.y, place.z, 2, 2, 2), eye.x, eye.y, eye.z, look.x, look.y, look.z);
                        Vec3 hit = eye.add(look.scale(t));
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "ui", "label", hit);
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "ui", "button", hit.add(0, 2, 0));
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "ui", "button", hit);
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "ui", "button", hit);
                        DisplayPoints.receive(player, DisplayPoints.Kind.CLICK, Displays.WORLD_ID, REAL_POINT, "ui", "button", hit);
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "", "", eye);
                        // The fifth look in the window: a leave is not counted against the rate, so turning back is heard.
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "ui", "button", hit);
                        // Away again (heard), then a sixth look the rate drops: the leave after it is not heard, nothing being looked at.
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "", "", eye);
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "ui", "button", hit);
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_POINT, "", "", eye);
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "heard.txt") && read(helper, written, "heard.txt").lines().count() >= 3,
                                "the program heard " + (exists(helper, written, "heard.txt") ? read(helper, written, "heard.txt") : "nothing"));
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        String heard = read(helper, written, "heard.txt");
                        String expected = "display_look world ui button " + name + " 0 0 -10\n"
                                + "display_click world ui button " + name + " 0 0 -10\n"
                                + "display_look world nil nil " + name + "\n"
                                + "display_look world ui button " + name + " 0 0 -10\n"
                                + "display_look world nil nil " + name;
                        helper.assertTrue(heard.equals(expected), "the program heard:\n" + heard + "\nnot:\n" + expected);
                        try {
                            CCRealComputerGameTests.write(written, "go", "");
                        } catch (IOException e) {
                            helper.fail("writing the computer's folder: " + e);
                        }
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(!ProgramAr.computers(player.getUUID()).contains(REAL_POINT), "the computer is still on");
                    })
                    .thenExecute(() -> {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        rig.end();
                    })
                    .thenSucceed();
        });
    }

    /**
     * A real computer whose player's core carries the HUD Link Mk I: it reaches the {@code "hud"} display but no world, and
     * {@code display.get("world")} is {@code nil, "no_display", "no_mk2"}.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerWithoutAMk2ReachesNoWorld(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_259_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK.get()));
            TestPlayers.Recorder sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_NO_MK2, player, NOTE + """
                        note(display.get("hud") ~= nil)
                        note(table.concat(display.list(), ","))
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
                        helper.assertTrue(said.equals("true\nhud\nnil no_display no_mk2"), "the program's calls said:\n" + said);
                        helper.assertTrue(ProgramAr.computers(player.getUUID()).isEmpty() && sent.count(DisplayScenePayload.class) == 0,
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
                        local names = display.list()
                        table.sort(names)
                        note(table.concat(names, ","))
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
                        helper.assertTrue(said.equals(String.join("\n", "hud,panel", GameTestPack.PANEL.location().toString(), "2 text cells true",
                                        "20x4 4", "true", "true", "false unsupported", "false unsupported", "true", "true", "true",
                                        "nil no_display no_mk2")),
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
            DisplayRigs.Rig rig = DisplayRigs.mk2(helper, at);
            ServerLevel level = rig.level();
            ServerPlayer player = rig.player();
            player.setYRot(-70);
            player.setYBodyRot(40);
            player.setXRot(25);
            TestPlayers.Recorder sent = rig.sent();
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
                        helper.assertTrue(said.equals("true\ntrue\nfalse bad_layer\ntrue"), "the program's calls said:\n" + said);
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
                        rig.assertClientHolds(helper, REAL_REBIND);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        rig.end();
                    })
                    .thenSucceed();
        });
    }

    /**
     * The {@code "hud"} display (the {@code display-hud2d} PR): a real computer its player placed, the player's core carrying a HUD Link
     * Mk I, reaches {@code "hud"} (and no world), reads what it is, and draws a line at a row, a gauge at a slot and a line at {@code y = 1}
     * (the last row) on the computer's panel, and a line of another layer beside them; a {@code box} is {@code unsupported} and a row
     * another object holds {@code taken}. A hidden layer's line is kept in the scene and not drawn. Then, past the rate's second, a
     * waypoint made through the handle is the player's, by the computer, and hidden through it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerDrawsLinesAndGaugesOnTheHudDisplay(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_271_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK.get()));
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_HUD, player, NOTE + """
                        os.setComputerLabel("Reactor")
                        note(table.concat(display.list(), ","))
                        local h = display.get("hud")
                        note(h.getType())
                        local caps = h.getCapabilities()
                        note(caps.dimensions, table.concat(caps.kinds, ","), table.concat(caps.frames, ","), table.concat(caps.units, ","),
                          #caps.events, caps.public)
                        local size = h.getSize()
                        note(size.rows, size.gauges)
                        local lim = h.getLimits()
                        note(lim.rows, lim.gauges, lim.layers, lim.rate, lim.waypoints, lim.mostWaypoints)
                        note(h.setLayer("main"))
                        note(h.put("main", "status", { kind = "text", row = 1, text = "Reactor online" }))
                        note(h.put("main", "fuel", { kind = "gauge", slot = 1, label = "Fuel", value = 0.82, colour = "lime" }))
                        note(h.put("main", "last", { kind = "text", y = 1, text = "Bottom" }))
                        note(h.put("main", "frame", { kind = "box" }))
                        note(h.put("main", "again", { kind = "text", row = 1 }))
                        note(h.setLayer("more"))
                        note(h.put("more", "two", { kind = "text", row = 2, text = "From another layer" }))
                        note(h.getLimits().rowsUsed)
                        note(h.setLayer("hidden", { shown = false }))
                        note(h.put("hidden", "secret", { kind = "text", row = 5, text = "secret" }))
                        sleep(1.1)
                        note(h.addWaypoint("Depot", 10, 80, -20, "orange"))
                        note(h.removeWaypoint("Nowhere"))
                        local wps = h.getWaypoints()
                        note(#wps, wps[1].name, wps[1].mine)
                        note(h.showWaypoint("Depot", false))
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
                        String expected = String.join("\n", "hud", "void_reclaimer:hud", "2 text,gauge,feed panel rows 0 false", "16 8",
                                "16 8 24 10 16 " + PlayerWaypoints.most(), "true", "true", "true", "true", "false unsupported", "false taken",
                                "true", "true", "3", "true", "true", "true", "false no_such_waypoint", "1 Depot true", "true");
                        helper.assertTrue(said.equals(expected), "the program's calls said:\n" + said);
                        ProgramPanel panel = ProgramHud.panels(player.getUUID()).stream().filter(p -> p.computer() == REAL_HUD).findFirst().orElse(null);
                        helper.assertTrue(panel != null && panel.title().equals("Reactor")
                                        && panel.lines().stream().map(line -> line.index() + " " + line.text()).toList()
                                                .equals(List.of("1 Reactor online", "2 From another layer", "16 Bottom"))
                                        && panel.gauges().size() == 1 && panel.gauges().getFirst().label().equals("Fuel")
                                        && Math.abs(panel.gauges().getFirst().value() - 0.82f) < 1e-6
                                        && panel.gauges().getFirst().colour() == net.minecraft.world.item.DyeColor.LIME.getTextColor(),
                                "the player's panel is " + panel);
                        HudScene scene = ProgramHud.scene(player.getUUID(), REAL_HUD);
                        HudScene.Layer hidden = scene == null ? null : scene.layer("hidden");
                        helper.assertTrue(hidden != null && !hidden.shown() && hidden.objects().get("secret") instanceof HudScene.Text text
                                        && text.line().text().equals("secret") && text.index() == 5,
                                "the hidden layer is " + (hidden == null ? null : hidden.objects()));
                        Waypoint depot = PlayerWaypoints.of(player).named("Depot").orElse(null);
                        helper.assertTrue(depot != null && depot.source().equals(ProgramHud.source(REAL_HUD)) && !depot.shown()
                                        && depot.at().equals(new Vec3(10, 80, -20)),
                                "the handle's waypoint is " + depot);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A camera feed through the display API ({@code cam-display-feed}, ship cameras PR 9; the rules {@code docs/CC_PERIPHERALS.md} and
     * {@code help vr/display-api} state): a real computer whose placer carries a Mk II puts a {@code feed} of camera 7 on the world, a flat
     * panel 2.4 wide in a head layer, and the player's scene holds it and the client is sent it; a feed with no camera, camera 0 or a
     * fraction is {@code bad_object}. On the HUD a feed is the panel's one picture: the first is {@code true}, a second {@code taken}, the
     * first may change camera, and the panel sent to the player shows it, beside a full line, as no line of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerShowsACameraFeedOnTheWorldAndTheHud(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_291_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            DisplayRigs.Rig rig = DisplayRigs.mk2(helper, at);
            ServerLevel level = rig.level();
            ServerPlayer player = rig.player();
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_FEED, player, NOTE + """
                        local world = display.get("world")
                        note(world.setLayer("cam", { frame = "head" }))
                        note(world.put("cam", "view", { kind = "feed", camera = 7, z = 2, w = 2.4, alpha = 0.9 }))
                        note(world.put("cam", "none", { kind = "feed" }))
                        note(world.put("cam", "zero", { kind = "feed", camera = 0 }))
                        note(world.put("cam", "half", { kind = "feed", camera = 1.5 }))
                        local h = display.get("hud")
                        note(h.setLayer("main"))
                        note(h.put("main", "status", { kind = "text", row = 1, text = "Bridge" }))
                        note(h.put("main", "view", { kind = "feed", camera = 7 }))
                        note(h.put("main", "other", { kind = "feed", camera = 8 }))
                        note(h.put("main", "view", { kind = "feed", camera = 9 }))
                        note(h.getLimits().rowsUsed)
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
                        String expected = String.join("\n", "true", "true", "false bad_object", "false bad_object", "false bad_object", "true",
                                "true", "true", "false taken", "true", "1");
                        helper.assertTrue(said.equals(expected), "the program's calls said:\n" + said);
                        ArScene scene = ProgramAr.scene(player.getUUID(), REAL_FEED);
                        ArGroup group = scene == null ? null : scene.groups().get("cam");
                        ArShape view = group == null ? null : group.shapes().get("view");
                        helper.assertTrue(view != null && view.form().equals(new ArShape.Feed(0, 0, 2, 7, 2.4)) && view.alpha() == 0.9f
                                        && group.shapes().size() == 1,
                                "the player's scene holds " + (group == null ? null : group.shapes()));
                        helper.assertTrue(rig.changes().contains(new DisplayChange.Put(Displays.WORLD_ID, REAL_FEED, "cam", "view", view)),
                                "the client was not sent the feed: " + rig.changes());
                        rig.assertClientHolds(helper, REAL_FEED);
                        ProgramPanel panel = ProgramHud.panels(player.getUUID()).stream().filter(p -> p.computer() == REAL_FEED).findFirst().orElse(null);
                        helper.assertTrue(panel != null && panel.feed() == 9 && panel.lines().size() == 1 && panel.gauges().isEmpty(),
                                "the player's panel is " + panel);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        rig.end();
                    })
                    .thenSucceed();
        });
    }

    /**
     * The {@code "hud"} display's rate (the rule {@code docs/CC_PERIPHERALS.md} and {@code help vr/display-api} state): {@code cc.hudRate}
     * changes a second, over all the computer's layers; {@code clear()} and an {@code unsupported} kind are not counted. So after a clear, a
     * {@code setLayer}, an unsupported {@code put}, then a second {@code setLayer} and 8 {@code put}s over the two layers are the 10, and
     * the next {@code put} is {@code too_fast} when it lands within the second ({@link #pastTheRate}).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void theHudDisplaysRateCountsEveryLayerButNoClearOrUnsupportedKind(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_273_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK.get()));
            ProgramRate.Watch rate = ProgramRate.watch(REAL_HUD_RATE);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_HUD_RATE, player, NOTE + """
                        local h = display.get("hud")
                        note(h.getLimits().rate)
                        note(h.clear())
                        note(h.setLayer("rate"))
                        note(h.put("rate", "frame", { kind = "box" }))
                        -- The other 10 at once: CC runs the queued calls in order, in as many ticks as its main-thread budget takes.
                        local got, calls = {}, {}
                        local function say(ok, why) return why and (tostring(ok) .. " " .. why) or tostring(ok) end
                        calls[1] = function() got[1] = say(h.setLayer("other")) end
                        for i = 1, 4 do
                          calls[#calls + 1] = function() got[1 + i] = say(h.put("other", "o" .. i, { kind = "text", row = i, text = "o" .. i })) end
                        end
                        for i = 1, 5 do
                          calls[#calls + 1] = function() got[5 + i] = say(h.put("rate", "r" .. i, { kind = "text", row = 9 + i, text = "r" .. i })) end
                        end
                        parallel.waitForAll(table.unpack(calls))
                        for i = 1, 10 do note(got[i]) end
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
                        List<ProgramRate.Check> checks = rate.checks();
                        rate.close();
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(player);
                        String expected = String.join("\n", "10", "true", "true", "false unsupported", "true", "true", "true", "true", "true",
                                "true", "true", "true", "true", pastTheRate(helper, checks, 11));
                        helper.assertTrue(said.equals(expected), "the program's calls said:\n" + said + "\nand the rate's checks were " + checks);
                    })
                    .thenSucceed();
        });
    }

    /**
     * What a real computer's change past the rate said, read from when it was counted (fix-hud-putall-order): CC runs a program's queued
     * calls on the server thread as its main-thread budget allows (5 ms a computer, 10 ms in all, a tick), so in a busy batch, or after one
     * slow call, they spread over more ticks than a second's 20 and the window runs out between them (red {@code main} on afc93d99c). The
     * rate must have been asked {@code counted} times (a {@code putAll} once), let all but the last through, and refused the last
     * ({@code too_fast}) exactly when it came within {@link ProgramRate#WINDOW} ticks of the first: the rule, whatever the ticks were.
     */
    private static String pastTheRate(GameTestHelper helper, List<ProgramRate.Check> checks, int counted) {
        helper.assertTrue(checks.size() == counted && checks.subList(0, counted - 1).stream().allMatch(ProgramRate.Check::allowed),
                "the rate was asked " + checks.size() + " times, not " + counted + " with all but the last let through: " + checks);
        ProgramRate.Check last = checks.get(counted - 1);
        boolean within = last.tick() - checks.get(0).tick() < ProgramRate.WINDOW;
        helper.assertTrue(last.allowed() != within, "the change " + (last.tick() - checks.get(0).tick()) + " ticks after the first of "
                + (counted - 1) + " was " + (last.allowed() ? "let through" : "refused") + ": " + checks);
        return within ? "false " + ProgramHud.TOO_FAST : "true";
    }

    /**
     * {@code putAll} on the {@code "hud"} display (the {@code display-putall} PR; the rule {@code docs/CC_PERIPHERALS.md} and
     * {@code help vr/display-api} state): a program refreshes 12 lines with one {@code putAll} three times within a second, each one change
     * toward the computer's 10 a second ({@code cc.hudRate}), never {@code too_fast}. A batch with one row another object holds is refused whole, naming that
     * id, and leaves the panel as it was; an unsupported kind names its id; an empty table and one past the display's 24 objects count
     * nothing. So the layer, the three refreshes and the refused batch are 5 of the 10, 5 {@code remove}s are the rest, and the next
     * {@code putAll} is {@code too_fast} when it lands within the second ({@link #pastTheRate}).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerRefreshesTwelveHudLinesWithPutAllAsOneChangeEach(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_274_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK.get()));
            ProgramRate.Watch rate = ProgramRate.watch(REAL_HUD_BATCH);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_HUD_BATCH, player, NOTE + """
                        local h = display.get("hud")
                        local function lines(tag)
                          local t = {}
                          for i = 1, 12 do t[string.format("l%02d", i)] = { kind = "text", row = i, text = tag .. " " .. i } end
                          return t
                        end
                        local tooMany = {}
                        for i = 1, 25 do tooMany["x" .. i] = { kind = "text", row = 1 } end
                        local steps = {
                          function() return h.setLayer("lines") end,
                          function() return h.putAll("lines", lines("a")) end,
                          function() return h.putAll("lines", lines("b")) end,
                          function() return h.putAll("lines", lines("c")) end,
                          function() return h.putAll("lines", { l01 = { kind = "text", row = 1, text = "changed" }, zz = { kind = "text", row = 2 } }) end,
                          function() return h.putAll("lines", { a = { kind = "text", row = 13 }, b = { kind = "box" }, c = { kind = "box" } }) end,
                          function() return h.putAll("lines", {}) end,
                          function() return h.putAll("lines", tooMany) end,
                        }
                        for i = 1, 5 do steps[#steps + 1] = function() return h.remove("lines", "none" .. i) end end
                        steps[#steps + 1] = function() return h.putAll("lines", lines("d")) end
                        local got, calls = {}, {}
                        for i, step in ipairs(steps) do
                          calls[i] = function()
                            local r = table.pack(step())
                            local out = {}
                            for j = 1, r.n do out[j] = tostring(r[j]) end
                            got[i] = table.concat(out, " ")
                          end
                        end
                        parallel.waitForAll(table.unpack(calls))
                        for i = 1, #steps do note(got[i]) end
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
                        List<ProgramRate.Check> checks = rate.checks();
                        rate.close();
                        ProgramPanel panel = ProgramHud.panels(player.getUUID()).stream().filter(p -> p.computer() == REAL_HUD_BATCH).findFirst()
                                .orElse(null);
                        HudScene scene = ProgramHud.scene(player.getUUID(), REAL_HUD_BATCH);
                        String held = scene == null ? null : scene.layer("lines").objects().size() + " " + scene.layer("lines").objects().keySet();
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(player);
                        // A last putAll let through (a slow run) shows d, else the third refresh, c.
                        String last = pastTheRate(helper, checks, 11);
                        String expected = String.join("\n", "true", "true", "true", "true", "false " + ProgramPanels.TAKEN + " zz", "false unsupported b", "true",
                                "false " + Displays.TOO_MANY_OBJECTS, "false " + ArScene.NO_SUCH_SHAPE, "false " + ArScene.NO_SUCH_SHAPE,
                                "false " + ArScene.NO_SUCH_SHAPE, "false " + ArScene.NO_SUCH_SHAPE, "false " + ArScene.NO_SUCH_SHAPE, last);
                        helper.assertTrue(said.equals(expected), "the program's calls said:\n" + said + "\nand the rate's checks were " + checks);
                        String tag = last.equals("true") ? "d" : "c";
                        List<String> shown = panel == null ? List.of() : panel.lines().stream().map(line -> line.index() + " " + line.text()).toList();
                        List<String> wanted = java.util.stream.IntStream.rangeClosed(1, 12).mapToObj(i -> i + " " + tag + " " + i).toList();
                        helper.assertTrue(shown.equals(wanted), "the player's panel shows " + shown);
                        helper.assertTrue(held != null && held.startsWith("12 "), "the scene's layer holds " + held);
                    })
                    .thenSucceed();
        });
    }

    /**
     * With no HUD Link the {@code "hud"} display is out of reach: {@code display.list()} is empty and {@code display.get("hud")} gives
     * {@code nil, "no_display"} with why ({@code no_link}).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerWithoutALinkReachesNoHudAndIsToldWhy(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_272_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 4, at.getZ() + 0.5);
            WritableMount folder;
            try {
                folder = realComputer(helper, level, at, REAL_NO_LINK, player, NOTE + """
                        note(#display.list())
                        note(display.get("hud"))
                        note(display.get("nothing"))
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
                        helper.assertTrue(said.equals("0\nnil no_display no_link\nnil no_display"),
                                "the program's calls said:\n" + said);
                        helper.assertTrue(ProgramHud.panels(player.getUUID()).isEmpty(), "a computer with no Link drew");
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Computers placed by hand, called as the API calls: a vessel's frame on no vessel is {@code no_vessel}; one computer's 21st change in a
     * second is too fast, and {@code clear} still goes through; another computer draws on; and when the Mk II comes out of the core, every
     * computer's shapes go and the client is told to clear them all. A {@code putAll} of two boxes sends each as a {@code Put}; one with a
     * bad shape sends nothing and leaves the scene as it was, and one of more boxes than the rate a second through {@link WorldDisplay}
     * is one change, put in the layer it names (display-putall).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theRateNoVesselAndTheMk2LeavingTheCore(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_260_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MinecraftServer server = level.getServer();
            ServerPlayer player = carrying(helper, at, new ItemStack(ModItems.HUD_LINK_MK2.get()));
            TestPlayers.Recorder sent = TestPlayers.record(player, DisplayScenePayload.TYPE);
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
            // putAll (display-putall): its objects reach the client as one Put each; one refused object leaves the scene and the client alone.
            ArShape box = ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1));
            int before = sent.count(DisplayScenePayload.class);
            helper.assertTrue(ProgramAr.addAll(server, other, "g", List.of(new ArEdits.Entry("b1", box, ArScene.BAD_SHAPE),
                    new ArEdits.Entry("b2", box, ArScene.BAD_SHAPE))) == null, "a batch of two boxes was refused");
            List<String> put = changes(sent).subList(before, sent.count(DisplayScenePayload.class)).stream()
                    .map(change -> change instanceof DisplayChange.Put one ? one.id() : change.toString()).toList();
            helper.assertTrue(put.equals(List.of("b1", "b2")), "the batch sent " + put);
            DisplayTarget.Refusal refused = ProgramAr.addAll(server, other, "g", List.of(new ArEdits.Entry("b3", box, ArScene.BAD_SHAPE),
                    new ArEdits.Entry("b4", null, ArScene.BAD_SHAPE)));
            helper.assertTrue(new DisplayTarget.Refusal(ArScene.BAD_SHAPE, "b4").equals(refused)
                            && !ProgramAr.scene(player.getUUID(), other.id()).groups().get("g").shapes().containsKey("b3") && sent.count(DisplayScenePayload.class) == before + 2,
                    "a batch with a bad shape gave " + refused + " and sent " + (sent.count(DisplayScenePayload.class) - before));
            // One putAll of more boxes than the world's changes a second, through the display as the handle calls it: one change, in its layer.
            SortedMap<String, Map<?, ?>> many = new TreeMap<>();
            for (int i = 0; i < rate + 5; i++) {
                many.put("m" + i, Map.of("kind", "box"));
            }
            DisplayComputer computer = new DisplayComputer(server, other.id(), null, other.boot(), level, at.south(4));
            DisplayTarget.Refusal manyRefused = new WorldDisplay().putAll(computer, WorldDisplay.NAME, "g", many).apply();
            helper.assertTrue(manyRefused == null
                            && ProgramAr.scene(player.getUUID(), other.id()).groups().get("g").shapes().keySet().containsAll(many.keySet()),
                    "a putAll of " + many.size() + " boxes gave " + manyRefused);
            helper.assertTrue(ProgramAr.clear(server, fast).done() && ProgramAr.scene(player.getUUID(), fast.id()) == null, "clear was counted toward the rate");
            helper.assertTrue(ProgramAr.setGroup(server, fast, "back", ArGroup.Options.NONE, () -> null).why().equals(ProgramHud.TOO_FAST),
                    "a change after the clear was not too fast");
            HudLinks.remove(player);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ProgramAr.computers(player.getUUID()).isEmpty(), "the Mk II came out and shapes stayed"))
                    .thenWaitUntil(sent.untilLastSent(helper, DisplayScenePayload.class, 100, "the client was not told to clear all",
                            last -> last.change().equals(new DisplayChange.ClearAll(Displays.WORLD_ID))))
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

    /**
     * A real computer with CC's own Advanced Monitor beside it, and no player (a monitor is public, so it needs none): the ROM's autorun
     * file has added the monitor to {@code display.list()} by its peripheral name, and its handle says what it draws. A private layer is
     * refused; a public one takes a rect and text, which the monitor's own terminal holds, cell by cell, as CC keeps it; a circle is
     * {@code unsupported}. A touch on the text is a {@code display_click} of the text, one on the rect's far corner one of the rect, each
     * once, queued after the touches (the {@code display-events-monitor} PR; the touches are queued by the program, as CC queues them).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerDrawsOnTheMonitorBesideItThroughTheRomsAdapter(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_266_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Block monitor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "monitor_advanced"));
            helper.assertTrue(monitor != Blocks.AIR, "CC's Advanced Monitor block is not registered");
            level.setBlock(at.east(), monitor.defaultBlockState(), 3);
            WritableMount folder;
            try {
                WritableMount own = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + REAL_MONITOR, 1_000_000L);
                CCRealComputerGameTests.forgetWhole(own, "drawn.txt");
                folder = CCRealComputerGameTests.startComputerWith(helper, level, at, REAL_MONITOR, CCRealComputerGameTests.WRITE_WHOLE + NOTE + """
                        repeat sleep(0.05) until peripheral.find("monitor")
                        local name = peripheral.getName(peripheral.find("monitor"))
                        note(table.concat(display.list(), ",") == name)
                        local screen = display.get(name)
                        note(screen.getType())
                        local caps = screen.getCapabilities()
                        note(caps.dimensions, table.concat(caps.kinds, ","), table.concat(caps.frames, ","), table.concat(caps.units, ","), #caps.events, caps.public)
                        local size = screen.getSize()
                        note(size.width, size.height)
                        note(screen.setLayer("hello"))
                        note(screen.setLayer("hello", { public = true }))
                        note(screen.put("hello", "ground", { kind = "rect", w = 7, h = 5, colour = "blue" }))
                        note(screen.put("hello", "word", { kind = "text", x = 2, y = 2, text = "VR", colour = "yellow" }))
                        note(screen.put("hello", "ring", { kind = "circle" }))
                        os.queueEvent("monitor_touch", name, 3, 2)
                        os.queueEvent("monitor_touch", name, 7, 5)
                        local timer, clicks = os.startTimer(5), 0
                        while clicks < 2 do
                          local e = table.pack(os.pullEvent())
                          if e[1] == "timer" and e[2] == timer then note("no click") break end
                          if e[1] == "monitor_touch" then note(e[1], e[2] == name, e[3], e[4]) end
                          if e[1] == "display_click" then clicks = clicks + 1 note(e[1], e[2] == name, e[3], e[4], e[5], e[6], e[7], e.n) end
                        end
                        os.queueEvent("vr_done")
                        while true do
                          local e = os.pullEvent()
                          if e == "vr_done" then break end
                          if e == "display_click" then note("one more click") end
                        end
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
                        helper.assertTrue(said.equals(String.join("\n", "true", "computercraft:monitor", "2 text,rect,line,gauge cells cells,0..1 1 true",
                                        "7 5", "false private", "true", "true", "true", "false unsupported",
                                        "monitor_touch true 3 2", "monitor_touch true 7 5",
                                        "display_click true hello word nil 3 2 7", "display_click true hello ground nil 7 5 7")),
                                "the program's calls said:\n" + said);
                        List<String> rows = monitorRows(helper, level.getBlockEntity(at.east()));
                        helper.assertTrue(rows.equals(List.of(
                                        "       |0000000|bbbbbbb",
                                        " VR    |0440000|bbbbbbb",
                                        "       |0000000|bbbbbbb",
                                        "       |0000000|bbbbbbb",
                                        "       |0000000|bbbbbbb")),
                                "the monitor's terminal holds, as text|text colours|backgrounds:\n" + String.join("\n", rows));
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Each row of a real monitor's terminal as {@code text|text colours|backgrounds}, blit's letters, read by name from CC's own classes
     * ({@code MonitorBlockEntity.getCachedServerMonitor().getTerminal()}): CC gives a program no way to read a monitor back, and its API
     * jar does not hold these classes, so a change of their names fails here, saying so.
     */
    private static List<String> monitorRows(GameTestHelper helper, BlockEntity monitor) {
        try {
            Object server = monitor.getClass().getMethod("getCachedServerMonitor").invoke(monitor);
            helper.assertTrue(server != null, "the monitor has no server monitor");
            Object terminal = server.getClass().getMethod("getTerminal").invoke(server);
            helper.assertTrue(terminal != null, "the monitor has no terminal");
            int height = (int) terminal.getClass().getMethod("getHeight").invoke(terminal);
            List<String> rows = new java.util.ArrayList<>();
            for (int y = 0; y < height; y++) {
                rows.add(terminal.getClass().getMethod("getLine", int.class).invoke(terminal, y) + "|"
                        + terminal.getClass().getMethod("getTextColourLine", int.class).invoke(terminal, y) + "|"
                        + terminal.getClass().getMethod("getBackgroundColourLine", int.class).invoke(terminal, y));
            }
            return rows;
        } catch (ReflectiveOperationException e) {
            helper.fail("CC's monitor can no longer be read by name (its classes changed): " + e);
            return List.of();
        }
    }

    /** The scene's layers a projector keeps for {@link #REAL_MIRROR}, by name to their object ids; empty for none. */
    private static Map<String, java.util.Set<String>> projected(ServerLevel level, BlockPos projector) {
        Map<String, ArGroup> layers = level.getBlockEntity(projector) instanceof HoloProjectorBlockEntity holo
                ? holo.scene().layers().getOrDefault(REAL_MIRROR, Map.of()) : Map.of();
        Map<String, java.util.Set<String>> out = new TreeMap<>();
        layers.forEach((name, layer) -> out.put(name, new java.util.TreeSet<>(layer.shapes().keySet())));
        return out;
    }

    /** The world display's layers of {@link #REAL_MIRROR} for {@code player}, by name to their object ids; empty for none. */
    private static Map<String, java.util.Set<String>> worldLayers(ServerPlayer player) {
        ArScene scene = ProgramAr.scene(player.getUUID(), REAL_MIRROR);
        Map<String, java.util.Set<String>> out = new TreeMap<>();
        if (scene != null) {
            scene.groups().forEach((name, layer) -> out.put(name, new java.util.TreeSet<>(layer.shapes().keySet())));
        }
        return out;
    }

    /**
     * {@code display.mirror} on a real computer (display-mirror; the owner's answers {@code n1217m-mirror-*}): a public layer of the
     * projector on its top, mirrored on the projector below it and on the placer's world, is copied whole and follows each later
     * {@code put}; the mirror below takes no change of its own ({@code mirrored}); a private world layer is refused the public projector and
     * a 3D layer the 2D HUD, each a Lua error naming the display. A look at the mirrored object on the world reports the world, the display
     * looked at. {@code unmirror} takes the layer off the projector below and the next change misses it. A reboot forgets the mirrors: the
     * remade layer's change reaches the projector on top alone.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aRealComputerMirrorsALayerLiveOnTwoDisplaysAndForgetsItAtAReboot(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_283_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            DisplayRigs.Rig rig = DisplayRigs.mk2(helper, at);
            ServerLevel level = rig.level();
            ServerPlayer player = rig.player();
            BlockPos top = at.above();
            BlockPos bottom = at.below();
            for (BlockPos projector : List.of(top, bottom)) {
                level.setBlock(projector, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(projector, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            }
            Vec3 place = new Vec3(at.getX() + 0.5, at.getY() + 6, at.getZ() + 8.5);
            WritableMount folder;
            try {
                CCRealComputerGameTests.forgetWhole(ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + REAL_MIRROR, 1_000_000L),
                        "heard.txt", "drawn2.txt", "after.txt", "rebooted", "go2");
                folder = realComputer(helper, level, at, REAL_MIRROR, player, NOTE + """
                        local function err(ok, message) note(ok, (tostring(message):gsub("^[^:]*:%d+: ", ""))) end
                        local top, bottom, world = display.get("top"), display.get("bottom"), display.get("world")
                        if fs.exists("rebooted") then
                          note(top.setLayer("s", { public = true }))
                          note(top.put("s", "c", { kind = "box" }))
                          writeWhole("after.txt", table.concat(said, "\\n"))
                          return
                        end
                        local fine, wrong = pcall(function()
                        note(top.setLayer("s", { public = true, x = PX, y = PY, z = PZ }))
                        note(top.put("s", "a", { kind = "box", w = 2, h = 2, d = 2, interact = true }))
                        note(display.mirror("s", { "top", "bottom", "world" }))
                        note(top.put("s", "b", { kind = "box", z = -20 }))
                        note(bottom.put("s", "x", { kind = "box" }))
                        note(world.setLayer("mine", {}))
                        err(pcall(display.mirror, "mine", { "world", "top" }))
                        err(pcall(display.mirror, "s", { "top", "hud" }))
                        end)
                        if not fine then said[#said + 1] = "error: " .. tostring(wrong) end
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        local heard = {}
                        while not fs.exists("go") do
                          local timer = os.startTimer(0.05)
                          local e = table.pack(os.pullEvent())
                          if e[1] == "display_look" then
                            local out = {}
                            for i = 1, e.n do
                              out[i] = type(e[i]) == "number" and tostring(math.floor(e[i] * 10 + 0.5)) or tostring(e[i])
                            end
                            heard[#heard + 1] = table.concat(out, " ")
                            writeWhole("heard.txt", table.concat(heard, "\\n"))
                          end
                        end
                        said = {}
                        note(display.unmirror("s", { "bottom" }))
                        note(top.remove("s", "b"))
                        writeWhole("drawn2.txt", table.concat(said, "\\n"))
                        while not fs.exists("go2") do sleep(0.05) end
                        writeWhole("rebooted", "")
                        os.reboot()
                        """.replace("PX", Double.toString(place.x)).replace("PY", Double.toString(place.y)).replace("PZ", Double.toString(place.z)));
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            WritableMount written = folder;
            String name = player.getGameProfile().getName();
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn.txt"), "the program has not drawn yet");
                    })
                    .thenExecute(() -> {
                        List<String> said = read(helper, written, "drawn.txt").lines().toList();
                        List<String> expected = List.of("true", "true", "true", "true", "false mirrored", "true",
                                "false layer 'mine' is private and display 'top' is public", "false layer 's' is 3D and display 'hud' is 2D");
                        helper.assertTrue(said.equals(expected), "the program's calls said:\n" + String.join("\n", said));
                        Map<String, java.util.Set<String>> both = Map.of("s", java.util.Set.of("a", "b"));
                        helper.assertTrue(projected(level, top).equals(both), "the projector on top holds " + projected(level, top));
                        helper.assertTrue(projected(level, bottom).equals(both), "the projector below holds " + projected(level, bottom));
                        helper.assertTrue(worldLayers(player).equals(Map.of("s", java.util.Set.of("a", "b"), "mine", java.util.Set.of())),
                                "the world holds " + worldLayers(player));
                        rig.assertClientHolds(helper, REAL_MIRROR);
                        Vec3 eye = player.getEyePosition();
                        Vec3 to = place.subtract(eye);
                        player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
                        player.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
                        Vec3 look = player.getLookAngle();
                        double t = RayPick.hit(new ArShape.Box(place.x, place.y, place.z, 2, 2, 2), eye.x, eye.y, eye.z, look.x, look.y, look.z);
                        DisplayPoints.receive(player, DisplayPoints.Kind.LOOK, Displays.WORLD_ID, REAL_MIRROR, "s", "a", eye.add(look.scale(t)));
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "heard.txt"), "the program heard no look");
                    })
                    .thenExecute(() -> {
                        String heard = read(helper, written, "heard.txt");
                        helper.assertTrue(heard.equals("display_look world s a " + name + " 0 0 -10"), "the program heard " + heard);
                        write(helper, written, "go");
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "drawn2.txt"), "the program has not unmirrored yet");
                    })
                    .thenExecute(() -> {
                        String said = read(helper, written, "drawn2.txt");
                        helper.assertTrue(said.equals("true\ntrue"), "unmirror and the remove said " + said);
                        helper.assertTrue(projected(level, bottom).isEmpty(), "the projector below still holds " + projected(level, bottom));
                        helper.assertTrue(projected(level, top).equals(Map.of("s", java.util.Set.of("a"))), "the projector on top holds "
                                + projected(level, top));
                        helper.assertTrue(worldLayers(player).get("s").equals(java.util.Set.of("a")), "the world holds " + worldLayers(player));
                        write(helper, written, "go2");
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "after.txt"), "the program has not run again after its reboot");
                    })
                    .thenExecute(() -> {
                        String said = read(helper, written, "after.txt");
                        helper.assertTrue(said.equals("true\ntrue"), "after the reboot the calls said " + said);
                        helper.assertTrue(projected(level, top).equals(Map.of("s", java.util.Set.of("c"))), "the projector on top holds "
                                + projected(level, top));
                        helper.assertTrue(worldLayers(player).isEmpty(), "the world kept a mirror past the reboot: " + worldLayers(player));
                        helper.assertTrue(projected(level, bottom).isEmpty(), "the projector below holds " + projected(level, bottom));
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(bottom, Blocks.AIR.defaultBlockState(), 3);
                        rig.end();
                    })
                    .thenSucceed();
        });
    }

    /**
     * {@code display.mirror} asks each built-in display whether it still keeps the layer (mirror-forgets-gone-layer): a public layer with no
     * object yet on each of the projector below, the world, the HUD and the Video Screen on top mirrors and unmirrors. Then the Mk II leaves
     * the core and comes back, and the projector and the screen are broken and set again, the computer on all the while: each display let its
     * layer go, so mirroring any of the four is {@code no_such_layer} and shows nothing. Remade without {@code public = true}, the world's
     * and the HUD's are private again and refused the public displays.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_display")
    public static void aLayerItsDisplayLetGoIsNoLayerToMirror(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_749_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            DisplayRigs.Rig rig = DisplayRigs.mk2(helper, at);
            ServerLevel level = rig.level();
            ServerPlayer player = rig.player();
            BlockPos screen = at.above();
            BlockPos projector = at.below();
            Runnable away = () -> {
                level.setBlock(screen, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(projector, Blocks.AIR.defaultBlockState(), 3);
            };
            Runnable place = () -> {
                level.setBlock(screen, ModBlocks.VIDEO_SCREEN.get().defaultBlockState(), 3);
                level.setBlock(projector, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState(), 3);
            };
            away.run();
            place.run();
            WritableMount folder;
            try {
                CCRealComputerGameTests.forgetWhole(ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + REAL_LET_GO, 1_000_000L),
                        "after.txt");
                folder = realComputer(helper, level, at, REAL_LET_GO, player, NOTE + """
                        local function err(ok, message) note(ok, (tostring(message):gsub("^[^:]*:%d+: ", ""))) end
                        local function ready()
                          for _, name in ipairs({ "top", "bottom", "world", "hud" }) do
                            while not display.get(name) do sleep(0.05) end
                          end
                        end
                        local mirrors = { p = { "bottom", "world" }, w = { "world", "bottom" }, h = { "hud", "top" }, v = { "top", "hud" } }
                        local order = { "p", "w", "h", "v" }
                        local fine, wrong = pcall(function()
                          ready()
                          for _, layer in ipairs(order) do
                            note(layer, display.get(mirrors[layer][1]).setLayer(layer, { public = true }))
                            note(layer, display.mirror(layer, mirrors[layer]))
                            note(layer, display.unmirror(layer))
                          end
                        end)
                        if not fine then said[#said + 1] = "error: " .. tostring(wrong) end
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        while not fs.exists("go") do sleep(0.05) end
                        said = {}
                        fine, wrong = pcall(function()
                          ready()
                          for _, layer in ipairs(order) do note(layer, display.mirror(layer, mirrors[layer])) end
                          for _, layer in ipairs({ "w", "h" }) do
                            note(layer, display.get(mirrors[layer][1]).setLayer(layer, {}))
                            err(pcall(display.mirror, layer, mirrors[layer]))
                          end
                        end)
                        if not fine then said[#said + 1] = "error: " .. tostring(wrong) end
                        writeWhole("after.txt", table.concat(said, "\\n"))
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
                        helper.assertTrue(said.equals(List.of("p true", "p true", "p true", "w true", "w true", "w true", "h true", "h true", "h true",
                                "v true", "v true", "v true")), "while each display kept its layer the calls said:\n" + String.join("\n", said));
                        HudLinks.remove(player);
                        away.run();
                    })
                    .thenWaitUntil(() -> helper.assertTrue(ProgramAr.scene(player.getUUID(), REAL_LET_GO) == null
                            && ProgramHud.scene(player.getUUID(), REAL_LET_GO) == null, "the Mk II came out and the world or the HUD kept its layers"))
                    .thenExecute(() -> {
                        helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.OK, "the core took no Mk II back");
                        place.run();
                        write(helper, written, "go");
                    })
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        helper.assertTrue(exists(helper, written, "after.txt"), "the program has not asked again yet");
                    })
                    .thenExecute(() -> {
                        List<String> said = read(helper, written, "after.txt").lines().toList();
                        helper.assertTrue(said.equals(List.of("p false no_such_layer", "w false no_such_layer", "h false no_such_layer",
                                        "v false no_such_layer", "w true", "false layer 'w' is private and display 'bottom' is public", "h true",
                                        "false layer 'h' is private and display 'top' is public")),
                                "once each display let its layer go the calls said:\n" + String.join("\n", said));
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        away.run();
                        rig.end();
                    })
                    .thenSucceed();
        });
    }

    private static void write(GameTestHelper helper, WritableMount folder, String file) {
        try {
            CCRealComputerGameTests.write(folder, file, "");
        } catch (IOException e) {
            helper.fail("writing the computer's folder: " + e);
        }
    }
}
