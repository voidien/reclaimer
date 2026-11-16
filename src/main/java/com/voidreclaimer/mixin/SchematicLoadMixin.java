package com.voidreclaimer.mixin;

import com.simibubi.create.content.schematics.SchematicItem;
import com.voidreclaimer.client.render.BlueprintHolograms;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets Create's client show a blueprint it has no file for. On the client, Create's {@code SchematicItem.loadSchematic} reads only the
 * client's own {@code schematics/} folder, and a blueprint is saved on the server alone, so a deployed blueprint showed only its box.
 * {@link BlueprintHolograms} gives the copy the server sent instead, or asks for it. The server's own reads are left alone.
 */
@Mixin(value = SchematicItem.class, remap = false)
abstract class SchematicLoadMixin {
    @Inject(method = "loadSchematic", at = @At("HEAD"), cancellable = true)
    private static void void_reclaimer$serverCopy(Level level, ItemStack blueprint, CallbackInfoReturnable<StructureTemplate> info) {
        if (!level.isClientSide()) {
            return;
        }
        StructureTemplate template = BlueprintHolograms.load(level, blueprint);
        if (template != null) {
            info.setReturnValue(template);
        }
    }
}
