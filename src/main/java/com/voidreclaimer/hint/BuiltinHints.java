package com.voidreclaimer.hint;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.hint.Hint;
import com.voidreclaimer.replicator.Milestones;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * The mod's own hints, written by datagen to {@code data/void_reclaimer/void_reclaimer/hint/}. A text that names a key gives it as a
 * keybind component, so the card names the key as the player has it bound (docs/design/ui.md, "Keys in text").
 */
public final class BuiltinHints {
    public static final ResourceKey<Hint> FLIGHT = key("flight");
    public static final ResourceKey<Hint> DUST_SENSOR = key("dust_sensor");
    public static final ResourceKey<Hint> TOOL = key("tool");
    public static final ResourceKey<Hint> TETHER = key("tether");
    public static final ResourceKey<Hint> LOW_POWER = key("low_power");
    public static final ResourceKey<Hint> HELM = key("helm");
    public static final ResourceKey<Hint> CRASH = key("crash");
    public static final ResourceKey<Hint> HANDS_FULL = key("hands_full");
    public static final ResourceKey<Hint> FEEDING = key("feeding");
    public static final ResourceKey<Hint> BELT_HOLD = key("belt_hold");
    public static final ResourceKey<Hint> IN_CLOUD = key("in_cloud");
    public static final ResourceKey<Hint> FIRST_LAUNCH = key("first_launch");
    public static final ResourceKey<Hint> HULL_CAMERA = key("hull_camera");
    public static final ResourceKey<Hint> VIDEO_SCREEN = key("video_screen");
    public static final ResourceKey<Hint> FEED_CARD = key("feed_card");

    public static final Map<ResourceKey<Hint>, Hint> ALL = all();

    private BuiltinHints() {}

