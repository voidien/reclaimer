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
 * or add layouts; code only refers to these ids for the starter body and save migration.
 */
public final class BuiltinBodies {
    // ---- size classes -------------------------------------------------------------------------------------

    public static final ResourceKey<SizeClass> DRONE_SIZE = sizeKey("drone");
    public static final ResourceKey<SizeClass> MECH_SIZE = sizeKey("mech");
    public static final ResourceKey<SizeClass> SHIP_SIZE = sizeKey("ship");
    public static final ResourceKey<SizeClass> SHUTTLE_SIZE = sizeKey("shuttle");
    public static final ResourceKey<SizeClass> TITAN_SIZE = sizeKey("titan");
    /** The Mech's shape at scale 5, about 9 blocks tall; the owner's answers of 2026-11-11 and the Colossus Calls of 2026-11-19 (`docs/design/body.md`, "Colossus"). */
    public static final ResourceKey<SizeClass> COLOSSUS_SIZE = sizeKey("colossus");

    /** The same pods hold four times as much on a Titan, so it holds the most by a large margin: 5,000 of each dust with Mk II pods. */
    private static final double TITAN_STORAGE = 4.0;
    /** The Colossus, a hauler on legs, holds twice what a Mech does with the same pods (the Calls, row n1119m-colossus-storage). */
    private static final double COLOSSUS_STORAGE = 2.0;
    /**
     * The Colossus steps up a block and a quarter and walks half again as fast as a player (the Calls, row n1119m-colossus-walking, as
     * recommended): at scale 5 a player's 0.6 step would stop it at every slab, and a player's pace would be a crawl for its size.
     */
    private static final double COLOSSUS_STEP = 1.25;
    private static final double COLOSSUS_PACE = 1.5;
    /**
     * A Drone's Tractor Beam drags vessels up to 50 mass, a Mech's up to 200; the bigger classes set none and take the Mech's (the owner's
     * answer, row n1207c-more-min-size, asked in chat).
     */
    public static final double DRONE_TRACTOR_MOST_MASS = 50.0;
    public static final double MECH_TRACTOR_MOST_MASS = 200.0;

    public static final Map<ResourceKey<SizeClass>, SizeClass> SIZE_CLASSES = Map.of(
            DRONE_SIZE, new SizeClass(0.4, 0).tractorPulling(DRONE_TRACTOR_MOST_MASS),
            // As tall as a player (the owner, 2026-12-22): a box 0.6 by 1.8, so it walks through a doorway two blocks high.
            MECH_SIZE, new SizeClass(1.0, 1, 1.4).tractorPulling(MECH_TRACTOR_MOST_MASS).turningWithWeight(false),
            SHIP_SIZE, new SizeClass(3.0, 2, 3.0).inOrbit().parking(),
            // The same rank as the Ship, so parts and unlocks treat it alike. The model is 8.5 blocks long at scale 1: about 17 at 2.
            SHUTTLE_SIZE, new SizeClass(2.0, 2, 4.0).parking(),
            // The Titan model is 7.7 blocks long at scale 1: at 8 it is about 61 blocks, and its flames reach 67.
            TITAN_SIZE, new SizeClass(8.0, 3, 2.0, TITAN_STORAGE).inOrbit().parking(),
            // Rank 2 beside the Ship and Shuttle, so it takes Frigate-grade parts; it walks as the Mech, so it never parks aboard. Too big for
            // the portal: it stays in orbit like the Ship and Titan (the owner, 2026-12-06).
            COLOSSUS_SIZE, new SizeClass(5.0, 2, 2.0, COLOSSUS_STORAGE).walking(COLOSSUS_STEP, COLOSSUS_PACE).inOrbit().turningWithWeight(true));

    // ---- socket types (what sections are) -----------------------------------------------------------------

    public static final ResourceLocation DRONE_HULL = id("drone_hull");
    public static final ResourceLocation SENSOR_DOME = id("sensor_dome");
    public static final ResourceLocation ROTOR_ARM = id("rotor_arm");
    public static final ResourceLocation TOOL_CLAW = id("tool_claw");

    public static final ResourceLocation MECH_TORSO = id("mech_torso");
    public static final ResourceLocation PELVIS = id("pelvis");
    public static final ResourceLocation HEAD = id("head");
    public static final ResourceLocation UPPER_ARM = id("upper_arm");
    public static final ResourceLocation FOREARM = id("forearm");
    public static final ResourceLocation HAND = id("hand");
    public static final ResourceLocation THIGH = id("thigh");
    public static final ResourceLocation SHIN = id("shin");
    public static final ResourceLocation FOOT = id("foot");

