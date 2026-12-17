package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.compat.cc.ComputerPlacers;
import com.voidreclaimer.compat.cc.Mk2SceneComputer;
import com.voidreclaimer.debug.Mk2Scene;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCRealComputerGameTests;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.ProgramHud;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.ar.ProgramAr;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class Mk2SceneGameTests {
    private Mk2SceneGameTests() {}

    /**
     * The mk2 scene, built twice for a player with no Link: the player's core carries a Mk II, there is one deck with the scene's computer
     * on it, counted as the player's, and its program draws what the note says: a box and a label in the vessel frame of that deck, a pin
     * and a label at each waypoint in the world's frame, the two waypoints (made by that computer, at their spots) and a panel with its
     * title line and the Pulse gauge.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "scene_mk2")
    public static void theMk2SceneFitsAMk2AndItsComputerDrawsTheSample(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos origin = TestScenes.origin(TestScenes.Scene.MK2);
        TestAreas.inEntityTickingArea(helper, space, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 3, origin.getZ() + 9.5);
            helper.assertTrue(!HudLinks.fitted(player), "the test player started with a Link");
            Mk2Scene.build(space, origin, player);
            Mk2Scene.Built built = Mk2Scene.build(space, origin, player);
            helper.assertTrue(HudLinks.drawsAr(player), "the scene fitted no Mk II");
            List<ServerSubLevel> ships = Mk2Scene.ships(space);
            helper.assertTrue(ships.size() == 1 && Mk2Scene.DECK_NAME.equals(ships.get(0).getName()), "the scene left " + ships.size() + " decks, not one");
            ServerSubLevel deck = ships.get(0);
            BlockPos computer = null;
            for (BlockPos block : Ships.blocksOf(space, deck)) {
                BlockEntity entity = space.getBlockEntity(block);
                if (entity != null && ComputerPlacers.placer(entity).isPresent()) {
                    computer = block.immutable();
                }
            }
            helper.assertTrue(computer != null, "no computer counted as anyone's aboard the deck: " + built.lines());
            helper.assertTrue(ComputerPlacers.placer(space.getBlockEntity(computer)).get().equals(player.getUUID()), "the deck's computer is not the player's");
            BlockPos at = computer;
            helper.startSequence()
                    .thenWaitUntil(() -> PlotTicks.assertTicks(helper, space, "the deck's computer", at))
                    .thenWaitUntil(() -> {
                        CCRealComputerGameTests.pace();
                        ProgramPanel panel = ProgramHud.panels(player.getUUID()).stream().filter(p -> p.computer() == Mk2SceneComputer.ID).findFirst().orElse(null);
                        helper.assertTrue(panel != null && !panel.lines().isEmpty() && !panel.gauges().isEmpty(), "the program has not drawn its panel yet: " + panel);
                    })
                    .thenExecute(() -> {
                        ArScene scene = ProgramAr.scene(player.getUUID(), Mk2SceneComputer.ID);
                        helper.assertTrue(scene != null, "the program drew nothing in the world");
                        ArGroup hull = scene.groups().get("deck");
                        helper.assertTrue(hull != null && hull.frame() == ArGroup.Frame.VESSEL && deck.getUniqueId().toString().equals(hull.vessel())
                                        && hull.shapes().get("hull") != null && hull.shapes().get("hull").form() instanceof ArShape.Box
                                        && hull.shapes().get("name") != null,
                                "the deck's layer is not a box and a label in the deck's frame: " + hull);
                        ArGroup spots = scene.groups().get("spots");
                        helper.assertTrue(spots != null && spots.frame() == ArGroup.Frame.WORLD && spots.shapes().size() == 4,
                                "the waypoints' layer is not two pins and two labels in the world's frame: " + spots);
                        for (var named : List.of(new Object[] {Mk2Scene.WEST_NAME, Mk2Scene.WEST_SPOT}, new Object[] {Mk2Scene.EAST_NAME, Mk2Scene.EAST_SPOT})) {
                            Waypoint mark = PlayerWaypoints.of(player).named((String) named[0]).orElse(null);
                            Vec3 spot = Vec3.atCenterOf(origin.offset((BlockPos) named[1]));
                            helper.assertTrue(mark != null && mark.source().equals(ProgramHud.source(Mk2SceneComputer.ID)) && mark.at().distanceTo(spot) < 0.01,
                                    "the waypoint " + named[0] + " is " + mark + ", not the computer's at " + spot);
                        }
                        ProgramPanel panel = ProgramHud.panels(player.getUUID()).stream().filter(p -> p.computer() == Mk2SceneComputer.ID).findFirst().orElseThrow();
                        helper.assertTrue(panel.title().equals(Mk2SceneComputer.LABEL)
                                        && panel.lines().stream().anyMatch(line -> line.index() == 1 && line.text().equals("Display API sample"))
                                        && panel.gauges().getFirst().label().equals("Pulse"),
                                "the panel is " + panel);
                        Mk2Scene.remove(space, origin);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }
}
