package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.OrbitPlot;
import net.minecraft.core.Direction;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Orbital Computer's readout rows ({@link OrbitalComputerLines}): which row says what, from an orbit's readout. */
public class OrbitalComputerLinesTest {
    private static final OrbitPlot.Burn NONE = new OrbitPlot.Burn(0, 0, Vec3.ZERO, 0);

    private static OrbitPlot.Readout readout(double closest, boolean returns, boolean dips, OrbitPlot.Burn burn) {
        return new OrbitPlot.Readout(4.25, 5.0, closest, 300, 125, returns, 40, dips, burn);
    }

    private static TranslatableContents contents(Component form) {
        return (TranslatableContents) form.getContents();
    }

    private static String key(List<Component> forms) {
        return contents(forms.get(0)).getKey();
    }

    @Test
    void theSpeedRowSetsTheSpeedBesideTheCirclesInTenths() {
        List<Component> speed = OrbitalComputerLines.rows(readout(80, true, false, NONE), true).get(0);
        assertEquals("hud.void_reclaimer.orbital.speed", key(speed));
        assertEquals(List.of("4.3", "5.0"), List.of(contents(speed.get(0)).getArgs()));
        assertEquals(3, speed.size(), "the full form, the middle one and the short one");
    }

    @Test
    void aBodysTopSpeedHereIsTheRowUnderTheSpeedsAndAVesselHasNone() {
        List<List<Component>> rows = OrbitalComputerLines.rows(readout(80, true, false, NONE), true, false, true, 24.04);
        assertEquals(4, rows.size());
        List<Component> top = rows.get(1);
        assertEquals("hud.void_reclaimer.orbital.top", key(top));
        assertEquals(List.of("24.0"), List.of(contents(top.get(0)).getArgs()));
        assertEquals(3, top.size(), "the full form, the middle one and the short one");
        assertEquals("hud.void_reclaimer.orbital.passes_rock", key(rows.get(2)), "the passes follow it");
        assertEquals(3, OrbitalComputerLines.rows(readout(80, true, false, NONE), false, false, false, Double.NaN).size(), "a vessel's: no top");
        assertEquals(3, OrbitalComputerLines.rows(readout(80, true, false, NONE), true).size(), "the older form: no top");
    }

    @Test
    void aReturningPathGivesBothPassesAndTheLapAnOpenOneOnlyItsClosest() {
        List<Component> passes = OrbitalComputerLines.rows(readout(80, true, false, NONE), true).get(1);
        assertEquals("hud.void_reclaimer.orbital.passes", key(passes));
        Object[] args = contents(passes.get(0)).getArgs();
        assertEquals("80", args[0]);
        assertEquals("300", args[1]);
        assertEquals("hud.void_reclaimer.orbital.seconds", contents((Component) args[2]).getKey());
        assertEquals(125L, contents((Component) args[2]).getArgs()[0]);
        List<Component> away = OrbitalComputerLines.rows(readout(80, false, false, NONE), true).get(1);
        assertEquals("hud.void_reclaimer.orbital.passes_away", key(away));
        assertEquals(1, contents(away.get(0)).getArgs().length);
    }

    @Test
    void aPathThatMeetsTheEdgeFallsInUnlessItLeavesTheReachOnTheWayOut() {
        OrbitPlot.Readout meets = readout(-5, false, false, NONE);
        assertTrue(OrbitalComputerLines.fallsIn(meets, false, 500), "heading in, or at rest");
        assertTrue(OrbitalComputerLines.fallsIn(meets, true, 500), "heading out, its farthest pass in the reach");
        assertFalse(OrbitalComputerLines.fallsIn(meets, true, 200), "heading out past the reach first");
        assertFalse(OrbitalComputerLines.fallsIn(readout(80, false, false, NONE), false, 500), "never meets the edge: it leaves");
        assertFalse(OrbitalComputerLines.fallsIn(readout(-5, true, false, NONE), false, 500), "comes round");
        List<Component> falls = OrbitalComputerLines.rows(meets, true, true).get(1);
        assertEquals("hud.void_reclaimer.orbital.falls", key(falls));
        assertEquals(List.of("0", "300"), List.of(contents(falls.get(0)).getArgs()));
    }

    @Test
    void aBurnsTimeIsRoundedUpSoItIsEnough() {
        assertEquals(3L, contents(OrbitalComputerLines.burnTime(2.1)).getArgs()[0]);
        assertEquals(1L, contents(OrbitalComputerLines.burnTime(0.2)).getArgs()[0]);
        assertEquals(11L, contents(OrbitalComputerLines.burnTime(601)).getArgs()[0], "minutes, rounded up too");
    }

    @Test
    void aLapOfTenMinutesOrMoreIsSaidInMinutes() {
        assertEquals("hud.void_reclaimer.orbital.seconds", contents(OrbitalComputerLines.lap(599)).getKey());
        Component minutes = OrbitalComputerLines.lap(600);
        assertEquals("hud.void_reclaimer.orbital.minutes", contents(minutes).getKey());
        assertEquals(10L, contents(minutes).getArgs()[0]);
    }

