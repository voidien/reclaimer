package com.voidreclaimer.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.body.Socket;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The built-in size classes, chassis layouts and socket types, exactly as datagen writes them. Datapacks can change
 * or add layouts; code only refers to these ids for the starter body and the basic ones.
 */
public final class BuiltinBodies {
    // ---- size classes -------------------------------------------------------------------------------------

    public static final ResourceKey<SizeClass> DRONE_SIZE = sizeKey("drone");
    /** A diving suit between the Drone and the Mech, about 1.2 blocks tall (the owner, 2026-12-22; `docs/design/body.md`, "The Diver"). */
    public static final ResourceKey<SizeClass> DIVER_SIZE = sizeKey("diver");
    public static final ResourceKey<SizeClass> MECH_SIZE = sizeKey("mech");
    /** The Mech's shape at scale 5, about 9 blocks tall; the owner's answers of 2026-11-11 and the Colossus Calls of 2026-11-19 (`docs/design/body.md`, "Colossus"). */
    public static final ResourceKey<SizeClass> COLOSSUS_SIZE = sizeKey("colossus");

    /** The Colossus, a hauler on legs, holds twice what a Mech does with the same pods (the Calls, row n1119m-colossus-storage). */
    private static final double COLOSSUS_STORAGE = 2.0;
    /** What a Diver's two storage mounts hold, times a pod's dust: more than a Drone's one, less than a Mech's two. */
    private static final double DIVER_STORAGE = 0.75;
    /**
     * The Colossus steps up a block and a quarter and walks half again as fast as a player (the Calls, row n1119m-colossus-walking, as
     * recommended): at scale 5 a player's 0.6 step would stop it at every slab, and a player's pace would be a crawl for its size.
     */
    private static final double COLOSSUS_STEP = 1.25;
    private static final double COLOSSUS_PACE = 1.5;
    /** A Diver walks and runs at 0.7 of a player's speed, a slow and heavy waddle (the owner, 2026-12-22, row n1222y-q-diver-walk-speed). Its rig's gaits are made for it. */
    private static final double DIVER_PACE = 0.7;
    /**
     * A Drone's Tractor Beam drags vessels up to 50 mass, a Diver's up to 100, a Mech's up to 200; the bigger classes set none and take the
     * Mech's (the owner's answers, row n1207c-more-min-size, asked in chat, and 2026-12-22 for the Diver).
     */
    public static final double DRONE_TRACTOR_MOST_MASS = 50.0;
    public static final double DIVER_TRACTOR_MOST_MASS = 100.0;
    public static final double MECH_TRACTOR_MOST_MASS = 200.0;

    public static final Map<ResourceKey<SizeClass>, SizeClass> SIZE_CLASSES = Map.of(
            DRONE_SIZE, new SizeClass(0.4, 0).tractorPulling(DRONE_TRACTOR_MOST_MASS),
            // 0.41 by 1.22: it goes through a doorway two blocks high and through no gap of one, as crouching (1.5 x scale) leaves it 1.02 tall. At
            // two thirds it would crouch to 1.000 and fit the crawlspaces that are the Drone's alone.
            DIVER_SIZE, new SizeClass(0.68, 1, 1.2, DIVER_STORAGE).pacing(DIVER_PACE).tractorPulling(DIVER_TRACTOR_MOST_MASS).turningWithWeight(false),
            // As tall as a player (the owner, 2026-12-22): a box 0.6 by 1.8, so it walks through a doorway two blocks high.
            MECH_SIZE, new SizeClass(1.0, 2, 1.4).tractorPulling(MECH_TRACTOR_MOST_MASS).turningWithWeight(false),
            // It walks as the Mech, so it never parks aboard. Too big for the portal: it stays in orbit (the owner, 2026-12-06).
            COLOSSUS_SIZE, new SizeClass(5.0, 3, 2.0, COLOSSUS_STORAGE).walking(COLOSSUS_STEP, COLOSSUS_PACE).inOrbit().turningWithWeight(true));

    // ---- socket types (what sections are) -----------------------------------------------------------------

    public static final ResourceLocation DRONE_HULL = id("drone_hull");
    public static final ResourceLocation SENSOR_DOME = id("sensor_dome");
    public static final ResourceLocation ROTOR_ARM = id("rotor_arm");
    public static final ResourceLocation TOOL_CLAW = id("tool_claw");

