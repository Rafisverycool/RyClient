package com.ryclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ryclient.visuals.Visuals;
import net.minecraft.client.renderer.special.PlayerHeadSpecialRenderer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pack Disabler (Visuals): SkyBlock items drawn as a head get their real skin back. */
@Mixin(PlayerHeadSpecialRenderer.class)
public abstract class HeadSkinMixin {
    @WrapOperation(
        method = "extractArgument(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/renderer/PlayerSkinRenderCache$RenderInfo;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"),
        require = 0
    )
    private Object ryclient$headSkin(ItemStack stack, DataComponentType<?> type, Operation<Object> original) {
        return Visuals.headProfile(stack, original.call(stack, type));
    }
}