    @Test
    void underFiveHundredthsOfABlockASecondToAddTheOrbitIsACircle() {
        OrbitPlot.Burn tiny = new OrbitPlot.Burn(0.03, 0, new Vec3(0.03, 0, 0), 0.1);
        assertEquals("hud.void_reclaimer.orbital.circle", key(OrbitalComputerLines.burn(tiny, true)));
        OrbitPlot.Burn some = new OrbitPlot.Burn(0.06, 0, new Vec3(0.06, 0, 0), 0.2);
        assertEquals("hud.void_reclaimer.orbital.burn_time", key(OrbitalComputerLines.burn(some, true)));
    }

    @Test
    void theBurnSaysItsTimeOnlyForABodyAndOnlyWhenThrustGivesOne() {
        OrbitPlot.Burn timed = new OrbitPlot.Burn(-2, 0.5, new Vec3(2, 0, 0.5), 3);
        assertEquals("hud.void_reclaimer.orbital.burn_time", key(OrbitalComputerLines.burn(timed, true)));
        assertEquals("hud.void_reclaimer.orbital.burn", key(OrbitalComputerLines.burn(timed, false)), "a ship's thrust is not modelled");
        OrbitPlot.Burn noThrust = new OrbitPlot.Burn(-2, 0.5, new Vec3(2, 0, 0.5), Double.POSITIVE_INFINITY);
        assertEquals("hud.void_reclaimer.orbital.burn", key(OrbitalComputerLines.burn(noThrust, true)));
    }

    @Test
    void theBurnsWayIsItsBiggerPart() {
        assertEquals("prograde", OrbitalComputerLines.way(new OrbitPlot.Burn(2, -1, Vec3.ZERO, 1)));
        assertEquals("retrograde", OrbitalComputerLines.way(new OrbitPlot.Burn(-2, 1, Vec3.ZERO, 1)));
        assertEquals("out", OrbitalComputerLines.way(new OrbitPlot.Burn(1, 2, Vec3.ZERO, 1)));
        assertEquals("in", OrbitalComputerLines.way(new OrbitPlot.Burn(-1, -2, Vec3.ZERO, 1)));
    }

    @Test
    void theWarningIsTheEdgeFirstThenNoReturnElseNone() {
        assertTrue(OrbitalComputerLines.warning(readout(80, true, false, NONE)).isEmpty());
        assertTrue(OrbitalComputerLines.warning(readout(80, true, true, NONE)).get(0).getString().startsWith("■ "), "red rows carry ■");
        assertEquals("hud.void_reclaimer.orbital.no_return", contents(OrbitalComputerLines.warning(readout(80, true, true, NONE)).get(0).getSiblings().get(0)).getKey());
        assertEquals("hud.void_reclaimer.orbital.meets_edge", contents(OrbitalComputerLines.warning(readout(-5, true, true, NONE)).get(0).getSiblings().get(0)).getKey());
    }

    @Test
    void aRiddenVesselIsReadAsTheShipWithNoBurnTimeAndNoPointOfNoReturnButTheEdge() {
        OrbitPlot.Hole hole = new OrbitPlot.Hole(new Vec3(100, 0, 0), 10_000, 20, 400);
        Vec3 at = new Vec3(160, 0, 0);
        Vec3 velocity = new Vec3(0, 0, 10);
        assertTrue(OrbitPlot.readout(hole, at, velocity, 1.0).dipsNoReturn(), "a body of this thrust would dip past its point of no return");
        ClientOrbit.Reading ship = ClientOrbit.ofVessel(new GravimeterPayload.Vessel(hole, at, velocity));
        assertTrue(ship.ship());
        assertFalse(ship.burnTime(), "a ship's thrust is not modelled: no burn time (n1211b-orbq-ship-burn)");
        assertFalse(ship.aroundRock());
        assertEquals(hole, ship.hole());
        assertEquals(at, ship.at());
        assertFalse(ship.readout().dipsNoReturn(), "its periapsis, about 26 b out, is past the 20 b edge");
        assertTrue(ship.readout().returns());
        assertEquals("hud.void_reclaimer.orbital.title_ship", key(OrbitalComputerLines.title(ship.ship())));
        assertEquals("hud.void_reclaimer.orbital.title", key(OrbitalComputerLines.title(false)));
    }

    @Test
    void aRiddenVesselRoundARockIsReadRoundTheRockWithNoBurnTime() {
        OrbitPlot.Rock rock = new OrbitPlot.Rock(new Vec3(100, 0, 0), 0.5, 20, 60);
        Vec3 at = new Vec3(140, 0, 0);
        Vec3 velocity = new Vec3(0, 0, 0.9 * OrbitPlot.rockCircleSpeed(0.5, 40));
        ClientOrbit.Reading ship = ClientOrbit.ofVessel(new GravimeterPayload.Vessel(rock, at, velocity));
        assertTrue(ship.ship());
        assertTrue(ship.aroundRock(), "its words say the rock");
        assertFalse(ship.burnTime());
        assertEquals(rock, ship.rock());
        assertEquals(OrbitPlot.readout(rock, at, velocity, Double.POSITIVE_INFINITY), ship.readout(), "the rock's readout at a boundless thrust");
        assertTrue(ship.readout().returns(), "a little under a circle's speed comes round");
        assertTrue(ship.readout().burn().change().length() > 0.1, "a burn to a circle is needed");
        assertEquals(0.0, ship.readout().burn().seconds(), "a boundless thrust burns it in no time");
        assertFalse(ship.path(64).points().isEmpty(), "a rock's run to draw");
    }