    public static final ResourceLocation SHIP_KEEL = id("ship_keel");
    public static final ResourceLocation BOW = id("bow");
    public static final ResourceLocation BRIDGE = id("bridge");
    public static final ResourceLocation HULL_SEGMENT = id("hull_segment");
    public static final ResourceLocation WING = id("wing");
    public static final ResourceLocation ENGINE_NACELLE = id("engine_nacelle");
    public static final ResourceLocation HARDPOINT = id("hardpoint");
    public static final ResourceLocation CARGO_BAY = id("cargo_bay");
    public static final ResourceLocation SENSOR_MAST = id("sensor_mast");
    public static final ResourceLocation RCS_CLUSTER = id("rcs_cluster");
    public static final ResourceLocation DORSAL_SPINE = id("dorsal_spine");
    public static final ResourceLocation VENTRAL_FIN = id("ventral_fin");

    /** The Colossus's five heavy pieces (tier 3); every other socket takes the Mech's piece ({@link #PELVIS}, {@link #HEAD} and the rest, as well as these). */
    public static final ResourceLocation COLOSSUS_TORSO = id("colossus_torso");
    public static final ResourceLocation COLOSSUS_PELVIS = id("colossus_pelvis");
    public static final ResourceLocation COLOSSUS_HEAD = id("colossus_head");
    public static final ResourceLocation COLOSSUS_HAND = id("colossus_hand");
    public static final ResourceLocation COLOSSUS_BACK_FRAME = id("colossus_back_frame");

    public static final ResourceLocation TITAN_SAUCER = id("titan_saucer");
    public static final ResourceLocation TITAN_NECK = id("titan_neck");
    public static final ResourceLocation TITAN_BRIDGE = id("titan_bridge");
    public static final ResourceLocation TITAN_SENSOR_ARRAY = id("titan_sensor_array");
    public static final ResourceLocation TITAN_DEFLECTOR = id("titan_deflector");
    public static final ResourceLocation TITAN_BAY_DOOR = id("titan_bay_door");
    public static final ResourceLocation TITAN_PYLON = id("titan_pylon");
    public static final ResourceLocation TITAN_NACELLE = id("titan_nacelle");

    public static final ResourceLocation SHUTTLE_HULL = id("shuttle_hull");
    public static final ResourceLocation SHUTTLE_NOSE = id("shuttle_nose");
    public static final ResourceLocation SHUTTLE_WINDSHIELD = id("shuttle_windshield");
    public static final ResourceLocation SHUTTLE_DOME = id("shuttle_dome");
    public static final ResourceLocation SHUTTLE_RIDGE = id("shuttle_ridge");
    public static final ResourceLocation SHUTTLE_AFT = id("shuttle_aft");
    public static final ResourceLocation SHUTTLE_STRUT = id("shuttle_strut");
    public static final ResourceLocation SHUTTLE_NACELLE = id("shuttle_nacelle");

    // ---- chassis ------------------------------------------------------------------------------------------

    public static final ResourceKey<Chassis> DRONE = chassisKey("drone");
    public static final ResourceKey<Chassis> MECH = chassisKey("mech");
    /** The Mech's 16 sockets at scale 5, each taking a heavy piece or the Mech's own (the Colossus Calls, row n1119m-colossus-sockets). */
    public static final ResourceKey<Chassis> COLOSSUS = chassisKey("colossus");
    public static final ResourceKey<Chassis> SHIP = chassisKey("ship");
    public static final ResourceKey<Chassis> TITAN = chassisKey("titan");
    /** A Titan's drive half on its own: the neck and all that hangs from it, flying apart from the saucer. */
    public static final ResourceKey<Chassis> TITAN_DRIVE = chassisKey("titan_drive");
    /** A smaller, faster layout with its own size class: a shuttle, about 17 blocks long at scale 2. */
    public static final ResourceKey<Chassis> SHUTTLE = chassisKey("shuttle");

    /** How far under the feet the Shuttle's model origin stands, in blocks: half its 3.6-block box, less its rig's {@code offset_y} of 18.5 px at scale 2. */
    private static final double SHUTTLE_ORIGIN_BELOW_FEET = 0.5125;

