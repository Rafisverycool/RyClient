package com.altarmacro.mixin;

import com.altarmacro.visuals.Visuals;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Pack Disabler (Visuals): items whose model lives in Hypixel's pack use their vanilla model. */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelMixin {
    @Redirect(
        method = {"appendItemLayers", "shouldPlaySwapAnimation", "swapAnimationScale"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"),
        require = 0
    )
    private Object hearth$vanillaModel(ItemStack stack, DataComponentType<?> type) {
        return Visuals.component(stack, type);
    }
}
