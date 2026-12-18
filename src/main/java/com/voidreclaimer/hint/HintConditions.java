package com.voidreclaimer.hint;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.hint.HintCondition;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.dust.DustSensor;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.HelmSeat;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own hint conditions, in the code registry {@code void_reclaimer:hint_condition}. */
public final class HintConditions {
    public static final DeferredRegister<HintCondition> CONDITIONS = DeferredRegister.create(VoidReclaimerRegistries.HINT_CONDITION, VoidReclaimer.MOD_ID);

    public static final String ALWAYS = "always";
    /** A thrust key is held: the input the client last sent. */
    public static final String THRUSTING = "thrusting";
    /** A Dust Sensor is in a sensor mount (carried ones do nothing). */
    public static final String DUST_SENSOR_FITTED = "dust_sensor_fitted";
    /** Any tool module is in a tool mount. */
    public static final String TOOL_FITTED = "tool_fitted";
    /** Clipped to a Tether Anchor right now. */
    public static final String TETHERED = "tethered";
    /** In low power mode: energy hit zero and hasn't yet recovered. */
    public static final String LOW_POWER = "low_power";
    /** Sitting at a Helm. */
    public static final String AT_HELM = "at_helm";
    /** A crash cost the body health or wear in the last ten seconds ({@code CrashRules.HURT_HINT_TICKS}); a gentle bump does not. */
    public static final String CRASHED = "crashed";
    /** A tool is fitted and every hotbar slot holds something: there is no empty hand for the tool to work from (n1122b-hand-full-hint). */
    public static final String HANDS_FULL = "hands_full";
    public static final String HOLDS_FED_MACHINE = "holds_fed_machine";
    /** The inventory holds a machine that stops a belt while it is empty, an item of {@code #void_reclaimer:belt_holders} (n1123j-held-hint). */
    public static final String HOLDS_BELT_HOLDER = "holds_belt_holder";
    /** The Dyson Sphere has its first truss module in orbit, whoever launched it: a Quantum Receiver starts to pay (n1123l-receiver-named-early). */
    public static final String FIRST_TRUSS = "first_truss";
    /** Inside a dust cloud: the reserve is filling, slowly while the body sits still (n1123p-cloud-hint). */
    public static final String IN_CLOUD = "in_cloud";
    /** The Dyson Sphere has a satellite in orbit, whoever launched it: the first launch is done (n1126a-launch-needs-list). */
    public static final String FIRST_SATELLITE = "first_satellite";
    /** The inventory holds a Hull Camera, any block item whose block is one ({@code shipcam/HullCameraBlock}): its hint says how a camera is linked. */
    public static final String HOLDS_HULL_CAMERA = "holds_hull_camera";
    /** The inventory holds a Video Screen, any block item whose block is one ({@code shipcam/VideoScreenBlock}). */
    public static final String HOLDS_VIDEO_SCREEN = "holds_video_screen";
    /** The inventory holds a Feed Card, any item that is one ({@code shipcam/FeedCardItem}). */
    public static final String HOLDS_FEED_CARD = "holds_feed_card";
    /** Every built-in name, for tests that check the built-in hints name only these. */
    public static final List<String> NAMES = List.of(ALWAYS, THRUSTING, DUST_SENSOR_FITTED, TOOL_FITTED, TETHERED, LOW_POWER, AT_HELM, CRASHED, HANDS_FULL,
            HOLDS_FED_MACHINE, HOLDS_BELT_HOLDER, FIRST_TRUSS, IN_CLOUD, FIRST_SATELLITE, HOLDS_HULL_CAMERA, HOLDS_VIDEO_SCREEN, HOLDS_FEED_CARD);

    static {
        CONDITIONS.register(ALWAYS, () -> player -> true);
        CONDITIONS.register(THRUSTING, () -> player -> player.getData(ModAttachments.FLIGHT_INPUT).isThrusting());
        CONDITIONS.register(DUST_SENSOR_FITTED, () -> DustSensor::has);
        CONDITIONS.register(TOOL_FITTED, () -> player -> Bodies.data(player).hasInstalled(ModuleKind.TOOL, stack -> !stack.isEmpty()));
        CONDITIONS.register(TETHERED, () -> player -> player.getData(ModAttachments.TETHER).clipped());
        CONDITIONS.register(LOW_POWER, () -> player -> player.getData(ModAttachments.ENERGY).lowPower());
        CONDITIONS.register(AT_HELM, () -> player -> player.getVehicle() instanceof HelmSeat);
        CONDITIONS.register(CRASHED, () -> BodyCrash::hurtRecently);
        CONDITIONS.register(HANDS_FULL, () -> HintConditions::handsFull);
        // The first machine that has to be fed is in the inventory: the moment before the first item is thrown at it.
        CONDITIONS.register(HOLDS_FED_MACHINE, () -> player -> player.getInventory().contains(com.voidreclaimer.registry.ModTags.FED_MACHINES));
        // A Deployer or a Spout is in the inventory: before the first belt line stands still under one that ran out.
        CONDITIONS.register(HOLDS_BELT_HOLDER, () -> player -> player.getInventory().contains(com.voidreclaimer.registry.ModTags.BELT_HOLDERS));
        // One truss already gives a Receiver rotation; the sphere is the world's, so the card comes to everyone in it.
        CONDITIONS.register(FIRST_TRUSS, () -> player -> com.voidreclaimer.dyson.DysonSphereData.of(player.server).trusses() >= 1);
        // One satellite already launched: the card that says what one needs is not for a player past it (the sphere is the world's).
        // Launched ever, not live: a swarm that has worn down to nothing has still had its first launch.
        CONDITIONS.register(FIRST_SATELLITE, () -> player -> com.voidreclaimer.dyson.DysonSphereData.of(player.server).launched() >= 1);
        // The middle of the body is in a cloud, as the dust gain asks (DustTicker).
        CONDITIONS.register(IN_CLOUD, () -> HintConditions::inCloud);
        // The ship cameras' three pieces (cam-help): each brings its card the first time it reaches the inventory, asked by its type, so
        // an addon's subclass counts too.
        CONDITIONS.register(HOLDS_HULL_CAMERA, () -> player -> holdsBlock(player, com.voidreclaimer.shipcam.HullCameraBlock.class));
        CONDITIONS.register(HOLDS_VIDEO_SCREEN, () -> player -> holdsBlock(player, com.voidreclaimer.shipcam.VideoScreenBlock.class));
        CONDITIONS.register(HOLDS_FEED_CARD, () -> player -> player.getInventory().hasAnyMatching(
                stack -> stack.getItem() instanceof com.voidreclaimer.shipcam.FeedCardItem));
    }

    private HintConditions() {}

    private static boolean inCloud(ServerPlayer player) {
        com.voidreclaimer.dust.DustField field = com.voidreclaimer.dust.DustField.of(player.level());
        return field != null && field.sample(player.getBoundingBox().getCenter()).inCloud();
    }

    /** The inventory holds a block item whose block is a {@code type}. */
    private static boolean holdsBlock(ServerPlayer player, Class<?> type) {
        return player.getInventory().hasAnyMatching(stack -> stack.getItem() instanceof net.minecraft.world.item.BlockItem item
                && type.isInstance(item.getBlock()));
    }

    /** A tool works from an empty hand ({@code ToolModules}), and with all nine hotbar slots full no slot the player can select is one. */
    private static boolean handsFull(ServerPlayer player) {
        if (!Bodies.data(player).hasInstalled(ModuleKind.TOOL, stack -> !stack.isEmpty())) {
            return false;
        }
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (player.getInventory().getItem(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