    private static Map<ResourceKey<Hint>, Hint> all() {
        Map<ResourceKey<Hint>, Hint> map = new LinkedHashMap<>();
        // Taught from the boot, gone at the first thrust: most players press a key at once, and those who don't are the ones it is for.
        map.put(FLIGHT, withKeys(FLIGHT, HintConditions.ALWAYS, HintConditions.THRUSTING, Optional.of(Milestones.AWAKENING), 0, 30,
                "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.void_reclaimer.toggle_dampener"));
        map.put(DUST_SENSOR, withKeys(DUST_SENSOR, HintConditions.DUST_SENSOR_FITTED, null, Optional.empty(), 10, Hint.DEFAULT_SECONDS,
                "key.void_reclaimer.sensor_pulse", "key.void_reclaimer.cloud_scanner"));
        // The first cloud (n1123p-cloud-hint): the reserve fills far faster flying than parked, and only the Codex said so. In the replay of
        // 2026-11-23 a Drone parked in a core at 70% gained 4.4 dust a minute, and its flight in had given 6.5 in twelve seconds. After the
        // sensor's card, which the same minutes bring, and before the tool's.
        map.put(IN_CLOUD, new Hint(id(HintConditions.IN_CLOUD), Optional.empty(), Optional.empty(), 15, Hint.DEFAULT_SECONDS));
        map.put(TOOL, withKeys(TOOL, HintConditions.TOOL_FITTED, null, Optional.empty(), 20, Hint.DEFAULT_SECONDS,
                "key.void_reclaimer.module_wheel"));
        map.put(TETHER, withKeys(TETHER, HintConditions.TETHERED, null, Optional.empty(), 30, Hint.DEFAULT_SECONDS,
                "key.void_reclaimer.recall"));
        map.put(LOW_POWER, new Hint(id(HintConditions.LOW_POWER), Optional.empty(), Optional.empty(), 40, Hint.DEFAULT_SECONDS));
        // The first time at a Helm: its keys aren't the body's (Shift lowers the ship, Leave Seat gets up). Long, like the flight hint.
        map.put(HELM, withKeys(HELM, HintConditions.AT_HELM, null, Optional.empty(), 50, 30,
                "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.void_reclaimer.roll_left",
                "key.void_reclaimer.roll_right", "key.void_reclaimer.leave_seat"));
        // The first crash that cost the body something (n1121c-crash-hint): nothing else says that a hit hurts, and a head-on hit at a Drone's
        // top speed takes all its health. After the others, so a card already due is not pushed off by it.
        map.put(CRASH, new Hint(id(HintConditions.CRASHED), Optional.empty(), Optional.empty(), 60, Hint.DEFAULT_SECONDS));
        // A full hotbar with a tool fitted (n1122b-hand-full-hint): the tool goes dead without a word, and 160 s of digging mined nothing in the
        // survival run of 2026-11-22. It comes when the last slot fills, before the first wasted dig.
        map.put(HANDS_FULL, new Hint(id(HintConditions.HANDS_FULL), Optional.empty(), Optional.empty(), 70, Hint.DEFAULT_SECONDS));
        // The first machine that has to be fed (n1122b-feed-by-hopper-hint): with no gravity a thrown stack floats beside it, and an hour of
        // the survival run of 2026-11-22 went on throwing shards at Crushing Wheels. It comes when the machine reaches the inventory.
        map.put(FEEDING, new Hint(id(HintConditions.HOLDS_FED_MACHINE), Optional.empty(), Optional.empty(), 80, Hint.DEFAULT_SECONDS));
        // The first Deployer or Spout (n1123j-held-hint): on a belt an empty one holds whatever reaches it, with no sign on the machine. The
        // truss line of the playtest of 2026-11-23 stood still three times this way, and it happens the moment a station uses its last item.
        // After the feeding hint, which the same machines bring.
        map.put(BELT_HOLD, new Hint(id(HintConditions.HOLDS_BELT_HOLDER), Optional.empty(), Optional.empty(), 90, Hint.DEFAULT_SECONDS));
        // What one satellite needs (n1126a-launch-needs-list): First Launches follows Starship at once, and the replay of 2026-11-25 stood at
        // payload step 6 of 8 after 2 h 40 min with neither power nor pad begun, for nothing listed the parts in one place. It comes with
        // Starship, which also opens the Launch Controller, and is kept in the Journal; a world with a satellite up never shows it. After
        // 20 s (40 until 2026-12-20) the card folds to its title under the pinned objective until the first launch (sat-card-fold, the
        // owner's answer of 2026-12-20: the full card stood over the right of the view).
        map.put(FIRST_LAUNCH, new Hint(id(HintConditions.ALWAYS), Optional.of(id(HintConditions.FIRST_SATELLITE)), Optional.of(Milestones.STARSHIP), 100, 20));
        // The ship cameras' three pieces (cam-help): nothing on the blocks says that the Feed Card is what joins them, so each card says
        // it the first time its piece reaches the inventory, in the order a player most often makes them: camera, card, screen.
        map.put(HULL_CAMERA, new Hint(id(HintConditions.HOLDS_HULL_CAMERA), Optional.empty(), Optional.empty(), 110, Hint.DEFAULT_SECONDS));
        map.put(FEED_CARD, new Hint(id(HintConditions.HOLDS_FEED_CARD), Optional.empty(), Optional.empty(), 120, Hint.DEFAULT_SECONDS));
        map.put(VIDEO_SCREEN, new Hint(id(HintConditions.HOLDS_VIDEO_SCREEN), Optional.empty(), Optional.empty(), 130, Hint.DEFAULT_SECONDS));
        return map;
    }

    /** A hint whose text is its lang line with {@code keys}, in order, as the placeholders' keybind arguments. */
    private static Hint withKeys(ResourceKey<Hint> hint, String when, String until, Optional<ResourceKey<com.voidreclaimer.api.milestone.Milestone>> after,
                                 int order, int seconds, String... keys) {
        Object[] args = Arrays.stream(keys).map(Component::keybind).toArray();
        return new Hint(id(when), Optional.ofNullable(until).map(BuiltinHints::id), after, order, seconds, Optional.empty(),
                Optional.of(Component.translatable(Hint.key(hint.location(), ".text"), args)));
    }

    private static ResourceLocation id(String name) {
        return VoidReclaimer.id(name);
    }

    private static ResourceKey<Hint> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.HINT, VoidReclaimer.id(name));
    }
}