    public static final Map<ResourceKey<Chassis>, Chassis> CHASSIS = chassis();

    private BuiltinBodies() {}

    private static Chassis driveHalf(List<Socket> titan) {
        List<Socket> drive = new ArrayList<>();
        for (Socket socket : titan) {
            if (socket.id().equals("neck")) {
                drive.add(new Socket(socket.id(), socket.accepts(), true, java.util.Optional.empty(), socket.pivot(), socket.area(), socket.mirror(), socket.boxes()));
            } else if (socket.parent().filter(parent -> !parent.equals("saucer")).isPresent()) {
                drive.add(socket);
            }
        }
        return new Chassis(TITAN_SIZE, "neck", List.copyOf(drive), new Chassis.Cockpit(1.7f, 0.5f, 0f)).asHalfOf("titan").withoutTrim();
    }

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
        map.put(MECH, new Chassis(MECH_SIZE, "torso", List.copyOf(mech)).withWalks(true).withoutTrim().withDocks(List.of(DRONE)));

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

        List<Socket> ship = new ArrayList<>();
        ship.add(root("keel", SHIP_KEEL, "core").withBoxes(shipBox(0, 2.815, -2.44, 3, 1.35, 10.88)));
        ship.add(socket("bow", "keel", 0, 0, -24, "hull", BOW).withBoxes(shipBox(0, 2.915, 7.97, 3.56, 1.75, 9.94)));
        ship.add(socket("bridge", "keel", 0, 6, -12, "control", BRIDGE).withBoxes(shipBox(0, 5.42, 1.66, 1.68, 3.94, 2.68)));
        for (int i = 1; i <= 6; i++) {
            Socket hull = socket("hull_" + i, "keel", i % 2 == 0 ? -6 : 6, 0, -12 + 8 * ((i - 1) / 2), "hull", HULL_SEGMENT)
                    .withBoxes(shipBox(pilotSide(i) * 1.265, 2.69, 2.25 - 1.5 * ((i - 1) / 2), 1.41, 1.1, 1.5));
            // The hull segment, wing and hardpoint models are lopsided: the far side of each pair is drawn flipped.
            ship.add(i % 2 == 0 ? hull.mirrored() : hull);
        }
        ship.add(socket("wing_port", "keel", 14, 0, 4, "control", WING).withBoxes(shipBox(-5.365, 2.69, -2.865, 6.89, 0.54, 7.39)));
        ship.add(socket("wing_starboard", "keel", -14, 0, 4, "control", WING).withBoxes(shipBox(5.365, 2.69, -2.865, 6.89, 0.54, 7.39)).mirrored());
        for (int i = 1; i <= 4; i++) {
            ship.add(socket("nacelle_" + i, "keel", i <= 2 ? 8 : -8, i % 2 == 0 ? -3 : 3, 20, "propulsion", ENGINE_NACELLE)
                    .withBoxes(shipBox(i <= 2 ? -1.5 : 1.5, i % 2 == 0 ? 2.135 : 3.265, -5.065, 1.34, 1.05, 6.75)));
        }
        for (int i = 1; i <= 6; i++) {
            // Hardpoints also take a Mech hand.
            Socket hardpoint = socket("hardpoint_" + i, "hull_" + i, i % 2 == 0 ? -3 : 3, -2, 0, "weapons", HARDPOINT, HAND)
                    .withBoxes(shipBox(pilotSide(i) * 2.3, 2.325, 2.25 - 1.5 * ((i - 1) / 2), 1.22, 0.37, 0.38));
            ship.add(i % 2 == 0 ? hardpoint.mirrored() : hardpoint);
        }
        for (int i = 1; i <= 4; i++) {
            ship.add(socket("cargo_" + i, "keel", i % 2 == 0 ? -4 : 4, -4, -4 + 6 * ((i - 1) / 2), "cargo", CARGO_BAY)
                    .withBoxes(shipBox(pilotSide(i) * 0.75, 1.555, i <= 2 ? 0.77 : -0.35, 1.12, 0.89, 1.08)));
        }
        ship.add(socket("mast_port", "keel", 6, 10, 0, "sensors", SENSOR_MAST).withBoxes(shipBox(-1.125, 3.97, 0, 0.57, 1.78, 0.56)));
        ship.add(socket("mast_starboard", "keel", -6, 10, 0, "sensors", SENSOR_MAST).withBoxes(shipBox(1.125, 3.97, 0, 0.57, 1.78, 0.56)));
        ship.add(socket("rcs_fore", "keel", 0, 2, -20, "control", RCS_CLUSTER));
        ship.add(socket("rcs_aft", "keel", 0, 2, 16, "control", RCS_CLUSTER));
        ship.add(socket("dorsal_spine", "keel", 0, 8, 4, "hull", DORSAL_SPINE).withBoxes(shipBox(0, 4.53, -2.435, 0.56, 2.9, 5.63)));
        ship.add(socket("ventral_fin", "keel", 0, -8, 8, "control", VENTRAL_FIN).withBoxes(shipBox(0, 0.97, -3.095, 0.56, 2.72, 3.57)));
        map.put(SHIP, new Chassis(SHIP_SIZE, "keel", List.copyOf(ship), new Chassis.Cockpit(0.9f, -0.3f, 0f)).withDocks(List.of(MECH)));

