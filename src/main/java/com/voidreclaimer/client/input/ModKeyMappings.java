package com.voidreclaimer.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Every key of the mod. Most are in-game keys; the ones that only fly a ship are {@link SeatKeyContext#HELM} keys and the body's own
 * (Free Look, the roll keys, the Module Wheel) {@link SeatKeyContext#BODY} keys, so one key can act at the Helm and another away from it:
 * Left Alt is Free Look and Q and E roll in both (docs/design/ui.md, "Keys").
 */
public final class ModKeyMappings {
    public static final String CATEGORY = "key.categories.void_reclaimer";

    public static final KeyMapping TOGGLE_DAMPENER = new KeyMapping("key.void_reclaimer.toggle_dampener",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    public static final KeyMapping TOGGLE_CREATIVE_THRUSTERS = new KeyMapping("key.void_reclaimer.toggle_creative_thrusters",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    public static final KeyMapping SENSOR_PULSE = new KeyMapping("key.void_reclaimer.sensor_pulse",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);

    /**
     * Opens the body's inventory wherever vanilla's own key can't: in flight Q and E roll (held bodies, plan step 2.10), so vanilla's
     * inventory key on E steps aside there. I, as in Space Engineers.
     */
    public static final KeyMapping INVENTORY = new KeyMapping("key.void_reclaimer.inventory",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY);

    public static final KeyMapping REPLICATOR = new KeyMapping("key.void_reclaimer.replicator",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    /**
     * The terminal, as in Space Engineers (the UI redo, row n1202k-ui-terminal-key): opens the AI's screens on the tab they were last closed
     * on ({@code AiTabs.last}), and closes them from any tab. K, which was the Ore Prospector's until it moved to Shift+K.
     */
    public static final KeyMapping TERMINAL = new KeyMapping("key.void_reclaimer.terminal",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);
    /** Steps the HUD through full, no hints, minimal and hidden ({@code HudModes}, the owner's answer n1202k-ui-hud-modes): F6. */
    public static final KeyMapping HUD_MODE = new KeyMapping("key.void_reclaimer.hud_mode",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, CATEGORY);
    /**
     * Steps the marks of things in the world through names, pins and off ({@code HudModes}, {@code WorldMarks}; the owner's answer
     * n1202k-ui-hud-modes: "with Alt it cycles the world marks"): Alt+F6. NeoForge looks for the held modifier's binding first, so it never
     * also steps the HUD mode.
     */
    public static final KeyMapping WORLD_MARKS = new KeyMapping("key.void_reclaimer.world_marks",
            KeyConflictContext.IN_GAME, net.neoforged.neoforge.client.settings.KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6,
            CATEGORY);
    /**
     * Opens the HUD screen ({@code HudSettingsScreen}: each piece shown or hidden by name): Shift+F6, beside the mode key. NeoForge looks for a
     * binding with the held modifier first, so Shift+F6 never also steps the mode.
     */
    public static final KeyMapping HUD_SETTINGS = new KeyMapping("key.void_reclaimer.hud_settings",
            KeyConflictContext.IN_GAME, net.neoforged.neoforge.client.settings.KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6,
            CATEGORY);
    /** Opens the AI's screens on the Body tab, or closes them from it; unbound at first (n1202k-ui-terminal-key). */
    public static final KeyMapping BODY_TAB = new KeyMapping("key.void_reclaimer.body_tab",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    /** Opens the AI's screens on the Codex tab, where it was left, or closes them from it; unbound at first (n1202k-ui-terminal-key). */
    public static final KeyMapping CODEX_TAB = new KeyMapping("key.void_reclaimer.codex_tab",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    /** Opens the AI's screens on the Control tab, or closes them from it; unbound at first, as the Body's and the Codex's (control-tab-key). */
    public static final KeyMapping CONTROL_TAB = new KeyMapping("key.void_reclaimer.control_tab",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    /**
     * In the Replicator, on a focused design row: chooses it and queues it, as Enter and then the Replicate button do (i173; the owner's
     * call {@code n1118g-ctrl-enter}, taken as recommended, 2026-11-19: a binding, Ctrl+Enter at first, named in the Replicate button's
     * tooltip). While it is Ctrl+Enter the keypad's Enter works too ({@code RecipeRows.replicateKey}).
     */
    public static final KeyMapping REPLICATE = new KeyMapping("key.void_reclaimer.replicate",
            KeyConflictContext.GUI, net.neoforged.neoforge.client.settings.KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_ENTER, CATEGORY);

    public static final KeyMapping RECALL = new KeyMapping("key.void_reclaimer.recall",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);

    /** Takes a body apart, or joins it to its half. Y: J was the Relic Scan's as well, and Y is bound by nothing else in the pack. */
    public static final KeyMapping SEPARATE = new KeyMapping("key.void_reclaimer.separate",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);
    /** Opens the picker for the seat a body carries; in a shell linked from a seat at a station, the hop picker ({@code link/HopPicker}). */
    public static final KeyMapping OPEN_UPLINK = new KeyMapping("key.void_reclaimer.open_uplink",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, CATEGORY);
    /**
     * Opens the terminal on the Control tab ({@code client/screen/ControlScreen}), whose REMOTE rows are the machines whose screens open from
     * afar (far-screens-retire, the owner's {@code cp-far-key}); closes it there. Unbound until the owner picks a key (Running page
     * {@code n1117b-far-key}); set it in Controls.
     */
    public static final KeyMapping FAR_SCREENS = new KeyMapping("key.void_reclaimer.far_screens",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    /** Leaves a shell and goes home (H for home). */
    public static final KeyMapping UNLINK = new KeyMapping("key.void_reclaimer.unlink",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    public static final KeyMapping CLOUD_SCANNER = new KeyMapping("key.void_reclaimer.cloud_scanner",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);

    /** Hides or shows a Signal Mapper's map. */
    public static final KeyMapping SIGNAL_MAP = new KeyMapping("key.void_reclaimer.signal_map",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, CATEGORY);

    /**
     * Picks which ore an Ore Prospector's ping follows: each one in reach in turn, then the nearest of any kind again. Shift+K since the
     * terminal took K (n1202k-ui-prospector-key, 2026-12-03); a saved K moves once ({@link KeyMoves}). NeoForge looks for a binding with
     * the held modifier first, so Shift+K is never also the terminal.
     */
    public static final KeyMapping PROSPECTOR_ORE = new KeyMapping("key.void_reclaimer.prospector_ore",
            KeyConflictContext.IN_GAME, net.neoforged.neoforge.client.settings.KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K,
            CATEGORY);

    /** Sends a Relic Scanner's ping, which costs a lot of energy, so it is never automatic. */
    public static final KeyMapping RELIC_SCAN = new KeyMapping("key.void_reclaimer.relic_scan",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);
    /** Hides or shows the found black holes' HUD marks (black holes Phase 3). Unbound: most players never need it. */
    public static final KeyMapping TOGGLE_BLACK_HOLE_MARKS = new KeyMapping("key.void_reclaimer.toggle_black_hole_marks",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    /** Shows or hides the HUD Link Mk II's balance view (docs/design/ui.md, "The balance view"). Unbound, and off each launch. */
    public static final KeyMapping TOGGLE_BALANCE_VIEW = new KeyMapping("key.void_reclaimer.toggle_balance_view",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);
    /**
     * Makes the contact looked at the HUD Link Mk II's target, or lets it go when looking at nothing ({@code client/hud/ContactTarget}). Ctrl+T,
     * T for target: every letter alone is taken, and the key is there only with a Mk II fitted, so without one T stays the chat with Ctrl held.
     */
    public static final KeyMapping CONTACT_TARGET = new KeyMapping("key.void_reclaimer.contact_target",
            ArLinkKeyContext.INSTANCE, net.neoforged.neoforge.client.settings.KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_T, CATEGORY);

    /**
     * Hold to open the module wheel. The key under Esc (grave accent): it was Left Alt until 2026-11-13, but the wheel's screen stopped
     * the body's Free Look on the same key on any body with tool mounts; C is vanilla's save-hotbar key, and every letter is taken.
     */
    public static final KeyMapping MODULE_WHEEL = new KeyMapping("key.void_reclaimer.module_wheel",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_GRAVE_ACCENT, CATEGORY);

    /**
     * With a hull plate in hand, hold to open the shape wheel ({@code ShapeWheelScreen}). On the Module Wheel's key: a tool works from an empty
     * main hand, so with a plate in it that wheel has nothing to pick, and this one opens ({@code ClientBodyController}). With the plate in the
     * other hand and the main hand empty the key is the Module Wheel's ({@code ShapeWheelScreen.comesFirst}).
     */
    public static final KeyMapping SHAPE_WHEEL = new KeyMapping("key.void_reclaimer.shape_wheel",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_GRAVE_ACCENT, CATEGORY);

    /** Press, in third person, to orbit the camera round the body with the mouse, and again to stop (O by default). */
    public static final KeyMapping ORBIT_CAMERA = new KeyMapping("key.void_reclaimer.orbit_camera",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);

    /**
     * Writes a mark with no text into the play-test recording ({@code client/debug/PlaytestRecorder}, {@code /vrclient mark}), starting the
     * recording first when it is off; a debug aid for the multiplayer play test (row n1211w-da-mark-key). Backslash by default: the owner
     * asked for "tilde or similar key", and the key under Esc already opens the Module Wheel, and the jump list at a Helm.
     */
    public static final KeyMapping MARK_MOMENT = new KeyMapping("key.void_reclaimer.mark_moment",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_BACKSLASH, CATEGORY);

    /** Opens the full-window body assembly view. Unbound by default: the Body tab has a button for it. */
    public static final KeyMapping ASSEMBLY = new KeyMapping("key.void_reclaimer.assembly",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN, CATEGORY);

    /** Photo mode: a free camera with the HUD hidden. Inside: drag to look, WASD/Space/Shift to move (Ctrl fast), scroll for FOV, Q/E to roll, R resets roll, G debug layer, Enter for a screenshot. */
    public static final KeyMapping PHOTO_MODE = new KeyMapping("key.void_reclaimer.photo_mode",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, CATEGORY);

    /** At the Helm only, so X away from it is {@link #TOGGLE_THRUSTERS}. */
    public static final KeyMapping TOGGLE_RCS_LOCK = new KeyMapping("key.void_reclaimer.toggle_rcs_lock",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
    /** Away from a Helm: a body with legs switches its thrusters off or on (X, as the jetpack key in Space Engineers). */
    public static final KeyMapping TOGGLE_THRUSTERS = new KeyMapping("key.void_reclaimer.toggle_thrusters",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
    /** No default key: choosing how the Helm steers is a setting, not something to press by accident in flight. */
    public static final KeyMapping TOGGLE_AIM_STEERING = new KeyMapping("key.void_reclaimer.toggle_aim_steering",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    /**
     * The speed limit near vessels ({@code flight/InteriorSpeedLimit}, n1213a-q-interior-speed), kept in the client config. No default key:
     * every free letter is vanilla's or ours, and Ctrl+Z, the Helm's match speed, would toggle the dampener on Z with it in flight.
     */
    public static final KeyMapping TOGGLE_SPEED_LIMIT = new KeyMapping("key.void_reclaimer.toggle_speed_limit",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
    /** At the Helm: its parking hold, which holds the vessel still while nobody sits in it (P by default). */
    public static final KeyMapping TOGGLE_PARKING_HOLD = new KeyMapping("key.void_reclaimer.toggle_parking_hold",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);
    /** At the Helm: match speed with the nearest vessel, Space Engineers' relative dampeners and its Ctrl+Z. */
    public static final KeyMapping TOGGLE_MATCH_SPEED = new KeyMapping("key.void_reclaimer.toggle_match_speed",
            SeatKeyContext.HELM, net.neoforged.neoforge.client.settings.KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    /**
     * Away from a Helm: the vessel aimed at within {@code flight.dampenerPickRange} becomes the dampener's frame, or deep space's when aimed at
     * nothing (Ctrl+Z, the Helm's match speed key, as Space Engineers' relative dampeners; plain Z stays the dampener's switch).
     */
    public static final KeyMapping PICK_DAMPENER_FRAME = new KeyMapping("key.void_reclaimer.pick_dampener_frame",
            SeatKeyContext.BODY, net.neoforged.neoforge.client.settings.KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    /**
     * At the Helm: every Mag Clamp aboard on, or off when any is on (Ctrl+P by default: Space Engineers locks landing gear on P, and our P
     * is the parking hold; Running page {@code n1117c-clamp-key}).
     */
    public static final KeyMapping TOGGLE_MAG_CLAMPS = new KeyMapping("key.void_reclaimer.toggle_mag_clamps",
            SeatKeyContext.HELM, net.neoforged.neoforge.client.settings.KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY);
    public static final KeyMapping FREE_LOOK = new KeyMapping("key.void_reclaimer.free_look",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);

    /**
     * At the Helm: the jump list, read from the vessel the pilot sits in (jump drive PR 5d). On the Module Wheel's key, which acts only
     * away from a Helm (the Running page's row n1120z-jump-key).
     */
    public static final KeyMapping JUMP_LIST = new KeyMapping("key.void_reclaimer.jump_list",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_GRAVE_ACCENT, CATEGORY);
    /**
     * At the Helm: steps through the Hull Cameras aboard in full view, and past the last back to the pilot's own (ship cameras PR 8,
     * {@code cam-helm-view}). C, as a camera: vanilla's C only acts in creative together with a number key, as X does for the RCS lock.
     */
    public static final KeyMapping HELM_CAMERAS = new KeyMapping("key.void_reclaimer.helm_cameras",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);
    /** Gets up from a Helm: Shift is heave-down there, so leaving has its own key (docs/design/ui.md, "Keys"; the owner's answer of 2026-11-06). */
    public static final KeyMapping LEAVE_SEAT = new KeyMapping("key.void_reclaimer.leave_seat",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_BACKSPACE, CATEGORY);

    /** Hands a vessel's controls about, in one of its chairs: takes them, asks for them, hands them over or lets them go ({@code ship/CrewControls}). */
    public static final KeyMapping CONTROLS = new KeyMapping("key.void_reclaimer.controls",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_ENTER, CATEGORY);

    /**
     * Roll a flying body about its view, Space Engineers style (held bodies, plan step 2.10). In the body's key context, so the Helm keeps
     * its own Q and E; while thrusters are on, vanilla's drop and inventory keys step aside where they share a key with these
     * ({@link ClientFlightRoll}), and the Inventory key opens the inventory instead.
     */
    public static final KeyMapping FLY_ROLL_LEFT = new KeyMapping("key.void_reclaimer.fly_roll_left",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, CATEGORY);
    public static final KeyMapping FLY_ROLL_RIGHT = new KeyMapping("key.void_reclaimer.fly_roll_right",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, CATEGORY);

    /**
     * Hold to look around without turning the body, Space Engineers style (the owner's answer of 2026-11-09): the mouse swings the camera
     * and the body keeps its heading; letting go eases the view back ({@code client/camera/OrbitCamera}). In the body's key context, so the
     * Helm keeps its own Free Look on the same key.
     */
    public static final KeyMapping FLY_FREE_LOOK = new KeyMapping("key.void_reclaimer.fly_free_look",
            SeatKeyContext.BODY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);

    /**
     * Held while scrolling, sets the Nanite Swarm's build distance (the owner's call {@code n1118g-nanite-scroll}, taken as recommended,
     * 2026-11-19: a key of its own, Left Alt at first, so Sneak stays thrust down). Left Alt is also the body's Free Look: with the Swarm
     * active the scroll goes to the distance, not the camera's zoom ({@code ClientNaniteController.onScroll}).
     */
    public static final KeyMapping NANITE_RANGE = new KeyMapping("key.void_reclaimer.nanite_range",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);

    /** The Helm's rotation axes; its translation axes are the movement keys. */
    public static final KeyMapping ROLL_LEFT = new KeyMapping("key.void_reclaimer.roll_left",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, CATEGORY);
    public static final KeyMapping ROLL_RIGHT = new KeyMapping("key.void_reclaimer.roll_right",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, CATEGORY);
    public static final KeyMapping PITCH_UP = new KeyMapping("key.void_reclaimer.pitch_up",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UP, CATEGORY);
    public static final KeyMapping PITCH_DOWN = new KeyMapping("key.void_reclaimer.pitch_down",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_DOWN, CATEGORY);
    public static final KeyMapping YAW_LEFT = new KeyMapping("key.void_reclaimer.yaw_left",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT, CATEGORY);
    public static final KeyMapping YAW_RIGHT = new KeyMapping("key.void_reclaimer.yaw_right",
            SeatKeyContext.HELM, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT, CATEGORY);

    private ModKeyMappings() {}

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_DAMPENER);
        event.register(TOGGLE_CREATIVE_THRUSTERS);
        event.register(SENSOR_PULSE);
        event.register(REPLICATOR);
        event.register(TERMINAL);
        event.register(HUD_MODE);
        event.register(HUD_SETTINGS);
        event.register(WORLD_MARKS);
        event.register(BODY_TAB);
        event.register(CODEX_TAB);
        event.register(CONTROL_TAB);
        event.register(REPLICATE);
        event.register(INVENTORY);
        event.register(FLY_ROLL_LEFT);
        event.register(FLY_ROLL_RIGHT);
        event.register(FLY_FREE_LOOK);
        event.register(NANITE_RANGE);
        event.register(RECALL);
        event.register(MARK_MOMENT);
        event.register(CLOUD_SCANNER);
        event.register(SIGNAL_MAP);
        event.register(PROSPECTOR_ORE);
        event.register(RELIC_SCAN);
        event.register(TOGGLE_BLACK_HOLE_MARKS);
        event.register(TOGGLE_BALANCE_VIEW);
        event.register(CONTACT_TARGET);
        event.register(UNLINK);
        event.register(OPEN_UPLINK);
        event.register(FAR_SCREENS);
        event.register(SEPARATE);
        event.register(MODULE_WHEEL);
        event.register(SHAPE_WHEEL);
        event.register(ORBIT_CAMERA);
        event.register(PHOTO_MODE);
        event.register(ASSEMBLY);
        event.register(TOGGLE_RCS_LOCK);
        event.register(TOGGLE_THRUSTERS);
        event.register(TOGGLE_PARKING_HOLD);
        event.register(TOGGLE_MATCH_SPEED);
        event.register(PICK_DAMPENER_FRAME);
        event.register(TOGGLE_MAG_CLAMPS);
        event.register(TOGGLE_AIM_STEERING);
        event.register(TOGGLE_SPEED_LIMIT);
        event.register(FREE_LOOK);
        event.register(LEAVE_SEAT);
        event.register(CONTROLS);
        event.register(JUMP_LIST);
        event.register(HELM_CAMERAS);
        event.register(ROLL_LEFT);
        event.register(ROLL_RIGHT);
        event.register(PITCH_UP);
        event.register(PITCH_DOWN);
        event.register(YAW_LEFT);
        event.register(YAW_RIGHT);
    }
}
