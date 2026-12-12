package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The teleport line's cause, read from the call's stack ({@link PlaytestTeleports}). */
class PlaytestTeleportsTest {
    private static final String CONNECTION = "net.minecraft.server.network.ServerGamePacketListenerImpl";

    /** The connection's own teleport frames, innermost first, then {@code callers}, each "class#method". */
    private static List<PlaytestTeleports.Frame> stack(String... callers) {
        List<PlaytestTeleports.Frame> frames = new ArrayList<>();
        frames.add(new PlaytestTeleports.Frame("com.voidreclaimer.debug.PlaytestRecorder", "teleport"));
        frames.add(new PlaytestTeleports.Frame(CONNECTION, "handler$zza000$void_reclaimer$recordTeleport"));
        frames.add(new PlaytestTeleports.Frame(CONNECTION, "teleport"));
        for (String caller : callers) {
            String[] parts = caller.split("#");
            frames.add(new PlaytestTeleports.Frame(parts[0], parts[1]));
        }
        return frames;
    }

    @Test
    void aTeleportCommandIsACommandNamedByItsOwnMethodPastAnotherModsWrapper() {
        PlaytestTeleports.Cause cause = PlaytestTeleports.of(stack("net.minecraft.server.level.ServerPlayer#teleportTo",
                "net.minecraft.server.commands.TeleportCommand#mixinextras$bridge$teleportTo$22",
                "net.minecraft.server.commands.TeleportCommand#performTeleport", "net.minecraft.server.commands.TeleportCommand#teleportToPos",
                "com.mojang.brigadier.CommandDispatcher#execute", "net.minecraft.server.MinecraftServer#tickServer"));
        assertEquals(new PlaytestTeleports.Cause("command", "TeleportCommand.performTeleport"), cause);
    }

    @Test
    void aCommandToAnotherDimensionIsStillACommand() {
        assertEquals("command", PlaytestTeleports.of(stack("net.minecraft.server.level.ServerPlayer#changeDimension",
                "net.minecraft.server.level.ServerPlayer#teleportTo", "net.minecraft.server.commands.TeleportCommand#performTeleport")).cause());
    }

    @Test
    void aDebugSceneWinsOverTheCommandThatStartedIt() {
        assertEquals(new PlaytestTeleports.Cause("debug_scene", "OrbitScene.build"), PlaytestTeleports.of(stack(
                "net.minecraft.server.level.ServerPlayer#teleportTo", "com.voidreclaimer.debug.OrbitScene#build",
                "com.voidreclaimer.command.ModCommands#lambda$debug$12", "com.mojang.brigadier.CommandDispatcher#execute")));
    }

    @Test
    void aRespawnAHoldACorrectionAndAPortalEachSaySo() {
        assertEquals("respawn", PlaytestTeleports.of(stack("net.minecraft.server.players.PlayerList#respawn",
                CONNECTION + "#handleClientCommand")).cause());
        assertEquals("hold", PlaytestTeleports.of(stack("net.minecraft.server.level.ServerPlayer#teleportTo",
                "com.voidreclaimer.space.hold.Holds#setDownClear")).cause());
        assertEquals("correction", PlaytestTeleports.of(stack("com.voidreclaimer.flight.ServerFlightHandler#pullBack")).cause());
        assertEquals("portal", PlaytestTeleports.of(stack("net.minecraft.server.level.ServerPlayer#changeDimension",
                "net.minecraft.world.entity.Entity#handlePortal")).cause());
        // A change of dimension alone is no portal: a test's or another mod's move there is other.
        assertEquals(new PlaytestTeleports.Cause("other", "TestPlayers.survivalInDeepSpace"), PlaytestTeleports.of(stack(
                "net.minecraft.server.level.ServerPlayer#changeDimension", "com.voidreclaimer.gametest.TestPlayers#survivalInDeepSpace")));
        assertEquals(new PlaytestTeleports.Cause("other", "Tether.reelIn"),
                PlaytestTeleports.of(stack("net.minecraft.server.level.ServerPlayer#teleportTo", "com.voidreclaimer.tether.Tether#reelIn")));
    }

    @Test
    void vanillasOwnPullBackAndAJoinAreNoTeleport() {
        assertNull(PlaytestTeleports.of(stack(CONNECTION + "#teleport", CONNECTION + "#handleMovePlayer")));
        assertNull(PlaytestTeleports.of(stack(CONNECTION + "#updateAwaitingTeleport", CONNECTION + "#handleMovePlayer")));
        assertNull(PlaytestTeleports.of(stack("net.minecraft.server.players.PlayerList#placeNewPlayer")));
    }
}