        // The Shuttle: a second Ship-class layout. Socket ids are the bones of the art rig (pivots are its positions, in pixels).
        List<Socket> shuttle = new ArrayList<>();
        shuttle.add(root("body", SHUTTLE_HULL, "core").withBoxes(shuttleBox(0, 2, 2.5, 4.2, 3.9, 5), shuttleBox(0, 2, -2.5, 4.2, 3.9, 5)));
        shuttle.add(socket("nose", "body", 0, 14.08, 40, "hull", SHUTTLE_NOSE).withBoxes(shuttleBox(0, 1.8, 6.4, 3.6, 2, 2.8)));
        shuttle.add(socket("windshield", "body", 0, 28.8, 35.3, "control", SHUTTLE_WINDSHIELD));
        shuttle.add(socket("dome", "body", 0, 33, 11.2, "sensors", SHUTTLE_DOME).withBoxes(shuttleBox(0, 4.25, 2.4, 2, 0.7, 2)));
        shuttle.add(socket("ridge", "body", 0, 31, -14.4, "hull", SHUTTLE_RIDGE).withBoxes(shuttleBox(0, 4.12, -1.8, 1.5, 0.5, 5)));
        shuttle.add(socket("aft", "body", 0, 17.9, -32, "cargo", SHUTTLE_AFT).withBoxes(shuttleBox(0, 2.5, -5, 5, 3.4, 2)));
        shuttle.add(socket("strut_l", "body", 16.1, 14.1, -12.8, "propulsion", SHUTTLE_STRUT).withBoxes(shuttleBox(-3.25, 1.75, -1.6, 2.5, 0.5, 1.5)));
        shuttle.add(socket("strut_l2", "body", 16.1, 14.1, -28.8, "propulsion", SHUTTLE_STRUT).withBoxes(shuttleBox(-3.25, 1.75, -3.6, 2.5, 0.5, 1.5)));
        shuttle.add(socket("strut_r", "body", -16.1, 14.1, -12.8, "propulsion", SHUTTLE_STRUT).withBoxes(shuttleBox(3.25, 1.75, -1.6, 2.5, 0.5, 1.5)));
        shuttle.add(socket("strut_r2", "body", -16.1, 14.1, -28.8, "propulsion", SHUTTLE_STRUT).withBoxes(shuttleBox(3.25, 1.75, -3.6, 2.5, 0.5, 1.5)));
        shuttle.add(socket("nacelle_l", "body", 40, 10, -19.2, "propulsion", SHUTTLE_NACELLE)
                .withBoxes(shuttleBox(-5, 1.25, -4.7, 1.6, 1.5, 4.6), shuttleBox(-5, 1.25, -0.2, 1.6, 1.5, 4.6)));
        shuttle.add(socket("nacelle_r", "body", -40, 10, -19.2, "propulsion", SHUTTLE_NACELLE)
                .withBoxes(shuttleBox(5, 1.25, -4.7, 1.6, 1.5, 4.6), shuttleBox(5, 1.25, -0.2, 1.6, 1.5, 4.6)));
        map.put(SHUTTLE, new Chassis(SHUTTLE_SIZE, "body", List.copyOf(shuttle), new Chassis.Cockpit(2.0f, 0.0f, 0f)).withoutTrim().withDocks(List.of(MECH)));

