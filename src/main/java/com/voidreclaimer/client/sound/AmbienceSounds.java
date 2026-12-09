package com.voidreclaimer.client.sound;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.BlackHoleInterference;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The ambience heard through contact (ambience-sounds; the owner's answers n1207d-sound-contact and -sound-contexts): each tick it reads
 * what the body touches into an {@link AmbienceContact} and starts the loop of each contact that has none playing; each loop fades itself out
 * when its contact ends. Open space stays silent. The fourth loop, a launch's rumble through the pad (launch-rumble), follows the
 * pad's controller as the server syncs it: winding or not, its wind-up and its last launch ({@link LaunchRumble}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class AmbienceSounds {
    /** How far past the body's box a block still counts as touched: a body held to a hull floats a hair off it. */
    private static final double REACH = 0.1;

    private static AmbienceContact now = AmbienceContact.NONE;
    private static AmbienceLoop ship;
    private static AmbienceLoop wreck;
    private static AmbienceLoop cutting;
    private static AmbienceLoop crackle;
    /** The black hole interference on the last tick, 0 to 1 ({@link BlackHoleInterference#now}). */
    private static volatile double interference;
    private static AmbienceLoop rumble;

    private AmbienceSounds() {}

    /** What the body touched on the last tick (for a debug readout or a test). */
    public static AmbienceContact now() {
        return now;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick();
        FrameCost.end(FrameCost.AMBIENCE_SOUNDS_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || ClientConfig.AMBIENCE_VOLUME.get() <= 0.0) {
            now = AmbienceContact.NONE;
            ship = wreck = cutting = rumble = crackle = null;
            interference = 0.0;
            return;
        }
        now = read(mc, player);
        ship = keep(mc, player, ship, now.shipHum(), ModSounds.AMBIENCE_SHIP_HUM, () -> now.shipHum() ? 1 : 0, 0.4f);
        wreck = keep(mc, player, wreck, now.wreckElectrics(), ModSounds.AMBIENCE_WRECK_ELECTRICS, () -> now.wreckElectrics() ? 1 : 0, 0.5f);
        cutting = keep(mc, player, cutting, now.cutting(), ModSounds.AMBIENCE_CUTTING, () -> now.cutting() ? 1 : 0, 0.5f);
        rumble = keep(mc, player, rumble, now.launchRumble(), ModSounds.AMBIENCE_LAUNCH_RUMBLE, () -> now.rumble(), 0.7f);
        // Not a contact: a black hole's pull crackles in the instruments, louder the stronger it is (blackhole-interference).
        interference = BlackHoleInterference.now();
        if (interference > 0.0 && (crackle == null || crackle.isStopped())) {
            crackle = new AmbienceLoop(player, ModSounds.AMBIENCE_BLACK_HOLE_CRACKLE.get(), (java.util.function.DoubleSupplier) () -> interference, 0.6f);
            mc.getSoundManager().play(crackle);
        }
    }

    private static AmbienceLoop keep(Minecraft mc, LocalPlayer player, AmbienceLoop loop, boolean heard, Supplier<SoundEvent> sound,
                                     DoubleSupplier still, float loudest) {
        if (heard && (loop == null || loop.isStopped())) {
            loop = new AmbienceLoop(player, sound.get(), still, loudest);
            mc.getSoundManager().play(loop);
        }
        return loop;
    }

    private static AmbienceContact read(Minecraft mc, LocalPlayer player) {
        boolean aboard = com.voidreclaimer.ship.Aboard.shipOf(player) != null;
        List<BlockState> touched = new ArrayList<>();
        BlockPos padCell = null;
        BlockPos frameCell = null;
        AABB box = player.getBoundingBox().inflate(REACH);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = player.level().getBlockState(pos);
            if (!state.isAir()) {
                touched.add(state);
                if (padCell == null && isPad(state)) {
                    padCell = pos.immutable();
                } else if (frameCell == null && LaunchComplex.carriesRumble(state)) {
                    frameCell = pos.immutable();
                }
            }
        }
        // One pad is under the body at a time: its controller is looked up once a tick, and only while a pad block, or else a frame block
        // that may be its ring (rumble-ring), is touched.
        BlockPos cell = padCell != null ? padCell : frameCell;
        float padRumble = cell == null ? 0f
                : rumbleOf(LaunchComplex.rumbleController(player.level(), cell, player.level().getBlockState(cell)), player.level().getGameTime());
        BlockState cut = null;
        if (mc.gameMode != null && mc.gameMode.isDestroying() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            cut = player.level().getBlockState(hit.getBlockPos());
        }
        return AmbienceContact.of(aboard, touched, state -> state.is(ModTags.WRECK_ELECTRICS), cut, state -> state.is(ModBlocks.ASTEROID_BLOCKS),
                state -> LaunchComplex.carriesRumble(state) ? padRumble : 0f);
    }

    /** The pad's own blocks and its controller, looked for first; the ring's frame blocks carry the rumble too ({@link LaunchComplex#carriesRumble}). */
    private static boolean isPad(BlockState state) {
        return state.is(ModBlocks.LAUNCH_PAD.get()) || state.is(ModBlocks.LAUNCH_CONTROLLER.get());
    }

    private static float rumbleOf(@javax.annotation.Nullable LaunchControllerBlockEntity controller, long gameTime) {
        if (controller == null) {
            return 0f;
        }
        long since = controller.lastLaunch() < 0 ? -1 : gameTime - controller.lastLaunch();
        return LaunchRumble.strength(controller.winding(), controller.progress(), since);
    }
}
