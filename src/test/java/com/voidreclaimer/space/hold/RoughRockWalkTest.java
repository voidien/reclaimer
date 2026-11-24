package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A held Mech walked over seeded rough rock whose up leans off the block faces, as on a round asteroid (the reviewer's harness from
 * held-jam-stands, 2026-11-24, n1124e-rough-rock-walk-test). Before that fix half of these walks ended with the body stopped off the
 * ground for good, "in the air" where nothing it pressed moved it. The walk also counts the ticks where the client's move and the
 * server's 0.01 probe disagree about standing ({@code clientOnly}, {@code serverOnly}); those are not asserted yet: the jam rule does
 * not change the client-only count (178 in 4,000 ticks with it and without), which is older.
 */
class RoughRockWalkTest {
    private static final double WIDTH = 0.72;
    private static final double HEIGHT = 2.16;
    /** The replay's up: 39 degrees off the face that held the Mech. */
    private static final Vec3 UP = new Vec3(-0.537, 0.775, 0.332).normalize();
    private static final int SEEDS = 10;
    private static final int TICKS = 400;
    /** Ticks off the ground without moving after which a walk counts as stuck: two seconds. */
    private static final int STUCK = 40;

    /** What ten walks came to. */
    private record Walks(int stuck, int clientOnly, int serverOnly, int grounded, int ticks) {}

    private static long key(int x, int y, int z) {
        return ((long) (x + 1000) << 40) | ((long) (y + 1000) << 20) | (z + 1000);
    }

    private static List<AABB> parts(Set<Long> cells, AABB reach) {
        List<AABB> out = new ArrayList<>();
        for (int x = (int) Math.floor(reach.minX); x <= (int) Math.floor(reach.maxX); x++) {
            for (int y = (int) Math.floor(reach.minY); y <= (int) Math.floor(reach.maxY); y++) {
                for (int z = (int) Math.floor(reach.minZ); z <= (int) Math.floor(reach.maxZ); z++) {
                    if (cells.contains(key(x, y, z))) {
                        out.add(new AABB(x, y, z, x + 1, y + 1, z + 1));
                    }
                }
            }
        }
        return out;
    }

    private static Vec3 random(Random random) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
    }

    /** Walks a turning course over {@link #SEEDS} rocks of hills {@code height} high under a pull of {@code pull} a tick. */
    private static Walks walk(double pull, double height) {
        int stuckRuns = 0;
        int clientOnly = 0;
        int serverOnly = 0;
        int groundTicks = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            Random random = new Random(seed * 7919L + 17);
            Vec3 k1 = random(random).normalize().scale(0.5 + random.nextDouble() * 0.6);
            Vec3 k2 = random(random).normalize().scale(0.4 + random.nextDouble() * 0.6);
            Vec3 k3 = random(random).normalize().scale(0.9 + random.nextDouble() * 0.8);
            Set<Long> cells = new HashSet<>();
            for (int x = -16; x <= 16; x++) {
                for (int y = -16; y <= 16; y++) {
                    for (int z = -16; z <= 16; z++) {
                        Vec3 centre = new Vec3(x + 0.5, y + 0.5, z + 0.5);
                        double along = centre.dot(UP);
                        Vec3 flat = centre.subtract(UP.scale(along));
                        double hill = height * (Math.sin(flat.dot(k1)) + Math.sin(flat.dot(k2)) + Math.sin(flat.dot(k3) + 1.3)) / 3.0;
                        if (along < hill && along > -6) {
                            cells.add(key(x, y, z));
                        }
                    }
                }
            }
            Vec3 across = UP.cross(new Vec3(0.3, 0.1, 0.9)).normalize();
            Vec3[] feet = {across.scale(random.nextDouble() * 4 - 2).add(UP.cross(across).scale(random.nextDouble() * 4 - 2)).add(UP.scale(3.0))};
            Vec3 speed = Vec3.ZERO;
            boolean grounded = false;
            Vec3 ground = null;
            int still = 0;
            boolean stuck = false;
            double turn = random.nextDouble() * 6.28;
            double turnRate = (random.nextDouble() - 0.5) * 0.05;
            for (int tick = 0; tick < TICKS; tick++) {
                Vec3 offCentre = feet[0].subtract(UP.scale(feet[0].dot(UP)));
                if (offCentre.length() > 11) {
                    // Walked off the patch: turn back toward the middle.
                    turn += Math.PI;
                    feet[0] = feet[0].subtract(offCentre.scale(0.02));
                }
                Vec3 moveUp = grounded && ground != null ? ground : UP;
                turn += turnRate;
                Vec3 way = across.scale(Math.cos(turn)).add(UP.cross(across).scale(Math.sin(turn)));
                Vec3 wish = way.subtract(moveUp.scale(way.dot(moveUp)));
                wish = wish.lengthSqr() > 1.0E-9 ? wish.normalize() : Vec3.ZERO;
                Vec3 from = feet[0];
                Vec3 stood = grounded ? (ground != null ? ground : UP) : null;
                TurnedSweep.Swept[] swept = new TurnedSweep.Swept[1];
                speed = HeldWalk.step(speed, wish, moveUp, grounded, 0.6, 0.1, 0.02, pull, wanted -> {
                    AABB box = TurnedSweep.bodyBox(UP, from, WIDTH, HEIGHT).bounds();
                    swept[0] = TurnedSweep.sweep(UP, from, WIDTH, HEIGHT, parts(cells, TurnedSweep.reach(box, wanted, 0.6)), List.of(), wanted,
                            0.6, stood, false);
                    return swept[0].speed();
                });
                feet[0] = feet[0].add(swept[0].move());
                grounded = swept[0].grounded();
                ground = swept[0].ground();
                // The server's own question of the same place: a probe of 0.01 down (Holds.stands).
                AABB around = TurnedSweep.bodyBox(UP, feet[0], WIDTH, HEIGHT).bounds().inflate(0.11);
                boolean server = TurnedSweep.stands(UP, feet[0], WIDTH, HEIGHT, parts(cells, around), 0.01);
                if (grounded && !server) {
                    clientOnly++;
                }
                if (!grounded && server) {
                    serverOnly++;
                }
                if (grounded) {
                    groundTicks++;
                }
                if (!grounded && swept[0].move().length() < 1.0E-4) {
                    if (++still == STUCK && !stuck) {
                        stuckRuns++;
                        stuck = true;
                    }
                } else {
                    still = 0;
                }
            }
        }
        return new Walks(stuckRuns, clientOnly, serverOnly, groundTicks, SEEDS * TICKS);
    }

    /**
     * A ratchet, not yet the goal of none: with the jam rule 2 of 10 walks at 0.08 and 1 of 10 at 0.016 still end stopped off the
     * ground (6 and 3 without it, measured 2026-11-24). The ones left are in docs/known-issues.md, "Held bodies"; a fix that lowers a
     * count lowers its number here.
     */
    @Test
    void fewWalksEndStuckInTheAir() {
        Walks strong = walk(0.08, 3.0);
        Walks weak = walk(0.016, 3.0);
        assertTrue(strong.stuck() <= 2, "walks that stopped off the ground for two seconds, pull 0.08: " + strong);
        assertTrue(weak.stuck() <= 1, "walks that stopped off the ground for two seconds, pull 0.016: " + weak);
        assertTrue(strong.grounded() > strong.ticks() / 2, "on a strong pull the body walks the rock most of the time: " + strong);
        assertTrue(weak.grounded() > weak.ticks() / 3, "on a rock's own pull it stands a good third of the time: " + weak);
    }
}