        // The Titan: the saucer is the core. Socket ids are the bones of the art rig (pivots are its positions, in pixels).
        List<Socket> titan = new ArrayList<>();
        titan.add(root("saucer", TITAN_SAUCER, "core").withBoxes(titanBox(0, 13.5, 14, 16, 8, 32),
                titanBox(-12, 13.5, 14, 8, 8, 22), titanBox(12, 13.5, 14, 8, 8, 22)));
        // The neck's section is also the drive hull, the rig's root bone.
        titan.add(socket("neck", "saucer", 0, 17.6, -6.4, "hull", TITAN_NECK).withBoxes(titanBox(0, 11, 0.8, 3, 3, 10),
                titanBox(0, 5.25, -17, 10, 10.5, 10), titanBox(0, 5.25, -7, 10, 10.5, 10), titanBox(0, 5.25, 1, 10, 10.5, 10)));
        titan.add(socket("bridge", "saucer", 0, 35.04, 28, "control", TITAN_BRIDGE).withBoxes(titanBox(0, 18, 14, 4, 1.2, 4)));
        titan.add(socket("sensor", "saucer", 0, 18.5, 28, "sensors", TITAN_SENSOR_ARRAY));
        titan.add(socket("deflector", "neck", 0, 10, 9.6, "hull", TITAN_DEFLECTOR));
        titan.add(socket("bay_door", "neck", 0, 6, -48, "cargo", TITAN_BAY_DOOR).withBoxes(titanBox(0, 5.5, -23.5, 6, 5, 3)));
        titan.add(socket("pylon_l", "neck", 6.4, 17.6, -32, "propulsion", TITAN_PYLON)
                .withBoxes(titanBox(-4.75, 10.9, -16, 4.5, 5.7, 4), titanBox(-9.25, 16.6, -16, 4.5, 5.7, 4)));
        titan.add(socket("pylon_r", "neck", -6.4, 17.6, -32, "propulsion", TITAN_PYLON)
                .withBoxes(titanBox(4.75, 10.9, -16, 4.5, 5.7, 4), titanBox(9.25, 16.6, -16, 4.5, 5.7, 4)));
        titan.add(socket("nacelle_l", "pylon_l", 22, 38, -34, "propulsion", TITAN_NACELLE).withBoxes(titanBox(-11, 19, -26.5, 5, 5, 10),
                titanBox(-11, 19, -17, 5, 5, 10), titanBox(-11, 19, -7.5, 5, 5, 10)));
        titan.add(socket("nacelle_r", "pylon_r", -22, 38, -34, "propulsion", TITAN_NACELLE).withBoxes(titanBox(11, 19, -26.5, 5, 5, 10),
                titanBox(11, 19, -17, 5, 5, 10), titanBox(11, 19, -7.5, 5, 5, 10)));
        map.put(TITAN, new Chassis(TITAN_SIZE, "saucer", List.copyOf(titan), new Chassis.Cockpit(1.7f, 0.5f, 0f)).withoutTrim().withDocks(List.of(MECH)));
        map.put(TITAN_DRIVE, driveHalf(titan));
        return Map.copyOf(map);
    }

    /** A Ship box, in blocks at the Ship's scale, from the feet. */
    /**
     * A Colossus arm section with its box, measured off the Mech's model (mech_suit.geo.json: arm_*, elbow_*, hand_* in its rest pose,
     * a model pixel being a sixteenth of a block at scale 1, its x right and z forward): the arms stand out of the vanilla box, which a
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

    private static HitBox shipBox(double right, double up, double forward, double width, double height, double length) {
        return box(SIZE_CLASSES.get(SHIP_SIZE).scale(), right, up, forward, width, height, length);
    }

    /** Which side of the pilot the {@code i}th of a pair of Ship sections is on: the first of each pair is the port, left side. */
    private static int pilotSide(int i) {
        return i % 2 == 0 ? 1 : -1;
    }

    /** A Titan box, in blocks at the Titan's scale: its feet are the model's origin. */
    private static HitBox titanBox(double right, double up, double forward, double width, double height, double length) {
        return box(SIZE_CLASSES.get(TITAN_SIZE).scale(), right, up, forward, width, height, length);
    }

    /** A Shuttle box, in blocks at the Shuttle's scale, measured from the model's origin, which stands below the feet. */
    private static HitBox shuttleBox(double right, double up, double forward, double width, double height, double length) {
        return box(SIZE_CLASSES.get(SHUTTLE_SIZE).scale(), right, up - SHUTTLE_ORIGIN_BELOW_FEET, forward, width, height, length);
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
