package com.voidreclaimer.client.debug;

import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.RecipeViewer;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * {@code /vrphoto jei <item id>} and {@code /vrphoto jei <item id> uses} (n1115c-jei-by-id, the owner's answer of 2026-11-15): opens
 * JEI's recipes that make that exact item, or with {@code uses} the ones it is used in, as the Codex's Recipes and Uses buttons do
 * (through {@link RecipeViewer}, so this loads without JEI). A name search takes JEI's first match, which can be another item with
 * the same words; an id can't. {@code tools/client-test/jei_shots.py} shoots its recipes this way. Says in chat when JEI isn't
 * running, the id names no item, or JEI shows no such recipe (the Replicator's locked ones are hidden in survival).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class JeiById {
    private JeiById() {}

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrphoto").then(Commands.literal("jei")
                .then(Commands.argument("item", ResourceLocationArgument.id())
                        .suggests((c, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                        .executes(c -> show(c, false))
                        .then(Commands.literal("uses").executes(c -> show(c, true))))));
    }

    private static int show(CommandContext<CommandSourceStack> context, boolean uses) {
        ResourceLocation id = ResourceLocationArgument.getId(context, "item");
        Minecraft mc = Minecraft.getInstance();
        // After the chat screen has closed, or closing it would close JEI's.
        mc.tell(() -> {
            String problem = problem(id, uses);
            if (problem != null) {
                mc.gui.getChat().addMessage(Component.literal(problem));
                VoidReclaimer.LOGGER.info("[jei] {}", problem);
                return;
            }
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            if (uses) {
                RecipeViewer.showUses(stack);
            } else {
                RecipeViewer.showRecipes(stack);
            }
            VoidReclaimer.LOGGER.info("[jei] showing {} {}", uses ? "the uses of" : "the recipes for", id);
        });
        return 1;
    }

    /** Why there is nothing to show for {@code id}, or null when JEI can show it. */
    private static String problem(ResourceLocation id, boolean uses) {
        if (!RecipeViewer.present()) {
            return "JEI is not running";
        }
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            return "No item " + id;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        ItemStack stack = new ItemStack(item);
        if (uses ? !RecipeViewer.hasUses(stack) : !RecipeViewer.hasRecipes(stack)) {
            return "JEI shows no recipe " + (uses ? "that uses " : "that makes ") + id;
        }
        return null;
    }
}
