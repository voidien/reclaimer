package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.waker.WakerCharge;
import com.voidreclaimer.body.waker.WakerRules;
import com.voidreclaimer.body.waker.Wakers;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.render.ar.ArPicker;
import com.voidreclaimer.client.screen.NoticeToast;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.network.NoticePayload;
import com.voidreclaimer.network.WakerHoldPayload;
import com.voidreclaimer.network.WreckWordsPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.relic.WreckWords;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The use key held for a Waker ({@link Wakers}). Last in line for it: a thing aimed at, a block with a use of its own, an active tool with one,
 * an item in either hand and a listener of another mod all come first, and only a press none of them wants is the Waker's ({@link WakerPress}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientWakerController {
    private static final WakerPress PRESS = new WakerPress();

    static {
        ClientResets.register("waker press", () -> PRESS.mine() ? 1 : 0, PRESS::reset);
    }

    private ClientWakerController() {}

    /** Whether a click of the use key now is free for the Waker of {@code player}'s body. */
    static boolean free(Minecraft mc, LocalPlayer player) {
        if (Wakers.fitted(Bodies.data(player)) == null || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()
                || player.isPassenger() || player.isSpectator() || ArPicker.looked() != null
                || mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) {
            return false;
        }
        ToolModuleType tool = Modules.activeType(player);
        if (tool != null && Modules.hasUse(tool)) {
            return false;
        }
        return !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS
                || !GhostPrint.blockTakesUse(player.level(), hit.getBlockPos(), player.level().getBlockState(hit.getBlockPos()));
    }

    /** While a press is the Waker's its repeats open and use nothing. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onRepeat(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && PRESS.mine()) {
            take(event);
        }
    }

    /** The first click, once everyone else has let it by. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.isUseItem() && mc.player != null && !PRESS.mine() && PRESS.click(!event.isCanceled() && free(mc, mc.player))) {
            take(event);
        }
    }

    private static void take(InputEvent.InteractionKeyMappingTriggered event) {
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        tick(Minecraft.getInstance());
        FrameCost.end(FrameCost.WAKER_CONTROLLER_TICK, started);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        WakerPress.Word word = PRESS.tick(mc.options.keyUse.isDown() && mc.screen == null, Wakers.fitted(Bodies.data(player)) != null);
        if (word != WakerPress.Word.NOTHING) {
            PacketDistributor.sendToServer(new WakerHoldPayload(word == WakerPress.Word.HELD));
        }
        WakerCharge charge = player.getData(ModAttachments.WAKER_CHARGE);
        if (charge.charging()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.waker.charging",
                    WakerRules.percent(charge, player.level().getGameTime())), true);
        }
    }

    /** Installed as {@link WreckWordsPayload#clientHandler}: the line, on the card a notice comes on. */
    public static void onWords(WreckWordsPayload payload) {
        Minecraft.getInstance().execute(() -> {
            WreckWords words = payload.words();
            String line = WreckWords.shown(words.text().getString(), words.signal());
            if (!line.isBlank()) {
                NoticeToast.onNotice(new NoticePayload(words.title(), Component.literal(line), false));
            }
        });
    }
}