    /** The Diver's pieces (tier 1) are its own: no Mech limb fits it and none of its goes on a Mech. An arm, a leg and a tank each fit either side. */
    public static final ResourceLocation DIVER_SUIT = id("diver_suit");
    public static final ResourceLocation DIVER_HELMET = id("diver_helmet");
    public static final ResourceLocation DIVER_ARM = id("diver_arm");
    public static final ResourceLocation DIVER_LEG = id("diver_leg");
    public static final ResourceLocation DIVER_TANK = id("diver_tank");
    /** What goes on the hatch on a Diver's back, one at a time (the owner, 2026-12-21; `docs/design/body.md`, "The packs"). Any chassis may have such a socket. */
    public static final ResourceLocation PACK = id("pack");

    public static final ResourceLocation MECH_TORSO = id("mech_torso");
    public static final ResourceLocation PELVIS = id("pelvis");
    public static final ResourceLocation HEAD = id("head");
    public static final ResourceLocation UPPER_ARM = id("upper_arm");
    public static final ResourceLocation FOREARM = id("forearm");
    public static final ResourceLocation HAND = id("hand");
    public static final ResourceLocation THIGH = id("thigh");
    public static final ResourceLocation SHIN = id("shin");
    public static final ResourceLocation FOOT = id("foot");

    /** The Colossus's five heavy pieces (tier 3); every other socket takes the Mech's piece ({@link #PELVIS}, {@link #HEAD} and the rest, as well as these). */
    public static final ResourceLocation COLOSSUS_TORSO = id("colossus_torso");
    public static final ResourceLocation COLOSSUS_PELVIS = id("colossus_pelvis");
    public static final ResourceLocation COLOSSUS_HEAD = id("colossus_head");
    public static final ResourceLocation COLOSSUS_HAND = id("colossus_hand");
    public static final ResourceLocation COLOSSUS_BACK_FRAME = id("colossus_back_frame");

    // ---- chassis ------------------------------------------------------------------------------------------

    public static final ResourceKey<Chassis> DRONE = chassisKey("drone");
    public static final ResourceKey<Chassis> DIVER = chassisKey("diver");
    public static final ResourceKey<Chassis> MECH = chassisKey("mech");
    /** The Mech's 16 sockets at scale 5, each taking a heavy piece or the Mech's own (the Colossus Calls, row n1119m-colossus-sockets). */
    public static final ResourceKey<Chassis> COLOSSUS = chassisKey("colossus");

    public static final Map<ResourceKey<Chassis>, Chassis> CHASSIS = chassis();

    private BuiltinBodies() {}

    private static Map<ResourceKey<Chassis>, Chassis> chassis() {
        Map<ResourceKey<Chassis>, Chassis> map = new LinkedHashMap<>();
        map.put(DRONE, new Chassis(DRONE_SIZE, "hull", List.of(
                root("hull", DRONE_HULL, "core"),
                socket("sensor_dome", "hull", 0, 4, 0, "sensors", SENSOR_DOME),
                socket("rotor_front_left", "hull", -4, 1, -4, "propulsion", ROTOR_ARM),
                socket("rotor_front_right", "hull", 4, 1, -4, "propulsion", ROTOR_ARM),
                socket("rotor_back_left", "hull", -4, 1, 4, "propulsion", ROTOR_ARM),
                socket("rotor_back_right", "hull", 4, 1, 4, "propulsion", ROTOR_ARM),
                socket("tool_claw", "hull", 0, -3, -2, "tools", TOOL_CLAW))).withoutTrim());

        // Joints as its model has them, in model pixels from the hips.
        List<Socket> diver = new ArrayList<>();
        diver.add(root("suit", DIVER_SUIT, "core"));
        diver.add(socket("helmet", "suit", 0, 7, 0, "head", DIVER_HELMET));
        for (String side : List.of("left", "right")) {
            int x = side.equals("left") ? 1 : -1;
            diver.add(socket(side + "_arm", "suit", x * 5.5, 4, 0, "arms", DIVER_ARM));
            diver.add(socket(side + "_leg", "suit", x * 2.5, -1, 0, "legs", DIVER_LEG));
            diver.add(socket(side + "_tank", "suit", x * 5, 5.5, 4.5, "back", DIVER_TANK));
        }
        // On the hatch's face, between the tanks. A Diver is whole with nothing on it.
        diver.add(socket("pack", "suit", 0, 3.9, 5.1, "back", PACK).asExtra());
        map.put(DIVER, new Chassis(DIVER_SIZE, "suit", List.copyOf(diver)).withWalks(true));

        List<Socket> mech = new ArrayList<>();
        mech.add(root("torso", MECH_TORSO, "core"));
        mech.add(socket("head", "torso", 0, 12, 0, "head", HEAD));
        mech.add(socket("pelvis", "torso", 0, 0, 0, "core", PELVIS));
        // The back takes a Drone rotor arm as a jetpack.
        mech.add(socket("back", "torso", 0, 8, 3, "back", ROTOR_ARM));
        for (String side : List.of("left", "right")) {
            int x = side.equals("left") ? 5 : -5;
            mech.add(socket(side + "_upper_arm", "torso", x, 10, 0, "arms", UPPER_ARM));
            mech.add(socket(side + "_forearm", side + "_upper_arm", 0, -5, 0, "arms", FOREARM));
            mech.add(socket(side + "_hand", side + "_forearm", 0, -5, 0, "arms", HAND));
        }
        for (String side : List.of("left", "right")) {
            int x = side.equals("left") ? 2 : -2;
            mech.add(socket(side + "_thigh", "pelvis", x, 0, 0, "legs", THIGH));
            mech.add(socket(side + "_shin", side + "_thigh", 0, -6, 0, "legs", SHIN));
            mech.add(socket(side + "_foot", side + "_shin", 0, -6, 0, "legs", FOOT));
        }
        map.put(MECH, new Chassis(MECH_SIZE, "torso", List.copyOf(mech)).withWalks(true).withDocks(List.of(DRONE)));

        // The Mech's tree, the same ids and joints, so a Mech that takes a Colossus torso keeps every limb: a socket takes its heavy piece or the Mech's.
        // A Mech rides in it as its core, as a Drone does in the Mech, and gets out when the Colossus is lost (colossus-takes-mech).
        List<Socket> colossus = new ArrayList<>();
        for (Socket socket : mech) {
            List<ResourceLocation> accepts = new ArrayList<>(socket.accepts());
            switch (socket.id()) {
                case "torso" -> accepts.set(0, COLOSSUS_TORSO);
                case "head" -> accepts.add(COLOSSUS_HEAD);
                case "pelvis" -> accepts.add(COLOSSUS_PELVIS);
                case "back" -> accepts.add(COLOSSUS_BACK_FRAME);
                case "left_hand", "right_hand" -> accepts.add(COLOSSUS_HAND);
                default -> {}
            }
            colossus.add(colossusArm(new Socket(socket.id(), List.copyOf(accepts), socket.required(), socket.parent(), socket.pivot(), socket.area())));
        }
        map.put(COLOSSUS, new Chassis(COLOSSUS_SIZE, "torso", List.copyOf(colossus)).withWalks(true).withoutTrim().withDocks(List.of(MECH)));

        return Map.copyOf(map);
    }