    @Test
    void theComputerShowsOnlyInAHolesReach() {
        assertTrue(ClientOrbit.shows(20, 400, 400));
        assertTrue(!ClientOrbit.shows(20, 400, 400.5), "past the reach");
        assertTrue(!ClientOrbit.shows(0, 0, 0), "no hole near");
    }

    @Test
    void roundARockThePassesAndTheWarningSayTheRock() {
        assertEquals("hud.void_reclaimer.orbital.passes_rock", key(OrbitalComputerLines.rows(readout(80, true, false, NONE), true, false, true).get(1)));
        assertEquals("hud.void_reclaimer.orbital.passes_away_rock", key(OrbitalComputerLines.rows(readout(80, false, false, NONE), true, false, true).get(1)));
        assertEquals("hud.void_reclaimer.orbital.meets_rock",
                contents(OrbitalComputerLines.warning(readout(-5, true, false, NONE), true).get(0).getSiblings().get(0)).getKey());
        assertEquals("hud.void_reclaimer.orbital.falls_rock", key(OrbitalComputerLines.rows(readout(-5, false, false, NONE), true, true, true).get(1)));
    }

    @Test
    void theRockIsTheNearestPointFieldItsSizeItsFieldOverTheReach() {
        GravityFields.Field far = point(new Vec3(100, 0, 0), 90);
        GravityFields.Field near = point(new Vec3(30, 0, 0), 60);
        GravityFields.Field plane = new GravityFields.Field(GravityMode.PLANE, Vec3.ZERO, new Vec3(0, 1, 0), 64, GravityField.pullOnly(1.0), null,
                Direction.UP, Vec3.ZERO, null);
        OrbitPlot.Rock rock = OrbitPlot.nearestRock(List.of(plane, far, near), Vec3.ZERO, 1.5);
        assertEquals(new Vec3(30, 0, 0), rock.centre());
        assertEquals(40.0 / AsteroidBody.OUTER, rock.radius(), 1e-9, "a field 1.5 times the farthest its rock reaches, less the bulges");
        assertEquals(60.0, rock.reach(), 1e-9);
        assertEquals(near.pull(Vec3.ZERO).length() * 400, rock.acceleration(), 1e-9, "blocks a second squared");
        assertTrue(OrbitPlot.nearestRock(List.of(plane), Vec3.ZERO, 1.5) == null);
    }

    private static GravityFields.Field point(Vec3 centre, double radius) {
        return new GravityFields.Field(GravityMode.POINT, centre, new Vec3(0, 1, 0), radius, GravityField.pullOnly(0.2), null, Direction.UP, centre, null);
    }

    /**
     * A path with no far point names only its closest pass, and a farthest pass under the surface reads 0, as the closest does
     * (orbit-passes-finite: a client showed "PASSES 0-InfinityM b, HITS" falling into a rock and "PASSES 0 TO -46 b OFF THE ROCK" against it).
     */
    @Test
    void aPathWithNoFarPointOrOneUnderTheSurfaceReadsNoInfinityAndNoMinus() {
        OrbitPlot.Readout unbound = new OrbitPlot.Readout(14.5, 10.9, -20, Double.POSITIVE_INFINITY, Double.NaN, false, 40, false, NONE);
        List<Component> falls = OrbitalComputerLines.rows(unbound, true, true, true).get(1);
        assertEquals("hud.void_reclaimer.orbital.falls_straight_rock", key(falls));
        assertEquals(List.of("0"), List.of(contents(falls.get(0)).getArgs()));
        assertEquals("hud.void_reclaimer.orbital.falls_straight", key(OrbitalComputerLines.rows(unbound, true, true, false).get(1)));
        OrbitPlot.Readout under = new OrbitPlot.Readout(0.3, 8.7, -60, -46, 30, false, 40, false, NONE);
        List<Component> hits = OrbitalComputerLines.rows(under, true, true, true).get(1);
        assertEquals("hud.void_reclaimer.orbital.falls_rock", key(hits));
        assertEquals(List.of("0", "0"), List.of(contents(hits.get(0)).getArgs()));
        OrbitPlot.Readout round = new OrbitPlot.Readout(0.3, 8.7, -60, -46, 30, true, 40, false, NONE);
        Object[] passes = contents(OrbitalComputerLines.rows(round, true, false, true).get(1).get(0)).getArgs();
        assertEquals("0", passes[1], "a lap's farthest pass under the surface");
    }
}