    /**
     * A Colossus arm section with its box, in model pixels (a sixteenth of a block at scale 1), x right and z forward. Measured off the model it
     * had first; the Excavator it is now is shaped to these boxes ({@code ColossusRigTest}). The arms stand out of the vanilla box, which a
     * walker keeps, so they stop it in flight and ram (the Calls, rows n1119m-colossus-arms and -ram, Colossus PR 3b). Its other sections
     * have none: the vanilla box is theirs.
     */
    private static Socket colossusArm(Socket socket) {
        int side = socket.id().startsWith("left_") ? -1 : 1;
        return switch (socket.id().replaceFirst("^(left|right)_", "")) {
            case "upper_arm" -> socket.withBoxes(pixelBox(side * 5.37, 17.75, 0.0, 3.30, 7.38, 4.68));
            case "forearm" -> socket.withBoxes(pixelBox(side * 6.27, 12.17, 0.55, 2.42, 5.35, 3.05));
            case "hand" -> socket.withBoxes(pixelBox(side * 6.58, 8.88, 1.60, 2.34, 1.56, 2.34));
            default -> socket;
        };
    }

    /** A box in model pixels at scale 1: its middle right, up and forward of the feet, and its width, height and length. */
    private static HitBox pixelBox(double right, double up, double forward, double width, double height, double length) {
        return box(16.0, right, up, forward, width, height, length);
    }

    private static HitBox box(double scale, double right, double up, double forward, double width, double height, double length) {
        return new HitBox(new Vec3(right / scale, up / scale, forward / scale), new Vec3(width / scale, height / scale, length / scale));
    }

    private static Socket root(String id, ResourceLocation type, String area) {
        return new Socket(id, List.of(type), true, Optional.empty(), Vec3.ZERO, area);
    }

    private static Socket socket(String id, String parent, double x, double y, double z, String area, ResourceLocation... types) {
        return new Socket(id, List.of(types), false, Optional.of(parent), new Vec3(x, y, z), area);
    }

    private static ResourceLocation id(String name) {
        return VoidReclaimer.id(name);
    }

    private static ResourceKey<SizeClass> sizeKey(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.SIZE_CLASS, id(name));
    }

    private static ResourceKey<Chassis> chassisKey(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.CHASSIS, id(name));
    }
}
